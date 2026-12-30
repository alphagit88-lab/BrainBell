<?php

namespace Tests\Feature;

use App\Models\Answer;
use App\Models\Question;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class AdminDashboardTest extends TestCase
{
    use RefreshDatabase;

    private function answer(User $user, Question $question, bool $correct, $when): void
    {
        $option = $question->options()->create(['body' => $correct ? 'right' : 'wrong', 'is_correct' => $correct]);
        (new Answer([
            'user_id' => $user->id, 'question_id' => $question->id, 'option_id' => $option->id, 'is_correct' => $correct,
        ]))->forceFill(['created_at' => $when])->save();
    }

    public function test_numbers_and_filters(): void
    {
        $admin = User::factory()->create();
        $admin->forceFill(['role' => 'admin'])->save();
        $old = User::factory()->create(['created_at' => now()->subDays(40)]);
        $new = User::factory()->create();

        $open = Question::create(['body' => 'Open', 'status' => 'live', 'opens_at' => now()->subHour(), 'closes_at' => now()->addHour()]);
        $over = Question::create(['body' => 'Over', 'status' => 'live', 'opens_at' => now()->subDays(40), 'closes_at' => now()->subDays(39)]);
        Question::create(['body' => 'Draft', 'status' => 'draft']);

        $this->answer($old, $over, true, now()->subDays(39));
        $this->answer($old, $open, false, now());
        $this->answer($new, $open, true, now());

        Sanctum::actingAs($admin);
        $week = 'from='.urlencode(now()->subDays(7)->toISOString());

        $this->getJson('/api/v1/admin/dashboard')->assertOk()
            ->assertJson(['data' => ['users' => 2, 'new_users' => 2, 'players' => 2, 'answers' => 3, 'correct' => 2]])
            ->assertJsonPath('data.questions.*.status', ['Draft', 'Open', 'Closed']);

        $this->getJson("/api/v1/admin/dashboard?$week")
            ->assertJson(['data' => ['users' => 2, 'new_users' => 1, 'players' => 2, 'answers' => 2, 'correct' => 1]])
            ->assertJsonPath('data.questions.1.answers', 2)
            ->assertJsonPath('data.questions.1.correct', 1)
            ->assertJsonPath('data.questions.2.answers', 0);

        $this->getJson('/api/v1/admin/answers')->assertJsonPath('data.total', 3);
        $this->getJson("/api/v1/admin/answers?$week&question_id={$open->id}&result=wrong")
            ->assertJsonPath('data.total', 1)
            ->assertJsonPath('data.items.0.email', $old->email)
            ->assertJsonPath('data.items.0.answer', 'wrong');

        $this->getJson('/api/v1/admin/users')->assertJsonPath('data.total', 2); // no admins
        $this->getJson("/api/v1/admin/users?$week")
            ->assertJsonPath('data.total', 1)
            ->assertJsonPath('data.items.0.email', $new->email);
        $this->getJson('/api/v1/admin/users?search='.urlencode($old->email))
            ->assertJsonPath('data.total', 1)
            ->assertJsonPath('data.items.0.answers', 2)
            ->assertJsonPath('data.items.0.correct', 1);
        $this->getJson('/api/v1/admin/users?search=%25')->assertJsonPath('data.total', 0);

        $admin->forceFill(['blocked_at' => now()])->save();
        $this->getJson('/api/v1/admin/dashboard')->assertForbidden();
    }

    public function test_normal_users_cannot_see_it(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->getJson('/api/v1/admin/dashboard')->assertForbidden();
        $this->getJson('/api/v1/admin/answers')->assertForbidden();
        $this->getJson('/api/v1/admin/users')->assertForbidden();
    }
}
