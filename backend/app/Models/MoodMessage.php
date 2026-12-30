<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** The kind words after a mood check-in. The mood itself stays on the user's phone. */
#[Fillable(['mood', 'body', 'show_on'])]
class MoodMessage extends Model
{
    public const MOODS = ['good', 'okay', 'low'];

    protected function casts(): array
    {
        return ['show_on' => 'date:Y-m-d'];
    }
}
