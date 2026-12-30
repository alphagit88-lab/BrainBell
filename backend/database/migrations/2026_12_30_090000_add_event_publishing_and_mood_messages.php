<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('events', function (Blueprint $table) {
            $table->dateTime('publish_at')->nullable()->index(); // null is a draft
        });

        Schema::create('event_user', function (Blueprint $table) {
            $table->foreignId('event_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->timestamp('created_at')->useCurrent();
            $table->primary(['event_id', 'user_id']);
        });

        Schema::create('mood_messages', function (Blueprint $table) {
            $table->id();
            $table->string('mood', 10);
            $table->string('body', 300);
            $table->date('show_on')->nullable(); // null is every day
            $table->timestamps();
        });

        // The messages the app has shown until now, so the admin can edit them
        DB::table('mood_messages')->insert(array_map(fn ($row) => $row + ['created_at' => now(), 'updated_at' => now()], [
            ['mood' => 'good', 'body' => "That's wonderful to hear! Enjoy the rest of your day."],
            ['mood' => 'okay', 'body' => 'Thanks for sharing. A small walk or a nice drink can brighten the day.'],
            ['mood' => 'low', 'body' => 'Thank you for telling us. Be kind to yourself today. Talking to someone you trust can help.'],
        ]));
    }

    public function down(): void
    {
        Schema::dropIfExists('mood_messages');
        Schema::dropIfExists('event_user');
        Schema::table('events', fn (Blueprint $table) => $table->dropColumn('publish_at'));
    }
};
