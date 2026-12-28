<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class AdminAccessTest extends TestCase
{
    use RefreshDatabase;

    public function test_login_page_loads(): void
    {
        $this->get('/admin/login')->assertOk();
    }

    public function test_only_unblocked_admins_can_open_the_panel(): void
    {
        $user = User::factory()->create()->fresh();
        $this->actingAs($user)->get('/admin')->assertForbidden();

        $user->forceFill(['role' => 'admin'])->save();
        $this->actingAs($user)->get('/admin')->assertOk();

        $user->forceFill(['blocked_at' => now()])->save();
        $this->actingAs($user)->get('/admin')->assertForbidden();
    }
}
