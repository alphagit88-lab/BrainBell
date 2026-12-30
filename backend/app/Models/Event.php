<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;

#[Fillable(['title', 'kind', 'starts_at', 'place', 'details', 'publish_at'])]
class Event extends Model
{
    public const KINDS = ['show', 'trip', 'checkup', 'charity', 'tour'];

    protected function casts(): array
    {
        return ['starts_at' => 'datetime', 'publish_at' => 'datetime'];
    }

    public function interestedUsers(): BelongsToMany
    {
        return $this->belongsToMany(User::class);
    }

    /** What app users see: published and not started yet. */
    public function scopeUpcoming(Builder $query): void
    {
        $query->where('publish_at', '<=', now())->where('starts_at', '>', now());
    }

    public function status(): string
    {
        return match (true) {
            $this->publish_at === null => 'Draft',
            $this->starts_at->isPast() => 'Over',
            $this->publish_at->isFuture() => 'Scheduled',
            default => 'In app',
        };
    }
}
