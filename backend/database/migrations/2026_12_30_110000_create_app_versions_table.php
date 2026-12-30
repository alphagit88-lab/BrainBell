<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('app_versions', function (Blueprint $table) { // always one row
            $table->id();
            $table->string('latest', 20);
            $table->string('minimum', 20);
            $table->string('message', 200)->nullable();
            $table->timestamps();
        });

        DB::table('app_versions')->insert(['latest' => '1.0', 'minimum' => '1.0', 'created_at' => now(), 'updated_at' => now()]);
    }

    public function down(): void
    {
        Schema::dropIfExists('app_versions');
    }
};
