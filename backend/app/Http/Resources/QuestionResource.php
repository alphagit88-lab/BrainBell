<?php

namespace App\Http\Resources;

use App\Models\Question;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\Storage;

/**
 * Expects `options` and `answers` to be loaded, with `answers` limited to the current user.
 *
 * @mixin Question
 */
class QuestionResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $mine = $this->answers->first();
        $accepting = $this->isAccepting();
        $reveal = $mine !== null || ! $accepting;

        return [
            'id' => $this->id,
            'body' => $this->body,
            'image_url' => $this->image_path ? Storage::disk('public')->url($this->image_path) : null,
            'category' => $this->category,
            'difficulty' => $this->difficulty,
            'points' => $this->points,
            'opens_at' => $this->opens_at?->toIso8601String(),
            'closes_at' => $this->closes_at?->toIso8601String(),
            'can_answer' => $accepting && $mine === null,
            'options' => $this->options->map(fn ($o) => ['id' => $o->id, 'body' => $o->body])->values(),
            'my_answer' => $mine ? [
                'option_id' => $mine->option_id,
                'is_correct' => $mine->is_correct,
                'points_awarded' => $mine->points_awarded,
            ] : null,
            'correct_option_id' => $this->when($reveal, fn () => $this->options->firstWhere('is_correct', true)?->id),
            'explanation' => $this->when($reveal, fn () => $this->explanation),
        ];
    }
}
