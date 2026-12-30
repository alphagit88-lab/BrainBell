<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Attributes\Fillable;
use Illuminate\Database\Eloquent\Model;

/** Which app versions are new, old or too old. The table has one row, which the admin edits. */
#[Fillable(['latest', 'minimum', 'message'])]
class AppVersion extends Model
{
    public const FORMAT = 'regex:/^\d{1,4}(\.\d{1,4}){1,2}$/D';

    /** What someone with `$version` has to do: none, optional or required. */
    public function updateFor(string $version): string
    {
        return match (true) {
            self::isOlder($version, $this->minimum) => 'required',
            self::isOlder($version, $this->latest) => 'optional',
            default => 'none',
        };
    }

    public static function isOlder(string $a, string $b): bool
    {
        $short = fn (string $version) => preg_replace('/(\.0+)+$/', '', $version); // PHP thinks 1.0 is older than 1.0.0

        return version_compare($short($a), $short($b), '<');
    }
}
