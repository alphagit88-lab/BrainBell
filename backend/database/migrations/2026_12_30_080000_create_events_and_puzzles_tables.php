<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('events', function (Blueprint $table) {
            $table->id();
            $table->string('title', 120);
            $table->string('kind', 20);
            $table->dateTime('starts_at')->index();
            $table->string('place', 160);
            $table->text('details')->nullable();
            $table->timestamps();
        });

        Schema::create('puzzles', function (Blueprint $table) {
            $table->id();
            $table->string('kind', 20);
            $table->text('body');
            $table->string('answer');
            $table->date('show_on')->index();
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('puzzles');
        Schema::dropIfExists('events');
    }
};
