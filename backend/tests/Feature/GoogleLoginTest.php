<?php

namespace Tests\Feature;

use App\Models\User;
use Firebase\JWT\JWT;
use Google\Auth\AccessToken;
use GuzzleHttp\Psr7\Response;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Testing\TestResponse;
use Tests\TestCase;

class GoogleLoginTest extends TestCase
{
    use RefreshDatabase;

    private function googleLogin(array|false $payload): TestResponse
    {
        config(['services.google.client_id' => 'our-client-id']);
        $this->mock(AccessToken::class)
            ->shouldReceive('verify')
            ->with('google-token', ['audience' => 'our-client-id'])
            ->andReturn($payload);

        return $this->postJson('/api/v1/auth/google', ['id_token' => 'google-token', 'device_name' => 'phone']);
    }

    private function payload(array $changes = []): array
    {
        return $changes + ['sub' => '123', 'email' => 'maya@gmail.com', 'email_verified' => true, 'name' => 'Maya'];
    }

    public function test_first_login_creates_the_account_and_the_next_one_reuses_it(): void
    {
        $this->googleLogin($this->payload())->assertOk()->assertJsonStructure(['token']);
        $this->googleLogin($this->payload(['email' => 'changed@gmail.com']))->assertOk();

        $this->assertDatabaseCount('users', 1);
        $this->assertDatabaseHas('users', ['google_id' => '123', 'email' => 'maya@gmail.com', 'role' => 'user']);
    }

    /** The other tests fake the check, so this one runs Google's real library with our own key. */
    public function test_the_real_token_check_works(): void
    {
        config(['services.google.client_id' => 'our-client-id']);
        $key = openssl_pkey_new(['private_key_bits' => 2048, 'private_key_type' => OPENSSL_KEYTYPE_RSA]);
        $rsa = openssl_pkey_get_details($key)['rsa'];
        $certs = json_encode(['keys' => [[
            'kid' => 'k1', 'alg' => 'RS256', 'kty' => 'RSA',
            'n' => JWT::urlsafeB64Encode($rsa['n']), 'e' => JWT::urlsafeB64Encode($rsa['e']),
        ]]]);
        $this->app->bind(AccessToken::class, fn () => new AccessToken(fn () => new Response(200, [], $certs)));

        $login = fn (string $audience) => $this->postJson('/api/v1/auth/google', [
            'id_token' => JWT::encode($this->payload([
                'aud' => $audience, 'iss' => 'https://accounts.google.com', 'exp' => time() + 60,
            ]), $key, 'RS256', 'k1'),
            'device_name' => 'phone',
        ]);

        $this->postJson('/api/v1/auth/google', ['id_token' => 'bad.token.here', 'device_name' => 'phone'])->assertUnprocessable();
        $login('another-app')->assertUnprocessable();
        $login('our-client-id')->assertOk()->assertJsonStructure(['token']);
    }

    public function test_bad_token_and_unverified_email_are_refused(): void
    {
        $this->googleLogin(false)->assertUnprocessable();
        $this->googleLogin($this->payload(['email_verified' => false]))->assertUnprocessable();
        $this->assertDatabaseCount('users', 0);
    }

    public function test_google_cannot_take_over_a_password_account(): void
    {
        $user = User::factory()->create(['email' => 'maya@gmail.com']);

        $this->googleLogin($this->payload())->assertUnprocessable()->assertJsonValidationErrors('email');
        $this->assertNull($user->fresh()->google_id);
    }

    public function test_blocked_google_user_is_refused(): void
    {
        $this->googleLogin($this->payload())->assertOk();
        User::first()->forceFill(['blocked_at' => now()])->save();

        $this->googleLogin($this->payload())->assertForbidden();
    }

    public function test_it_is_refused_until_the_client_id_is_set(): void
    {
        config(['services.google.client_id' => null]);

        $this->postJson('/api/v1/auth/google', ['id_token' => 'x', 'device_name' => 'phone'])->assertServiceUnavailable();
    }

    public function test_google_account_has_no_password_login_and_can_be_deleted_without_one(): void
    {
        $token = $this->googleLogin($this->payload())->json('token');

        $this->postJson('/api/v1/auth/login', [
            'email' => 'maya@gmail.com', 'password' => 'anything', 'device_name' => 'phone',
        ])->assertUnprocessable();

        $this->withToken($token)->getJson('/api/v1/me')->assertJsonPath('data.has_password', false);
        $this->withToken($token)->deleteJson('/api/v1/me')->assertNoContent();
        $this->assertDatabaseCount('users', 0);
    }
}
