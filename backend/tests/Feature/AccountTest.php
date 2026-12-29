<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Auth\Notifications\ResetPassword;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Notification;
use Tests\TestCase;

class AccountTest extends TestCase
{
    use RefreshDatabase;

    private function tokenFor(User $user): string
    {
        return $user->createToken('phone')->plainTextToken;
    }

    public function test_register_log_in_and_open_the_profile(): void
    {
        $account = ['email' => 'nimal@example.com', 'password' => 'password123', 'device_name' => 'phone'];

        $this->postJson('/api/v1/auth/register', $account + ['name' => 'Nimal'])->assertCreated();
        $token = $this->postJson('/api/v1/auth/login', $account)->assertOk()->json('token');

        $this->withToken($token)->getJson('/api/v1/me')
            ->assertOk()
            ->assertJsonPath('data.email', 'nimal@example.com')
            ->assertJsonPath('data.points', 0);
    }

    public function test_wrong_password_and_missing_token_are_refused(): void
    {
        $user = User::factory()->create();

        $this->postJson('/api/v1/auth/login', [
            'email' => $user->email, 'password' => 'wrong', 'device_name' => 'phone',
        ])->assertUnprocessable();
        $this->getJson('/api/v1/me')->assertUnauthorized();
    }

    public function test_repeated_logins_are_slowed_down(): void
    {
        $body = ['email' => 'a@example.com', 'password' => 'wrong', 'device_name' => 'phone'];

        for ($i = 0; $i < 6; $i++) {
            $this->postJson('/api/v1/auth/login', $body)->assertUnprocessable();
        }
        $this->postJson('/api/v1/auth/login', $body)->assertTooManyRequests();
    }

    public function test_blocked_user_is_refused_even_with_an_old_token(): void
    {
        $user = User::factory()->create();
        $token = $this->tokenFor($user);
        $user->forceFill(['blocked_at' => now()])->save();

        $this->withToken($token)->getJson('/api/v1/questions')->assertForbidden();
        $this->postJson('/api/v1/auth/login', [
            'email' => $user->email, 'password' => 'password', 'device_name' => 'phone',
        ])->assertForbidden();
    }

    public function test_logout_removes_only_this_phone(): void
    {
        $user = User::factory()->create();
        $token = $this->tokenFor($user);
        $this->tokenFor($user);
        $user->devices()->create(['fcm_token' => 'other-phone']);

        $this->withToken($token)->putJson('/api/v1/devices', ['fcm_token' => 'this-phone'])->assertNoContent();
        $this->withToken($token)->postJson('/api/v1/auth/logout', ['fcm_token' => 'this-phone'])->assertNoContent();

        $this->assertDatabaseCount('personal_access_tokens', 1);
        $this->assertSame(['other-phone'], $user->devices()->pluck('fcm_token')->all());
    }

    public function test_deleting_the_account_needs_the_password_and_removes_everything(): void
    {
        $user = User::factory()->create();
        $user->devices()->create(['fcm_token' => 'this-phone']);
        $this->withToken($this->tokenFor($user));

        $this->deleteJson('/api/v1/me', ['password' => 'wrong'])->assertUnprocessable();
        $this->assertModelExists($user);

        $this->deleteJson('/api/v1/me', ['password' => 'password'])->assertNoContent();
        $this->assertModelMissing($user);
        $this->assertDatabaseCount('devices', 0);
        $this->assertDatabaseCount('personal_access_tokens', 0);
    }

    public function test_password_reset_email_works_and_logs_out_every_phone(): void
    {
        Notification::fake();
        $user = User::factory()->create();
        $this->tokenFor($user);

        $known = $this->postJson('/api/v1/auth/forgot-password', ['email' => $user->email])->assertOk()->json();
        $unknown = $this->postJson('/api/v1/auth/forgot-password', ['email' => 'nobody@example.com'])->assertOk()->json();
        $this->assertSame($known, $unknown);

        Notification::assertSentTo($user, ResetPassword::class, function (ResetPassword $mail) use ($user) {
            $this->get($mail->toMail($user)->actionUrl)->assertOk()->assertSee($user->email);
            $this->post('/reset-password', [
                'token' => $mail->token,
                'email' => $user->email,
                'password' => 'new-password',
                'password_confirmation' => 'new-password',
            ])->assertSessionHasNoErrors()->assertSessionHas('done');

            return true;
        });

        $this->assertDatabaseCount('personal_access_tokens', 0);
        $this->postJson('/api/v1/auth/login', [
            'email' => $user->email, 'password' => 'new-password', 'device_name' => 'phone',
        ])->assertOk();
    }
}
