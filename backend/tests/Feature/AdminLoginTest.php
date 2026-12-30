<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class AdminLoginTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();
        config(['sanctum.stateful' => ['admin.test']]);
        $this->withHeader('Origin', 'http://admin.test');
    }

    private function admin(array $with = []): User
    {
        $user = User::factory()->create();
        $user->forceFill(['role' => 'admin', ...$with])->save();

        return $user;
    }

    private function login(User $user, string $password = 'password')
    {
        return $this->postJson('/api/v1/admin/login', ['email' => $user->email, 'password' => $password]);
    }

    public function test_an_admin_logs_in_and_out(): void
    {
        $admin = $this->admin();

        $this->login($admin)->assertOk()->assertJsonPath('data.email', $admin->email);
        $this->getJson('/api/v1/admin/me')->assertOk()->assertJsonMissingPath('data.password');
        $this->postJson('/api/v1/admin/logout')->assertNoContent();

        $this->app['auth']->forgetGuards();
        $this->getJson('/api/v1/admin/me')->assertUnauthorized();
    }

    public function test_everyone_else_gets_the_same_refusal(): void
    {
        $refused = [
            [User::factory()->create(), 'password'],
            [$this->admin(['blocked_at' => now()]), 'password'],
            [$this->admin(), 'wrong'],
        ];

        foreach ($refused as [$user, $password]) {
            $this->login($user, $password)
                ->assertUnprocessable()
                ->assertJsonPath('message', 'The email or password is incorrect.');
            $this->assertGuest('web');
        }
    }

    public function test_an_app_token_of_a_normal_user_cannot_open_admin_pages(): void
    {
        $token = User::factory()->create()->createToken('phone')->plainTextToken;

        $this->withToken($token)->getJson('/api/v1/admin/me')->assertForbidden();
    }

    public function test_login_works_only_from_the_admin_website(): void
    {
        $this->withHeader('Origin', 'http://other.test');

        $this->login($this->admin())->assertForbidden();
    }

    public function test_the_command_creates_an_admin(): void
    {
        $this->artisan('admin:create', ['email' => 'boss@example.com'])
            ->expectsQuestion('Name', 'Boss')
            ->expectsQuestion('Password (12 or more letters, it stays hidden while you type)', 'a-long-password')
            ->assertSuccessful();

        $this->login(User::where('email', 'boss@example.com')->sole(), 'a-long-password')->assertOk();
    }
}
