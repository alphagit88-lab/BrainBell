<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\User;
use DomainException;
use Google\Auth\AccessToken;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Password;
use Illuminate\Support\Str;
use Illuminate\Validation\Rules\Password as PasswordRule;
use Illuminate\Validation\ValidationException;

class AuthController extends Controller
{
    public function register(Request $request): JsonResponse
    {
        $data = $request->validate([
            'name' => ['required', 'string', 'max:100'],
            'email' => ['required', 'email', 'max:255', 'unique:users,email'],
            'password' => ['required', PasswordRule::min(8)],
            'device_name' => ['required', 'string', 'max:100'],
        ]);

        $user = User::create([
            'name' => $data['name'],
            'email' => $data['email'],
            'password' => $data['password'], // hashed by the model cast
        ]);

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
        ], 201);
    }

    public function login(Request $request): JsonResponse
    {
        $data = $request->validate([
            'email' => ['required', 'email'],
            'password' => ['required', 'string'],
            'device_name' => ['required', 'string', 'max:100'],
        ]);

        $user = User::where('email', $data['email'])->first();

        if (! $user || ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages([
                'email' => ['The email or password is incorrect.'],
            ]);
        }

        abort_if($user->blocked_at !== null, 403, 'This account is blocked.');

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
        ]);
    }

    public function google(Request $request, AccessToken $google): JsonResponse
    {
        $data = $request->validate([
            'id_token' => ['required', 'string'],
            'device_name' => ['required', 'string', 'max:100'],
        ]);

        // Without a client ID, a token made for any other app would be accepted
        $clientId = config('services.google.client_id');
        abort_if(blank($clientId), 503, 'Google sign-in is not set up yet.');

        try {
            $payload = $google->verify($data['id_token'], ['audience' => $clientId]);
        } catch (DomainException) { // text that is not a token at all
            $payload = false;
        }

        if (! $payload || ! ($payload['email_verified'] ?? false)) {
            throw ValidationException::withMessages(['email' => ['Google sign-in did not work. Please try again.']]);
        }

        $user = User::where('google_id', $payload['sub'])->first();

        if (! $user) {
            // Emails are not checked at registration, so joining the two could let a stranger keep access
            if (User::where('email', $payload['email'])->exists()) {
                throw ValidationException::withMessages([
                    'email' => ['This email already has an account. Log in with your password.'],
                ]);
            }

            $user = new User([
                'name' => Str::limit($payload['name'] ?? Str::before($payload['email'], '@'), 100, ''),
                'email' => $payload['email'],
            ]);
            $user->forceFill(['google_id' => $payload['sub'], 'email_verified_at' => now()])->save();
        }

        abort_if($user->blocked_at !== null, 403, 'This account is blocked.');

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
        ]);
    }

    public function forgotPassword(Request $request): JsonResponse
    {
        $request->validate(['email' => ['required', 'email']]);

        Password::sendResetLink($request->only('email'));

        // Same reply either way, so nobody can test which emails exist
        return response()->json(['message' => 'If that email is registered, a reset link is on its way.']);
    }

    public function logout(Request $request): Response
    {
        $data = $request->validate(['fcm_token' => ['nullable', 'string', 'max:512']]);

        if (! empty($data['fcm_token'])) {
            $request->user()->devices()->where('fcm_token', $data['fcm_token'])->delete();
        }

        $request->user()->currentAccessToken()->delete();

        return response()->noContent();
    }
}
