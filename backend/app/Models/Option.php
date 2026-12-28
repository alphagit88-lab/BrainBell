<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

#[Fillable(['question_id', 'body', 'is_correct', 'sort'])]
class Option extends Model
{
    // Do not add is_correct to $hidden: the admin form would load it as "off"
    // and overwrite it on save. QuestionResource already keeps it out of the API.

    protected function casts(): array
    {
        return ['is_correct' => 'boolean'];
    }
}
