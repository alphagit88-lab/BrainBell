<?php

namespace App\Http\Controllers\Api\Admin;

use App\Enums\QuestionStatus;
use App\Http\Controllers\Controller;
use App\Models\Answer;
use App\Models\Question;
use App\Models\User;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;

class DashboardController extends Controller
{
    /** The numbers and the question table. Without `from` they cover all time. */
    public function index(Request $request): JsonResponse
    {
        $from = $this->from($request);
        $since = fn (Builder $query) => $query->when($from, fn (Builder $query) => $query->where('created_at', '>=', $from));

        $users = User::where('role', 'user');
        $answers = Answer::query()->tap($since);

        // shortcut: only the newest 200 questions, add pages when there are more
        $questions = Question::query()
            ->withCount(['answers' => $since, 'correctAnswers' => $since])
            ->orderByRaw('status = ? desc', [QuestionStatus::Draft->value]) // drafts still need work
            ->orderByDesc('opens_at')
            ->orderByDesc('id')
            ->limit(200)
            ->get();

        return response()->json(['data' => [
            'users' => $users->count(),
            'new_users' => $users->clone()->tap($since)->count(),
            'players' => $answers->clone()->distinct()->count('user_id'),
            'answers' => $answers->count(),
            'correct' => $answers->clone()->where('is_correct', true)->count(),
            'questions' => $questions->map(fn (Question $question) => [
                'id' => $question->id,
                'body' => $question->body,
                'status' => match (true) {
                    $question->isAccepting() => 'Open',
                    $question->isLocked() => 'Closed', // also a live one whose time is over
                    $question->status === QuestionStatus::Scheduled => 'Scheduled',
                    default => 'Draft',
                },
                'opens_at' => $question->opens_at,
                'closes_at' => $question->closes_at,
                'answers' => $question->answers_count,
                'correct' => $question->correct_answers_count,
            ]),
        ]]);
    }

    /** Who answered what, newest first. */
    public function answers(Request $request): JsonResponse
    {
        $from = $this->from($request);
        $filters = $request->validate([
            'question_id' => ['nullable', 'integer'],
            'result' => ['nullable', 'in:correct,wrong'],
        ]);

        $page = Answer::query()
            ->with(['user:id,name,email', 'question:id,body', 'option:id,body'])
            ->when($from, fn (Builder $query) => $query->where('created_at', '>=', $from))
            ->when($filters['question_id'] ?? null, fn (Builder $query, $id) => $query->where('question_id', $id))
            ->when($filters['result'] ?? null, fn (Builder $query, $result) => $query->where('is_correct', $result === 'correct'))
            ->latest()
            ->orderByDesc('id')
            ->paginate(20);

        return response()->json(['data' => [
            'total' => $page->total(),
            'pages' => $page->lastPage(),
            'items' => $page->map(fn (Answer $answer) => [
                'id' => $answer->id,
                'user' => $answer->user->name,
                'email' => $answer->user->email,
                'question' => $answer->question->body,
                'answer' => $answer->option->body,
                'is_correct' => $answer->is_correct,
                'created_at' => $answer->created_at,
            ]),
        ]]);
    }

    /** App users, newest first. `from` filters on the day they joined. */
    public function users(Request $request): JsonResponse
    {
        $from = $this->from($request);
        $search = $request->validate(['search' => ['nullable', 'string', 'max:100']])['search'] ?? null;

        $page = User::where('role', 'user')
            ->when($from, fn (Builder $query) => $query->where('created_at', '>=', $from))
            ->when($search, fn (Builder $query) => $query->whereAny(['name', 'email'], 'like', '%'.addcslashes($search, '%_\\').'%'))
            ->withCount(['answers', 'answers as correct_count' => fn (Builder $query) => $query->where('is_correct', true)])
            ->withSum('answers', 'points_awarded')
            ->latest()
            ->orderByDesc('id')
            ->paginate(20);

        return response()->json(['data' => [
            'total' => $page->total(),
            'pages' => $page->lastPage(),
            'items' => $page->map(fn (User $user) => [
                'id' => $user->id,
                'name' => $user->name,
                'email' => $user->email,
                'joined_at' => $user->created_at,
                'blocked' => $user->blocked_at !== null,
                'answers' => $user->answers_count,
                'correct' => $user->correct_count,
                'points' => (int) $user->answers_sum_points_awarded,
            ]),
        ]]);
    }

    /** A blocked user cannot log in or use the app. Their answers stay. */
    public function block(Request $request, User $user): Response
    {
        $blocked = $request->validate(['blocked' => ['required', 'boolean']])['blocked'];
        abort_if($user->role !== 'user', 404);
        $user->forceFill(['blocked_at' => $blocked ? now() : null])->save();

        return response()->noContent();
    }

    /** The browser sends the start of the period, because "today" depends on the admin's time zone. */
    private function from(Request $request): ?Carbon
    {
        $from = $request->validate(['from' => ['nullable', 'date']])['from'] ?? null;

        return $from ? Carbon::parse($from)->utc() : null;
    }
}
