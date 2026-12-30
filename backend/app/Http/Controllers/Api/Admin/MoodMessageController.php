<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use App\Models\MoodMessage;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Validation\Rule;

class MoodMessageController extends Controller
{
    public function index(): JsonResponse
    {
        $page = MoodMessage::orderByDesc('show_on')->orderBy('id')->paginate(20);

        return response()->json(['data' => ['total' => $page->total(), 'pages' => $page->lastPage(), 'items' => $page->items()]]);
    }

    public function store(Request $request): JsonResponse
    {
        return response()->json(['data' => MoodMessage::create($this->validated($request))], 201);
    }

    public function update(Request $request, MoodMessage $moodMessage): Response
    {
        $moodMessage->update($this->validated($request));

        return response()->noContent();
    }

    public function destroy(MoodMessage $moodMessage): Response
    {
        $moodMessage->delete();

        return response()->noContent();
    }

    private function validated(Request $request): array
    {
        return $request->validate([
            'mood' => ['required', Rule::in(MoodMessage::MOODS)],
            'body' => ['required', 'string', 'max:300'],
            'show_on' => ['present', 'nullable', 'date_format:Y-m-d'],
        ]);
    }
}
