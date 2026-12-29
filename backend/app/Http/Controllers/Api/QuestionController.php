<?php

namespace App\Http\Controllers\Api;

use App\Enums\QuestionStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\QuestionResource;
use App\Models\Answer;
use App\Models\Question;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

class QuestionController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $questions = Question::query()
            ->whereIn('status', [QuestionStatus::Live, QuestionStatus::Closed])
            ->with($this->relationsFor($request))
            ->orderByDesc('opens_at')
            ->orderByDesc('id')
            ->paginate(20);

        return QuestionResource::collection($questions);
    }

    public function show(Request $request, Question $question): QuestionResource
    {
        abort_unless($question->isVisible(), 404);

        return new QuestionResource($question->load($this->relationsFor($request)));
    }

    public function answer(Request $request, Question $question): QuestionResource
    {
        abort_unless($question->isVisible(), 404);
        abort_unless($question->isAccepting(), 409, 'This question has closed.');

        $data = $request->validate([
            'option_id' => [
                'required', 'integer',
                Rule::exists('options', 'id')->where('question_id', $question->id),
            ],
        ]);

        $isCorrect = $question->options()
            ->whereKey($data['option_id'])
            ->where('is_correct', true)
            ->exists();

        try {
            Answer::create([
                'user_id' => $request->user()->id,
                'question_id' => $question->id,
                'option_id' => $data['option_id'],
                'is_correct' => $isCorrect,
                'points_awarded' => $isCorrect ? $question->points : 0,
            ]);
        } catch (UniqueConstraintViolationException) {
            abort(409, 'You have already answered this question.');
        }

        return new QuestionResource($question->load($this->relationsFor($request)));
    }

    /** Only ever load the current user's own answer. */
    private function relationsFor(Request $request): array
    {
        return [
            'options',
            'answers' => fn ($query) => $query->where('user_id', $request->user()->id),
        ];
    }
}
