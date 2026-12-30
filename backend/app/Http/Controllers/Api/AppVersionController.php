<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\AppVersion;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class AppVersionController extends Controller
{
    /** Works without login, because a version can be too old to log in. */
    public function __invoke(Request $request): JsonResponse
    {
        $version = $request->validate(['version' => ['required', 'string', AppVersion::FORMAT]])['version'];
        $current = AppVersion::firstOrFail();

        return response()->json(['data' => ['update' => $current->updateFor($version), 'message' => $current->message]]);
    }
}
