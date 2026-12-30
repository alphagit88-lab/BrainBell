<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use App\Models\Event;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;
use Illuminate\Validation\Rule;

class EventController extends Controller
{
    public function index(): JsonResponse
    {
        $page = Event::withCount('interestedUsers as interested')->orderByDesc('starts_at')->orderByDesc('id')->paginate(20);

        return response()->json(['data' => ['total' => $page->total(), 'pages' => $page->lastPage(), 'items' => $page->map(fn (Event $event) => [
            ...$event->attributesToArray(), 'status' => $event->status(),
        ])]]);
    }

    /** The people who tapped "Interested". */
    public function show(Event $event): JsonResponse
    {
        return response()->json(['data' => $event->interestedUsers()->orderBy('name')->get(['users.id', 'name', 'email'])->makeHidden('pivot')]);
    }

    public function store(Request $request): JsonResponse
    {
        return response()->json(['data' => Event::create($this->validated($request))], 201);
    }

    public function update(Request $request, Event $event): Response
    {
        $event->update($this->validated($request));

        return response()->noContent();
    }

    public function destroy(Event $event): Response
    {
        $event->delete();

        return response()->noContent();
    }

    private function validated(Request $request): array
    {
        $data = $request->validate([
            'title' => ['required', 'string', 'max:120'],
            'kind' => ['required', Rule::in(Event::KINDS)],
            'publish_at' => ['present', 'nullable', 'date'],
            'starts_at' => ['required', 'date', ...($request->filled('publish_at') ? ['after:publish_at'] : [])],
            'place' => ['required', 'string', 'max:160'],
            'details' => ['nullable', 'string', 'max:2000'],
        ], ['starts_at.after' => 'The event must start after the time it appears in the app.']);

        return [
            ...$data,
            'starts_at' => Carbon::parse($data['starts_at'])->utc(),
            'publish_at' => $data['publish_at'] ? Carbon::parse($data['publish_at'])->utc() : null,
        ];
    }
}
