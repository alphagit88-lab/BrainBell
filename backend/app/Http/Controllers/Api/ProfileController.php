<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Device;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\ValidationException;

class ProfileController extends Controller
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user();
        $answered = $user->answers()->count();
        $correct = $user->answers()->where('is_correct', true)->count();

        return response()->json(['data' => [
            'id' => $user->id,
            'name' => $user->name,
            'email' => $user->email,
            'has_password' => $user->password !== null,
            'points' => (int) $user->answers()->sum('points_awarded'),
            'answered' => $answered,
            'correct' => $correct,
            'accuracy' => $answered > 0 ? (int) round($correct / $answered * 100) : 0,
        ]]);
    }

    public function update(Request $request): JsonResponse
    {
        $request->user()->update(
            $request->validate(['name' => ['required', 'string', 'max:100']])
        );

        return $this->show($request);
    }

    public function destroy(Request $request): Response
    {
        $user = $request->user();
        $hasPassword = $user->password !== null; // Google accounts have none
        $data = $request->validate(['password' => [$hasPassword ? 'required' : 'nullable', 'string']]);

        if ($hasPassword && ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages(['password' => ['The password is incorrect.']]);
        }

        DB::transaction(function () use ($user) {
            $user->tokens()->delete();
            $user->delete(); // answers and devices go with it (cascade)
        });

        return response()->noContent();
    }

    public function saveDevice(Request $request): Response
    {
        $data = $request->validate(['fcm_token' => ['required', 'string', 'max:512']]);

        // A phone belongs to whoever logged in on it last
        Device::updateOrCreate(
            ['fcm_token' => $data['fcm_token']],
            ['user_id' => $request->user()->id],
        );

        return response()->noContent();
    }
}
