<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Event;
use App\Models\MoodMessage;
use App\Models\Puzzle;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;

/** The "Today for you" part of the app. The admin website fills it. */
class TodayController extends Controller
{
    public function show(Request $request): JsonResponse
    {
        $day = $this->day($request);
        $user = $request->user();

        // shortcut: the next 100 events, add pages when there are more
        $events = Event::upcoming()
            ->withExists(['interestedUsers as interested' => fn ($query) => $query->whereKey($user->id)])
            ->orderBy('starts_at')
            ->orderBy('id')
            ->limit(100)
            ->get();

        return response()->json(['data' => [
            'events' => $events->map(fn (Event $event) => [
                ...$event->only('id', 'title', 'kind', 'place', 'details', 'interested'),
                'starts_at' => $event->starts_at->toIso8601String(),
            ]),
            'puzzles' => Puzzle::whereDate('show_on', $day)->orderBy('id')->get(['id', 'kind', 'body', 'answer']),
            'mood_messages' => (object) $this->moodMessages($day),
        ]]);
    }

    public function interested(Request $request, int $event): Response
    {
        $on = $request->validate(['interested' => ['required', 'boolean']])['interested'];
        $event = Event::upcoming()->findOrFail($event);

        if ($on) {
            $event->interestedUsers()->newPivotStatement()
                ->insertOrIgnore(['event_id' => $event->id, 'user_id' => $request->user()->id]); // two quick taps are fine
        } else {
            $event->interestedUsers()->detach($request->user()->id);
        }

        return response()->noContent();
    }

    /** One message for each mood: today's own message, or else one of the everyday ones in turn. */
    private function moodMessages(Carbon $day): array
    {
        return MoodMessage::where(fn ($query) => $query->whereNull('show_on')->orWhereDate('show_on', $day))
            ->orderBy('id')
            ->get()
            ->groupBy('mood')
            ->map(function ($messages) use ($day) {
                $special = $messages->whereNotNull('show_on')->values();
                $choices = $special->isEmpty() ? $messages : $special;

                return $choices[$day->dayOfYear % $choices->count()]->body;
            })
            ->all();
    }

    /** The user's own date. A phone with a wrong clock gets the server's date. */
    private function day(Request $request): Carbon
    {
        $day = $request->validate(['date' => ['required', 'date_format:Y-m-d']])['date'];
        $day = Carbon::createFromFormat('!Y-m-d', $day);

        return abs($day->diffInDays(today())) <= 1 ? $day : today();
    }
}
