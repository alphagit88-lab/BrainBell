<?php

namespace App\Models;

use App\Enums\QuestionStatus;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

#[Fillable(['body', 'image_path', 'explanation', 'category', 'difficulty', 'points', 'status', 'opens_at', 'closes_at'])]
class Question extends Model
{
    protected function casts(): array
    {
        return [
            'status' => QuestionStatus::class,
            'opens_at' => 'datetime',
            'closes_at' => 'datetime',
        ];
    }

    public function options(): HasMany
    {
        return $this->hasMany(Option::class)->orderBy('sort');
    }

    public function answers(): HasMany
    {
        return $this->hasMany(Answer::class);
    }

    public function correctAnswers(): HasMany
    {
        return $this->hasMany(Answer::class)->where('is_correct', true);
    }

    /** Rule 3: the server's clock decides. */
    public function isAccepting(): bool
    {
        return $this->status === QuestionStatus::Live
            && $this->closes_at !== null
            && now()->lt($this->closes_at);
    }

    /** Rule 4: no edits once users can see it. */
    public function isLocked(): bool
    {
        return in_array($this->status, [QuestionStatus::Live, QuestionStatus::Closed], true);
    }

    public function isVisible(): bool
    {
        return $this->isLocked();
    }
}
