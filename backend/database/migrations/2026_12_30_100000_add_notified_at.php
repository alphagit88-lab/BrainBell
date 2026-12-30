<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        foreach (['questions', 'events', 'puzzles'] as $table) {
            Schema::table($table, fn (Blueprint $table) => $table->dateTime('notified_at')->nullable());
        }

        // No alerts for things people can already see
        DB::table('questions')->where('opens_at', '<=', now())->update(['notified_at' => now()]);
        DB::table('events')->where('publish_at', '<=', now())->update(['notified_at' => now()]);
        DB::table('puzzles')->whereDate('show_on', '<=', now())->update(['notified_at' => now()]);
    }

    public function down(): void
    {
        foreach (['questions', 'events', 'puzzles'] as $table) {
            Schema::table($table, fn (Blueprint $table) => $table->dropColumn('notified_at'));
        }
    }
};
