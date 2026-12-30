<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** A Daily Brain Spark puzzle: no timer and no points. */
#[Fillable(['kind', 'body', 'answer', 'show_on'])]
class Puzzle extends Model
{
    public const KINDS = ['song', 'word', 'memory'];

    protected function casts(): array
    {
        return ['show_on' => 'date:Y-m-d'];
    }
}
