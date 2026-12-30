<?php

namespace App\Models;

use App\Enums\QuestionStatus;
use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Builder;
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
        return $this->isVisible()
            && $this->status !== QuestionStatus::Closed
            && $this->closes_at !== null
            && now()->lt($this->closes_at);
    }

    /** Rule 4: no edits once users can see it. */
    public function isLocked(): bool
    {
        return in_array($this->status, [QuestionStatus::Live, QuestionStatus::Closed], true)
            || ($this->status === QuestionStatus::Scheduled && $this->opens_at?->lte(now()));
    }

    /** The same rule as isLocked(): a scheduled question opens by the clock, without waiting for a job. */
    public function scopeVisible(Builder $query): void
    {
        $query->where(fn (Builder $query) => $query
            ->whereIn('status', [QuestionStatus::Live, QuestionStatus::Closed])
            ->orWhere(fn (Builder $query) => $query
                ->where('status', QuestionStatus::Scheduled)
                ->where('opens_at', '<=', now())));
    }

    public function isVisible(): bool
    {
        return $this->isLocked();
    }
}
