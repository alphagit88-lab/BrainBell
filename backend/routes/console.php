<?php

use App\Models\User;
use Illuminate\Foundation\Inspiring;
use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\Schedule;
use Illuminate\Support\Facades\Validator;
use Illuminate\Validation\Rules\Password;

Artisan::command('inspire', function () {
    $this->comment(Inspiring::quote());
})->purpose('Display an inspiring quote');

Artisan::command('admin:create {email}', function (string $email) {
    if (User::where('email', $email)->exists()) {
        $this->error('This email already has an account. Use another email.');

        return 1;
    }

    $data = [
        'email' => $email,
        'name' => $this->ask('Name'),
        'password' => $this->secret('Password (12 or more letters, it stays hidden while you type)'),
    ];
    $check = Validator::make($data, [
        'email' => ['required', 'email', 'max:255'],
        'name' => ['required', 'string', 'max:100'],
        'password' => ['required', Password::min(12)],
    ]);
    if ($check->fails()) {
        $this->error($check->errors()->first());

        return 1;
    }

    (new User($data))->forceFill(['role' => 'admin', 'email_verified_at' => now()])->save();
    $this->info('Admin created. You can log in to the admin website now.');

    return 0;
})->purpose('Create an admin for the admin website');

Schedule::command('alerts:send')->everyMinute()->withoutOverlapping(5);
