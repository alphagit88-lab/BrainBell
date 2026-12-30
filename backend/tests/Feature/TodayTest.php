<?php

namespace Tests\Feature;

use App\Models\MoodMessage;
use App\Models\Puzzle;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class TodayTest extends TestCase
{
    use RefreshDatabase;

    private function today(string $date = '2027-03-10')
    {
        return $this->getJson("/api/v1/today?date=$date")->assertOk();
    }

    protected function setUp(): void
    {
        parent::setUp();
        $this->travelTo('2027-03-10 12:00:00');
    }

    public function test_admin_schedules_an_event_and_sees_who_is_interested(): void
    {
        $admin = User::factory()->create();
        $admin->forceFill(['role' => 'admin'])->save();
        $user = User::factory()->create();
        $event = ['title' => 'Kandy trip', 'kind' => 'trip', 'place' => 'Kandy', 'starts_at' => '2027-03-20T09:00:00Z'];

        Sanctum::actingAs($admin);
        $this->postJson('/api/v1/admin/events', $event + ['publish_at' => '2027-03-21T09:00:00Z'])->assertUnprocessable();
        $this->postJson('/api/v1/admin/events', $event + ['publish_at' => null])->assertCreated();
        $id = $this->postJson('/api/v1/admin/events', $event + ['publish_at' => '2027-03-10T13:00:00Z'])->json('data.id');
        $this->getJson('/api/v1/admin/events')->assertJsonPath('data.items.*.status', ['Scheduled', 'Draft']);

        Sanctum::actingAs($user);
        $this->today()->assertJsonCount(0, 'data.events');
        $this->putJson("/api/v1/events/$id/interested", ['interested' => true])->assertNotFound();

        $this->travelTo('2027-03-10 13:00:00');
        $this->today()->assertJsonCount(1, 'data.events')->assertJsonPath('data.events.0.interested', false);
        $this->putJson("/api/v1/events/$id/interested", ['interested' => true])->assertNoContent();
        $this->putJson("/api/v1/events/$id/interested", ['interested' => true])->assertNoContent();
        $this->today()->assertJsonPath('data.events.0.interested', true);

        Sanctum::actingAs($admin);
        $this->today()->assertJsonPath('data.events.0.interested', false); // only your own tap
        $this->getJson('/api/v1/admin/events')->assertJsonPath('data.items.0.interested', 1)->assertJsonPath('data.items.0.status', 'In app');
        $this->getJson("/api/v1/admin/events/$id")->assertExactJson(['data' => [['id' => $user->id, 'name' => $user->name, 'email' => $user->email]]]);

        Sanctum::actingAs($user);
        $this->putJson("/api/v1/events/$id/interested", ['interested' => false])->assertNoContent();
        $this->today()->assertJsonPath('data.events.0.interested', false);

        $this->travelTo('2027-03-20 09:00:01');
        $this->today('2027-03-20')->assertJsonCount(0, 'data.events');
    }

    public function test_puzzles_follow_the_users_own_day_but_not_a_wrong_clock(): void
    {
        foreach (['2027-03-10', '2027-03-11', '2027-03-15'] as $day) {
            Puzzle::create(['kind' => 'word', 'body' => $day, 'answer' => 'x', 'show_on' => $day]);
        }
        Sanctum::actingAs(User::factory()->create());

        $this->today()->assertJsonPath('data.puzzles.*.body', ['2027-03-10']);
        $this->today('2027-03-11')->assertJsonPath('data.puzzles.*.body', ['2027-03-11']); // already tomorrow there
        $this->today('2027-03-15')->assertJsonPath('data.puzzles.*.body', ['2027-03-10']);
        $this->getJson('/api/v1/today')->assertUnprocessable();
    }

    public function test_mood_messages(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $this->today()->assertJsonCount(3, 'data.mood_messages'); // the first ones come with the database

        MoodMessage::create(['mood' => 'good', 'body' => 'Second', 'show_on' => null]);
        $first = $this->today()->json('data.mood_messages.good');
        $this->assertNotSame($first, $this->today('2027-03-11')->json('data.mood_messages.good')); // they take turns

        MoodMessage::create(['mood' => 'good', 'body' => 'Happy holiday!', 'show_on' => '2027-03-10']);
        $this->today()->assertJsonPath('data.mood_messages.good', 'Happy holiday!');

        MoodMessage::query()->delete();
        $this->assertStringContainsString('"mood_messages":{}', $this->today()->content()); // the app cannot read []
    }

    public function test_admin_edits_mood_messages(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);
        $this->postJson('/api/v1/admin/mood-messages', [])->assertForbidden();

        $user->forceFill(['role' => 'admin'])->save();
        $message = ['mood' => 'low', 'body' => 'You are not alone.', 'show_on' => null];
        $id = $this->postJson('/api/v1/admin/mood-messages', $message)->assertCreated()->json('data.id');
        $this->postJson('/api/v1/admin/mood-messages', ['mood' => 'angry'] + $message)->assertUnprocessable();
        $this->putJson("/api/v1/admin/mood-messages/$id", ['show_on' => '2027-03-12'] + $message)->assertNoContent();
        $this->getJson('/api/v1/admin/mood-messages')->assertJsonPath('data.total', 4)->assertJsonPath('data.items.0.show_on', '2027-03-12');
        $this->deleteJson("/api/v1/admin/mood-messages/$id")->assertNoContent();
    }
}
