<?php

namespace App\Http\Controllers\Api\Admin;

use App\Enums\QuestionStatus;
use App\Http\Controllers\Controller;
use App\Models\Question;
use Closure;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

class QuestionController extends Controller
{
    public function show(Question $question): JsonResponse
    {
        return response()->json(['data' => [
            ...$question->only('id', 'body', 'explanation', 'points', 'opens_at', 'closes_at'),
            'options' => $question->options->pluck('body'),
            'correct' => $question->options->search(fn ($option) => $option->is_correct),
        ]]);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $this->validated($request);
        $question = DB::transaction(fn () => $this->save(new Question, $data));

        return response()->json(['data' => ['id' => $question->id]], 201);
    }

    public function update(Request $request, Question $question): Response
    {
        $data = $this->validated($request);
        $this->whileNotOpened($question, fn (Question $question) => $this->save($question, $data));

        return response()->noContent();
    }

    public function destroy(Question $question): Response
    {
        $this->whileNotOpened($question, fn (Question $question) => $question->delete());

        return response()->noContent();
    }

    /** Ends an open question early. This is also the way out when a live question has a mistake. */
    public function close(Question $question): Response
    {
        abort_unless($question->isAccepting(), 409, 'This question is not open.');
        $question->update(['status' => QuestionStatus::Closed, 'closes_at' => now()]);

        return response()->noContent();
    }

    /** Rule 4: users may already have seen or answered an opened question. */
    private function whileNotOpened(Question $question, Closure $change): void
    {
        DB::transaction(function () use ($question, $change) {
            $question = Question::lockForUpdate()->findOrFail($question->id);
            abort_if($question->isLocked(), 409, 'This question has already opened, so it cannot be changed.');
            $change($question);
        });
    }

    private function save(Question $question, array $data): Question
    {
        $question->fill([
            'body' => $data['body'],
            'explanation' => $data['explanation'] ?? null,
            'points' => $data['points'],
            'status' => $data['publish'] ? QuestionStatus::Scheduled : QuestionStatus::Draft,
            'opens_at' => $this->utc($data['opens_at'] ?? null),
            'closes_at' => $this->utc($data['closes_at'] ?? null),
        ])->save();

        // Nobody can have answered yet, so replacing the options loses nothing
        $question->options()->delete();
        foreach ($data['options'] as $i => $body) {
            $question->options()->create(['body' => $body, 'is_correct' => $i === (int) $data['correct'], 'sort' => $i]);
        }

        return $question;
    }

    private function utc(?string $time): ?Carbon
    {
        return $time ? Carbon::parse($time)->utc() : null;
    }

    private function validated(Request $request): array
    {
        $publish = $request->boolean('publish');

        return $request->validate([
            'body' => ['required', 'string', 'max:500'],
            'explanation' => ['nullable', 'string', 'max:1000'],
            'points' => ['required', 'integer', 'between:1,1000'],
            'options' => ['required', 'list', 'size:4'],
            'options.*' => ['required', 'string', 'max:255', 'distinct:ignore_case'],
            'correct' => ['required', 'integer', 'between:0,3'],
            'publish' => ['required', 'boolean'],
            'opens_at' => [$publish ? 'required' : 'nullable', 'date'],
            'closes_at' => [$publish ? 'required' : 'nullable', 'date', 'after:opens_at', ...($publish ? ['after:now'] : [])],
        ], [
            'options.*.required' => 'Please write all 4 answers.',
            'options.*.distinct' => 'Two answers are the same. Each answer must be different.',
            'correct.required' => 'Please choose the correct answer.',
            'opens_at.required' => 'Please choose when the question opens.',
            'closes_at.required' => 'Please choose when the question closes.',
            'closes_at.after' => 'The closing time must be in the future and after the opening time.',
        ]);
    }
}
