<?php

namespace Tests\Feature;

use App\Models\Question;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class AdminContentTest extends TestCase
{
    use RefreshDatabase;

    private const URL = '/api/v1/admin';

    private function admin(): User
    {
        $admin = User::factory()->create();
        $admin->forceFill(['role' => 'admin'])->save();

        return $admin;
    }

    private function form(array $changes = []): array
    {
        return $changes + [
            'body' => '2 + 2 = ?', 'explanation' => 'Count them.', 'points' => 10,
            'options' => ['3', '4', '5', '6'], 'correct' => 1, 'publish' => true,
            'opens_at' => now()->addHour()->toISOString(), 'closes_at' => now()->addHours(2)->toISOString(),
        ];
    }

    public function test_question_from_draft_to_closed(): void
    {
        $admin = $this->admin();
        $user = User::factory()->create();

        Sanctum::actingAs($admin);
        $id = $this->postJson(self::URL.'/questions', $this->form(['publish' => false, 'opens_at' => null, 'closes_at' => null]))
            ->assertCreated()->json('data.id');
        $this->putJson(self::URL."/questions/$id", $this->form(['correct' => 2]))->assertNoContent();
        $this->getJson(self::URL."/questions/$id")
            ->assertJsonPath('data.options', ['3', '4', '5', '6'])
            ->assertJsonPath('data.correct', 2);

        Sanctum::actingAs($user);
        $this->getJson("/api/v1/questions/$id")->assertNotFound();
        $this->getJson('/api/v1/questions')->assertJsonCount(0, 'data');

        $this->travel(61)->minutes(); // it opens by the clock
        $this->getJson('/api/v1/questions')->assertJsonCount(1, 'data')->assertJsonPath('data.0.can_answer', true);
        $right = Question::find($id)->options[2];
        $this->postJson("/api/v1/questions/$id/answer", ['option_id' => $right->id])->assertJsonPath('data.my_answer.is_correct', true);

        Sanctum::actingAs($admin);
        $this->putJson(self::URL."/questions/$id", $this->form())->assertStatus(409);
        $this->deleteJson(self::URL."/questions/$id")->assertStatus(409);
        $this->getJson(self::URL.'/dashboard')->assertJsonPath('data.questions.0.status', 'Open');
        $this->postJson(self::URL."/questions/$id/close")->assertNoContent();
        $this->postJson(self::URL."/questions/$id/close")->assertStatus(409);
        $this->getJson(self::URL.'/dashboard')->assertJsonPath('data.questions.0.status', 'Closed');
        $this->assertDatabaseCount('answers', 1);
    }

    public function test_bad_questions_are_refused_and_unopened_ones_can_be_deleted(): void
    {
        Sanctum::actingAs($this->admin());

        foreach ([
            ['options' => ['3', '4', '5']], ['options' => ['3', '4', '4', '6']], ['options' => ['3', '4', '', '6']],
            ['correct' => 4], ['correct' => null], ['opens_at' => null],
            ['closes_at' => now()->addMinutes(30)->toISOString()],
            ['opens_at' => now()->subHours(2)->toISOString(), 'closes_at' => now()->subHour()->toISOString()],
        ] as $bad) {
            $this->postJson(self::URL.'/questions', $this->form($bad))->assertUnprocessable();
        }
        $this->assertDatabaseCount('questions', 0);

        $id = $this->postJson(self::URL.'/questions', $this->form())->json('data.id');
        $this->deleteJson(self::URL."/questions/$id")->assertNoContent();
        $this->assertDatabaseCount('options', 0);
    }

    public function test_events_and_puzzles(): void
    {
        Sanctum::actingAs($this->admin());

        $event = ['title' => 'Kandy trip', 'kind' => 'trip', 'starts_at' => '2027-01-10T09:00:00+05:30', 'place' => 'Kandy', 'publish_at' => null];
        $id = $this->postJson(self::URL.'/events', $event)->assertCreated()->json('data.id');
        $this->assertDatabaseHas('events', ['id' => $id, 'starts_at' => '2027-01-10 03:30:00']);
        $this->putJson(self::URL."/events/$id", ['title' => 'Galle trip'] + $event)->assertNoContent();
        $this->postJson(self::URL.'/events', ['kind' => 'party'] + $event)->assertUnprocessable();
        $this->getJson(self::URL.'/events')->assertJsonPath('data.items.0.title', 'Galle trip');
        $this->deleteJson(self::URL."/events/$id")->assertNoContent();
        $this->assertDatabaseCount('events', 0);

        $puzzle = ['kind' => 'word', 'body' => 'Unscramble: PLPAE', 'answer' => 'Apple', 'show_on' => '2027-01-10'];
        $this->postJson(self::URL.'/puzzles', $puzzle)->assertCreated();
        $id = $this->postJson(self::URL.'/puzzles', $puzzle)->assertCreated()->json('data.id');
        $this->postJson(self::URL.'/puzzles', $puzzle)->assertUnprocessable(); // 2 a day
        $this->putJson(self::URL."/puzzles/$id", ['answer' => 'APPLE'] + $puzzle)->assertNoContent();
        $this->getJson(self::URL.'/puzzles')->assertJsonPath('data.items.0.show_on', '2027-01-10');
        $this->deleteJson(self::URL."/puzzles/$id")->assertNoContent();
        $this->assertDatabaseCount('puzzles', 1);
    }

    public function test_block_and_unblock(): void
    {
        $admin = $this->admin();
        $user = User::factory()->create();

        Sanctum::actingAs($admin);
        $this->putJson(self::URL."/users/{$user->id}/block", ['blocked' => true])->assertNoContent();
        $this->getJson(self::URL.'/users')->assertJsonPath('data.items.0.blocked', true);
        $this->putJson(self::URL."/users/{$admin->id}/block", ['blocked' => true])->assertNotFound();

        Sanctum::actingAs($user->fresh());
        $this->getJson('/api/v1/me')->assertForbidden();

        Sanctum::actingAs($admin);
        $this->putJson(self::URL."/users/{$user->id}/block", ['blocked' => false])->assertNoContent();
        Sanctum::actingAs($user->fresh());
        $this->getJson('/api/v1/me')->assertOk();
    }

    public function test_normal_users_cannot_change_anything(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->postJson(self::URL.'/questions', $this->form())->assertForbidden();
        $this->postJson(self::URL.'/events', [])->assertForbidden();
        $this->postJson(self::URL.'/puzzles', [])->assertForbidden();
        $this->putJson(self::URL."/users/{$user->id}/block", ['blocked' => false])->assertForbidden();
    }
}
