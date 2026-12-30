<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use App\Models\AppVersion;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Validation\ValidationException;

class AppVersionController extends Controller
{
    public function show(): JsonResponse
    {
        return response()->json(['data' => AppVersion::firstOrFail()->only('latest', 'minimum', 'message')]);
    }

    public function update(Request $request): Response
    {
        $data = $request->validate([
            'latest' => ['required', 'string', AppVersion::FORMAT],
            'minimum' => ['required', 'string', AppVersion::FORMAT],
            'message' => ['present', 'nullable', 'string', 'max:200'],
        ], ['regex' => 'Write the :attribute version like 1.2 or 1.2.3.'], ['latest' => 'newest', 'minimum' => 'oldest']);

        if (AppVersion::isOlder($data['latest'], $data['minimum'])) { // would lock out everyone
            throw ValidationException::withMessages(['minimum' => 'The oldest version cannot be higher than the newest version.']);
        }
        AppVersion::firstOrFail()->update($data);

        return response()->noContent();
    }
}
