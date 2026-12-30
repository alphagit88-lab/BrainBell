<?php

use App\Http\Controllers\Api\Admin\SessionController;
use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\ProfileController;
use App\Http\Controllers\Api\QuestionController;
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

    Route::middleware(['auth:sanctum', EnsureNotBlocked::class, 'throttle:60,1'])->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);

        Route::get('me', [ProfileController::class, 'show']);
        Route::patch('me', [ProfileController::class, 'update']);
        Route::delete('me', [ProfileController::class, 'destroy']);
        Route::put('devices', [ProfileController::class, 'saveDevice']);

        Route::get('questions', [QuestionController::class, 'index']);
        Route::get('questions/{question}', [QuestionController::class, 'show']);
        Route::post('questions/{question}/answer', [QuestionController::class, 'answer']);
    });

    Route::prefix('admin')->group(function () {
        Route::post('login', [SessionController::class, 'store'])->middleware('throttle:6,1');

        Route::middleware(['auth:sanctum', EnsureAdmin::class])->group(function () {
            Route::get('me', [SessionController::class, 'show']);
            Route::post('logout', [SessionController::class, 'destroy']);
        });
    });
});
