<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class AppVersionTest extends TestCase
{
    use RefreshDatabase;

    private const ADMIN = '/api/v1/admin/app-version';

    private function admin(): void
    {
        $admin = User::factory()->create();
        $admin->forceFill(['role' => 'admin'])->save();
        Sanctum::actingAs($admin);
    }

    public function test_app_learns_if_it_must_update_without_login(): void
    {
        $this->getJson('/api/v1/app-version?version=1.0')->assertOk()->assertJsonPath('data.update', 'none');
        $this->getJson('/api/v1/app-version')->assertUnprocessable();
        $this->getJson('/api/v1/app-version?version=abc')->assertUnprocessable();

        $this->admin();
        $this->putJson(self::ADMIN, ['latest' => '1.10', 'minimum' => '1.2.0', 'message' => 'New puzzles!'])->assertNoContent();

        $expected = ['1.1.9' => 'required', '1.2' => 'optional', '1.9' => 'optional', '1.10' => 'none', '1.10.0' => 'none', '2.0' => 'none'];
        foreach ($expected as $version => $update) {
            $this->getJson("/api/v1/app-version?version=$version")
                ->assertJsonPath('data', ['update' => $update, 'message' => 'New puzzles!']);
        }
    }

    public function test_admin_cannot_save_versions_that_make_no_sense(): void
    {
        $this->admin();
        $this->putJson(self::ADMIN, ['latest' => '1.2', 'minimum' => '1.3', 'message' => null])->assertJsonValidationErrors('minimum');
        $this->putJson(self::ADMIN, ['latest' => 'new', 'minimum' => '1.0', 'message' => null])->assertJsonValidationErrors('latest');
        $this->getJson(self::ADMIN)->assertJsonPath('data', ['latest' => '1.0', 'minimum' => '1.0', 'message' => null]);
    }

    public function test_only_admins_change_it(): void
    {
        $this->getJson(self::ADMIN)->assertUnauthorized();
        Sanctum::actingAs(User::factory()->create());
        $this->putJson(self::ADMIN, ['latest' => '9.0', 'minimum' => '9.0', 'message' => null])->assertForbidden();
    }
}
