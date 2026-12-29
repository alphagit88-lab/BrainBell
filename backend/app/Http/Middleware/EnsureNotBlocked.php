<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class EnsureNotBlocked
{
    public function handle(Request $request, Closure $next): Response
    {
        abort_if($request->user()?->blocked_at !== null, 403, 'This account is blocked.');

        return $next($request);
    }
}
