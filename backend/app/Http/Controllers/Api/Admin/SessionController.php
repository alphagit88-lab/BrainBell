<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Auth;
use Illuminate\Validation\ValidationException;

/** Login for the admin website. It uses a session cookie, so no token is kept in the browser. */
class SessionController extends Controller
{
    public function store(Request $request): JsonResponse
    {
        // Sanctum starts a session only for the addresses in SANCTUM_STATEFUL_DOMAINS
        abort_unless($request->hasSession(), 403, 'Log in from the admin website.');

        $data = $request->validate([
            'email' => ['required', 'email'],
            'password' => ['required', 'string'],
        ]);

        $isAdmin = fn (Builder $query) => $query->where('role', 'admin')->whereNull('blocked_at');

        // Same reply for a wrong password and a normal user, so nobody can find out who is an admin
        if (! Auth::guard('web')->attempt([...$data, $isAdmin])) {
            throw ValidationException::withMessages(['email' => ['The email or password is incorrect.']]);
        }

        $request->session()->regenerate();

        return $this->show($request);
    }

    public function show(Request $request): JsonResponse
    {
        return response()->json(['data' => Auth::user()->only('id', 'name', 'email')]);
    }

    public function destroy(Request $request): Response
    {
        Auth::guard('web')->logout();
        if ($request->hasSession()) {
            $request->session()->invalidate();
            $request->session()->regenerateToken();
        }

        return response()->noContent();
    }
}
