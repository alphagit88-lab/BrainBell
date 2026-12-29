<?php

namespace Tests\Feature;

use App\Models\Question;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class QuestionRulesTest extends TestCase
{
    use RefreshDatabase;

    private function question(array $attributes = []): Question
    {
        $question = Question::create($attributes + [
            'body' => '2 + 2 = ?',
            'explanation' => 'Two and two make four.',
            'points' => 10,
            'status' => 'live',
            'opens_at' => now()->subMinute(),
            'closes_at' => now()->addHour(),
        ]);
        $question->options()->createMany([
            ['body' => '3', 'is_correct' => false, 'sort' => 1],
            ['body' => '4', 'is_correct' => true, 'sort' => 2],
        ]);

        return $question;
    }

    public function test_correct_answer_is_hidden_until_the_user_answers(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();

        $this->getJson("/api/v1/questions/{$question->id}")
            ->assertOk()
            ->assertJsonMissingPath('data.correct_option_id')
            ->assertJsonMissingPath('data.explanation')
            ->assertJsonMissingPath('data.options.0.is_correct');
    }

    public function test_wrong_answer_returns_the_correct_one_and_no_points(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        [$wrong, $right] = $question->options()->get()->all();

        $this->postJson("/api/v1/questions/{$question->id}/answer", ['option_id' => $wrong->id])
            ->assertOk()
            ->assertJsonPath('data.my_answer.is_correct', false)
            ->assertJsonPath('data.my_answer.points_awarded', 0)
            ->assertJsonPath('data.correct_option_id', $right->id);
    }

    public function test_second_attempt_is_refused(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        [$wrong, $right] = $question->options()->get()->all();
        $url = "/api/v1/questions/{$question->id}/answer";

        $this->postJson($url, ['option_id' => $wrong->id])->assertOk();
        $this->postJson($url, ['option_id' => $right->id])->assertStatus(409);
        $this->assertDatabaseCount('answers', 1);
    }

    public function test_late_answer_is_refused_even_before_the_scheduler_runs(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question(['closes_at' => now()->subSecond()]);

        $this->postJson("/api/v1/questions/{$question->id}/answer", [
            'option_id' => $question->options()->first()->id,
        ])->assertStatus(409);
    }

    public function test_scheduled_question_is_not_visible(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question(['status' => 'scheduled', 'opens_at' => now()->addHour()]);

        $this->getJson("/api/v1/questions/{$question->id}")->assertNotFound();
        $this->getJson('/api/v1/questions')->assertOk()->assertJsonCount(0, 'data');
    }

    public function test_option_from_another_question_is_rejected(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        $other = $this->question();

        $this->postJson("/api/v1/questions/{$question->id}/answer", [
            'option_id' => $other->options()->first()->id,
        ])->assertStatus(422);
    }

    public function test_registering_cannot_create_an_admin(): void
    {
        $this->postJson('/api/v1/auth/register', [
            'name' => 'Sneaky',
            'email' => 'sneaky@example.com',
            'password' => 'password123',
            'device_name' => 'test',
            'role' => 'admin',
        ])->assertCreated();

        $this->assertDatabaseHas('users', ['email' => 'sneaky@example.com', 'role' => 'user']);
    }

    public function test_closed_question_shows_the_answer_to_someone_who_missed_it(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question(['status' => 'closed', 'closes_at' => now()->subMinute()]);

        $this->getJson("/api/v1/questions/{$question->id}")
            ->assertOk()
            ->assertJsonPath('data.can_answer', false)
            ->assertJsonPath('data.my_answer', null)
            ->assertJsonPath('data.correct_option_id', $question->options()->where('is_correct', true)->value('id'));
    }

    public function test_another_users_answer_does_not_reveal_anything(): void
    {
        $question = $this->question();
        $right = $question->options()->where('is_correct', true)->first();

        Sanctum::actingAs(User::factory()->create());
        $this->postJson("/api/v1/questions/{$question->id}/answer", ['option_id' => $right->id])
            ->assertOk()
            ->assertJsonPath('data.my_answer.points_awarded', 10);
        $this->getJson('/api/v1/me')->assertJsonPath('data.points', 10)->assertJsonPath('data.accuracy', 100);

        Sanctum::actingAs(User::factory()->create());
        $this->getJson('/api/v1/questions')
            ->assertOk()
            ->assertJsonPath('data.0.can_answer', true)
            ->assertJsonPath('data.0.my_answer', null)
            ->assertJsonMissingPath('data.0.correct_option_id')
            ->assertJsonMissingPath('data.0.explanation');
    }
}
