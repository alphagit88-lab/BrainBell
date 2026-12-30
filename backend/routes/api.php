<?php

use App\Http\Controllers\Api\Admin\AppVersionController as AdminAppVersionController;
use App\Http\Controllers\Api\Admin\DashboardController;
use App\Http\Controllers\Api\Admin\EventController;
use App\Http\Controllers\Api\Admin\MoodMessageController;
use App\Http\Controllers\Api\Admin\PuzzleController;
use App\Http\Controllers\Api\Admin\QuestionController as AdminQuestionController;
use App\Http\Controllers\Api\Admin\SessionController;
use App\Http\Controllers\Api\AppVersionController;
use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\ProfileController;
use App\Http\Controllers\Api\QuestionController;
use App\Http\Controllers\Api\TodayController;
use App\Http\Middleware\EnsureAdmin;
use App\Http\Middleware\EnsureNotBlocked;
use Illuminate\Support\Facades\Route;

Route::prefix('v1')->group(function () {
    Route::middleware('throttle:6,1')->prefix('auth')->group(function () {
        Route::post('register', [AuthController::class, 'register']);
        Route::post('login', [AuthController::class, 'login']);
        Route::post('google', [AuthController::class, 'google']);
        Route::post('forgot-password', [AuthController::class, 'forgotPassword']);
    });

    Route::get('app-version', AppVersionController::class)->middleware('throttle:60,1');

    Route::middleware(['auth:sanctum', EnsureNotBlocked::class, 'throttle:60,1'])->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);

        Route::get('me', [ProfileController::class, 'show']);
        Route::patch('me', [ProfileController::class, 'update']);
        Route::delete('me', [ProfileController::class, 'destroy']);
        Route::put('devices', [ProfileController::class, 'saveDevice']);

        Route::get('questions', [QuestionController::class, 'index']);
        Route::get('questions/{question}', [QuestionController::class, 'show']);
        Route::post('questions/{question}/answer', [QuestionController::class, 'answer']);

        Route::get('today', [TodayController::class, 'show']);
        Route::put('events/{event}/interested', [TodayController::class, 'interested'])->whereNumber('event');
    });

    Route::prefix('admin')->group(function () {
        Route::post('login', [SessionController::class, 'store'])->middleware('throttle:6,1');

        Route::middleware(['auth:sanctum', EnsureAdmin::class])->group(function () {
            Route::get('me', [SessionController::class, 'show']);
            Route::post('logout', [SessionController::class, 'destroy']);

            Route::get('dashboard', [DashboardController::class, 'index']);
            Route::get('answers', [DashboardController::class, 'answers']);
            Route::get('users', [DashboardController::class, 'users']);
            Route::put('users/{user}/block', [DashboardController::class, 'block']);

            Route::get('app-version', [AdminAppVersionController::class, 'show']);
            Route::put('app-version', [AdminAppVersionController::class, 'update']);

            Route::apiResource('questions', AdminQuestionController::class)->except('index');
            Route::post('questions/{question}/close', [AdminQuestionController::class, 'close']);
            Route::apiResource('events', EventController::class);
            Route::apiResource('mood-messages', MoodMessageController::class)->except('show');
            Route::apiResource('puzzles', PuzzleController::class)->except('show');
        });
    });
});
