# BrainBell: build guide

A native Android quiz app with a Laravel + MySQL backend and a web admin panel, built from an empty folder to a Google Play release.

The PHP code here is syntax-checked but has not been run as a full project, and the Kotlin has not been compiled. Test at each "Done when" line before moving on.

You can follow this by hand, or put it in your repo root and give it to an AI coding tool one phase at a time (section 15 has ready prompts).

**Contents**

1. [What you are building](#1-what-you-are-building)
2. [Rules the system must follow](#2-rules-the-system-must-follow)
3. [Tech stack](#3-tech-stack)
4. [Folder structure](#4-folder-structure)
5. [Database](#5-database)
6. [API contract](#6-api-contract)
7. [Phase 1: backend setup](#7-phase-1-backend-setup)
8. [Phase 2: API](#8-phase-2-api)
9. [Phase 3: admin panel](#9-phase-3-admin-panel)
10. [Phase 4: scheduling and notifications](#10-phase-4-scheduling-and-notifications)
11. [Phase 5: Android app](#11-phase-5-android-app)
12. [Phase 6: testing](#12-phase-6-testing)
13. [Phase 7: deploy the server](#13-phase-7-deploy-the-server)
14. [Phase 8: release on Google Play](#14-phase-8-release-on-google-play)
15. [Prompts for an AI coding tool](#15-prompts-for-an-ai-coding-tool)
16. [Common problems](#16-common-problems)

---

## 1. What you are building

| Part | Who uses it | What it does |
| --- | --- | --- |
| Android app | Users | Register, get notified, answer, see the correct answer, see history and points |
| Admin panel (web) | Admins | Write questions and answers, set open and close times, see results, manage users |
| Laravel server | Both | Stores everything, opens questions on time, sends notifications, checks answers |

One question's journey:

```text
ADMIN PANEL              LARAVEL SERVER                    ANDROID APP
Write question  ------>  Save as "scheduled"
                         Every minute: is it time?
                         Yes -> set "live", send push -->  Notification arrives
                                                           User taps it, question opens
                         Check answer  <-----------------  User picks an option
                         Save result, points
See results     <------                 ---------------->  Right / wrong + correct answer
```

## 2. Rules the system must follow

These matter more than any screen. Test each one.

1. **Never send the correct answer early.** The API includes `correct_option_id` and `explanation` only when this user has answered, or the question has closed.
2. **One attempt per user per question.** Enforced by a unique index in MySQL, not only in code.
3. **The server's clock decides.** The app never decides whether an answer is on time.
4. **Lock a question once it is live.** Its options, points and open time cannot change.
5. **A question opens once.** Two scheduler runs must not send two notifications.
6. **The notification is only a hint.** If it never arrives, the question still shows in the app.
7. **Store all times in UTC.** Admins type Sri Lanka time; phones show the user's local time.
8. **Admin and user are different roles.** Registering through the app can never create an admin.

Question status:

```text
draft --(admin schedules)--> scheduled --(open time)--> live --(close time or admin closes)--> closed
```

## 3. Tech stack

Checked in December 2026.

| Layer | Use | Note |
| --- | --- | --- |
| Backend | Laravel 13, PHP 8.3+ | Security fixes until March 2028 |
| Database | MySQL 8 | |
| API login | Laravel Sanctum | One token per phone |
| Admin panel | Filament 5 | Runs inside the Laravel project |
| Push | Firebase Cloud Messaging with `kreait/laravel-firebase` 7 | No cost |
| Queue | Laravel database queue | No Redis needed at this size |
| Android | Kotlin, Jetpack Compose, Material 3 | Compose BOM `2026.12.00` |
| Android networking | Retrofit, OkHttp, kotlinx.serialization | |
| Android images | Coil | |
| Android SDK levels | `minSdk 26`, `targetSdk 36` | API 36 is required for new phone apps on Google Play |

**Install first:** PHP 8.3+, Composer, MySQL 8, Node.js LTS, Git, Android Studio (latest stable), and Postman or Bruno for testing the API. PHP needs the `mbstring`, `xml`, `curl`, `intl`, `zip`, `gd` and `pdo_mysql` extensions.

## 4. Folder structure

```text
brainbell/
├── README.md                      <- this guide
├── backend/                       <- Laravel: API + admin panel
│   ├── app/
│   │   ├── Console/Commands/TickQuestions.php
│   │   ├── Enums/QuestionStatus.php
│   │   ├── Filament/Resources/    <- admin screens
│   │   ├── Http/Controllers/Api/  <- app endpoints
│   │   ├── Http/Middleware/EnsureNotBlocked.php
│   │   ├── Http/Resources/QuestionResource.php
│   │   ├── Jobs/                  <- push notifications
│   │   ├── Models/
│   │   └── Policies/QuestionPolicy.php
│   ├── database/migrations/
│   ├── routes/api.php
│   └── tests/Feature/QuestionRulesTest.php
└── android/                       <- Android Studio project
    └── app/src/main/java/com/brainbell/quiz/
        ├── data/                  <- API, session, repository
        ├── push/                  <- notifications
        ├── ui/                    <- screens and view models
        ├── QuizApp.kt
        └── MainActivity.kt
```

The package name is `com.brainbell.quiz`. Change it before you start if you want a different one. It cannot be changed after release.

## 5. Database

| Table | Main columns | Why |
| --- | --- | --- |
| `users` | name, email, password, role, blocked_at | Users and admins; `role` is `user` or `admin` |
| `questions` | body, image_path, explanation, category, difficulty, points, status, opens_at, closes_at | One row per question |
| `options` | question_id, body, is_correct, sort | 2 to 6 per question, exactly one correct |
| `answers` | user_id, question_id, option_id, is_correct, points_awarded | Unique on (user_id, question_id) |
| `devices` | user_id, fcm_token | One row per phone that gets notifications |

```text
users 1---* answers *---1 questions 1---* options
users 1---* devices
```

Total points are always calculated from `answers`. Storing a second total on `users` can drift out of step.

## 6. API contract

Base URL: `https://yourdomain.com/api/v1`. Send `Accept: application/json` on every request, and `Authorization: Bearer <token>` after login.

| Method | Path | Login | Purpose |
| --- | --- | --- | --- |
| POST | `/auth/register` | No | Create account, returns token |
| POST | `/auth/login` | No | Returns token |
| POST | `/auth/forgot-password` | No | Sends reset email |
| POST | `/auth/logout` | Yes | Deletes this token and this phone |
| GET | `/me` | Yes | Profile, points, accuracy |
| PATCH | `/me` | Yes | Change name |
| DELETE | `/me` | Yes | Delete account (needs password) |
| PUT | `/devices` | Yes | Save this phone's push token |
| GET | `/questions?page=1` | Yes | Live and past questions, newest first |
| GET | `/questions/{id}` | Yes | One question |
| POST | `/questions/{id}/answer` | Yes | Submit an answer |

**Question before answering** (note: no correct answer)

```json
{
  "data": {
    "id": 12,
    "body": "Which number comes next: 2, 6, 12, 20, ?",
    "image_url": null,
    "category": "Number patterns",
    "difficulty": "medium",
    "points": 10,
    "opens_at": "2027-01-10T03:30:00+00:00",
    "closes_at": "2027-01-10T15:30:00+00:00",
    "can_answer": true,
    "options": [
      { "id": 45, "body": "28" },
      { "id": 46, "body": "30" },
      { "id": 47, "body": "32" }
    ],
    "my_answer": null
  }
}
```

**After `POST /questions/12/answer` with `{ "option_id": 45 }`**, the same object comes back with:

```json
{
  "can_answer": false,
  "my_answer": { "option_id": 45, "is_correct": false, "points_awarded": 0 },
  "correct_option_id": 46,
  "explanation": "The gaps grow by 2 each time: 4, 6, 8, 10. So 20 + 10 = 30."
}
```

| Code | Meaning | What the app does |
| --- | --- | --- |
| 401 | Not logged in, or token removed | Go to login |
| 403 | Account blocked | Log out and show the message |
| 404 | Question not open yet, or does not exist | Show "not available" |
| 409 | Already answered, or closed | Reload the question |
| 422 | Invalid input | Show the field error |
| 429 | Too many tries | Ask the user to wait |

---

## 7. Phase 1: backend setup

### 7.1 Create the project

```bash
mkdir brainbell && cd brainbell
composer create-project laravel/laravel backend "^13.0"
cd backend
php artisan install:api
composer require filament/filament:"^5.0" kreait/laravel-firebase:"^7.1"
php artisan filament:install --panels
```

Keep the panel ID as `admin` when asked. On Windows PowerShell, use `~5.0` instead of `^5.0`.

Create the database:

```sql
CREATE DATABASE brainbell CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'brainbell'@'localhost' IDENTIFIED BY 'choose-a-strong-password';
GRANT ALL PRIVILEGES ON brainbell.* TO 'brainbell'@'localhost';
```

Edit `backend/.env`:

```ini
APP_NAME="BrainBell"
APP_URL=http://localhost:8000
APP_TIMEZONE=UTC

DB_CONNECTION=mysql
DB_HOST=127.0.0.1
DB_PORT=3306
DB_DATABASE=brainbell
DB_USERNAME=brainbell
DB_PASSWORD=choose-a-strong-password

QUEUE_CONNECTION=database
MAIL_MAILER=log
FIREBASE_CREDENTIALS=storage/app/firebase-auth.json
```

Check that `config/app.php` has `'timezone' => 'UTC'`. Add `storage/app/firebase-auth.json` to `.gitignore` now, before that file exists.

### 7.2 Migrations

```bash
php artisan make:migration add_role_to_users_table
php artisan make:migration create_quiz_tables
```

`..._add_role_to_users_table.php`

```php
<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->string('role', 20)->default('user')->index();
            $table->timestamp('blocked_at')->nullable();
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table) {
            $table->dropColumn(['role', 'blocked_at']);
        });
    }
};
```

`..._create_quiz_tables.php`

```php
<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('questions', function (Blueprint $table) {
            $table->id();
            $table->text('body');
            $table->string('image_path')->nullable();
            $table->text('explanation')->nullable();
            $table->string('category', 60)->nullable();
            $table->string('difficulty', 20)->default('medium');
            $table->unsignedSmallInteger('points')->default(10);
            $table->string('status', 20)->default('draft');
            $table->dateTime('opens_at')->nullable();
            $table->dateTime('closes_at')->nullable();
            $table->timestamps();

            $table->index(['status', 'opens_at']);
            $table->index(['status', 'closes_at']);
        });

        Schema::create('options', function (Blueprint $table) {
            $table->id();
            $table->foreignId('question_id')->constrained()->cascadeOnDelete();
            $table->string('body');
            $table->boolean('is_correct')->default(false);
            $table->unsignedTinyInteger('sort')->default(0);
            $table->timestamps();
        });

        Schema::create('answers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->foreignId('question_id')->constrained()->cascadeOnDelete();
            $table->foreignId('option_id')->constrained()->cascadeOnDelete();
            $table->boolean('is_correct');
            $table->unsignedSmallInteger('points_awarded')->default(0);
            $table->timestamps();

            // Rule 2: one attempt per user per question
            $table->unique(['user_id', 'question_id']);
        });

        Schema::create('devices', function (Blueprint $table) {
            $table->id();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('fcm_token', 512)->unique();
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('devices');
        Schema::dropIfExists('answers');
        Schema::dropIfExists('options');
        Schema::dropIfExists('questions');
    }
};
```

### 7.3 Enum and models

`app/Enums/QuestionStatus.php`

```php
<?php

namespace App\Enums;

enum QuestionStatus: string
{
    case Draft = 'draft';
    case Scheduled = 'scheduled';
    case Live = 'live';
    case Closed = 'closed';
}
```

`app/Models/User.php`

```php
<?php

namespace App\Models;

use Filament\Models\Contracts\FilamentUser;
use Filament\Panel;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Laravel\Sanctum\HasApiTokens;

class User extends Authenticatable implements FilamentUser
{
    use HasApiTokens, HasFactory, Notifiable;

    // Do not add role or blocked_at here: a request could then set them
    protected $fillable = ['name', 'email', 'password'];

    protected $hidden = ['password', 'remember_token'];

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'blocked_at' => 'datetime',
            'password' => 'hashed',
        ];
    }

    public function canAccessPanel(Panel $panel): bool
    {
        return $this->role === 'admin' && $this->blocked_at === null;
    }

    public function answers(): HasMany
    {
        return $this->hasMany(Answer::class);
    }

    public function devices(): HasMany
    {
        return $this->hasMany(Device::class);
    }
}
```

`app/Models/Question.php`

```php
<?php

namespace App\Models;

use App\Enums\QuestionStatus;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Question extends Model
{
    protected $fillable = [
        'body', 'image_path', 'explanation', 'category', 'difficulty',
        'points', 'status', 'opens_at', 'closes_at',
    ];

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
        return $this->status === QuestionStatus::Live
            && $this->closes_at !== null
            && now()->lt($this->closes_at);
    }

    /** Rule 4: no edits once users can see it. */
    public function isLocked(): bool
    {
        return in_array($this->status, [QuestionStatus::Live, QuestionStatus::Closed], true);
    }

    public function isVisible(): bool
    {
        return $this->isLocked();
    }
}
```

`app/Models/Option.php`

```php
<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Option extends Model
{
    protected $fillable = ['question_id', 'body', 'is_correct', 'sort'];

    // Do not add is_correct to $hidden: the admin form would load it as "off"
    // and overwrite it on save. QuestionResource already keeps it out of the API.

    protected function casts(): array
    {
        return ['is_correct' => 'boolean'];
    }
}
```

`app/Models/Answer.php`

```php
<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Answer extends Model
{
    protected $fillable = ['user_id', 'question_id', 'option_id', 'is_correct', 'points_awarded'];

    protected function casts(): array
    {
        return ['is_correct' => 'boolean'];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function option(): BelongsTo
    {
        return $this->belongsTo(Option::class);
    }
}
```

`app/Models/Device.php`

```php
<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Device extends Model
{
    protected $fillable = ['user_id', 'fcm_token'];
}
```

### 7.4 Run it

```bash
php artisan migrate
php artisan storage:link
php artisan serve
```

**Done when:** `http://localhost:8000/admin` shows a login page and MySQL has all the tables.

---

## 8. Phase 2: API

### 8.1 Block check middleware

`app/Http/Middleware/EnsureNotBlocked.php`

```php
<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class EnsureNotBlocked
{
    public function handle(Request $request, Closure $next): Response
    {
        abort_if($request->user()?->blocked_at !== null, 403, 'This account is blocked.');

        return $next($request);
    }
}
```

### 8.2 Routes

`routes/api.php`

```php
<?php

use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\ProfileController;
use App\Http\Controllers\Api\QuestionController;
use App\Http\Middleware\EnsureNotBlocked;
use Illuminate\Support\Facades\Route;

Route::prefix('v1')->group(function () {
    Route::middleware('throttle:6,1')->prefix('auth')->group(function () {
        Route::post('register', [AuthController::class, 'register']);
        Route::post('login', [AuthController::class, 'login']);
        Route::post('forgot-password', [AuthController::class, 'forgotPassword']);
    });

    Route::middleware(['auth:sanctum', EnsureNotBlocked::class, 'throttle:60,1'])->group(function () {
        Route::post('auth/logout', [AuthController::class, 'logout']);

        Route::get('me', [ProfileController::class, 'show']);
        Route::patch('me', [ProfileController::class, 'update']);
        Route::delete('me', [ProfileController::class, 'destroy']);
        Route::put('devices', [ProfileController::class, 'saveDevice']);

        Route::get('questions', [QuestionController::class, 'index']);
        Route::get('questions/{question}', [QuestionController::class, 'show']);
        Route::post('questions/{question}/answer', [QuestionController::class, 'answer']);
    });
});
```

### 8.3 Auth controller

`app/Http/Controllers/Api/AuthController.php`

```php
<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Password;
use Illuminate\Validation\Rules\Password as PasswordRule;
use Illuminate\Validation\ValidationException;

class AuthController extends Controller
{
    public function register(Request $request): JsonResponse
    {
        $data = $request->validate([
            'name' => ['required', 'string', 'max:100'],
            'email' => ['required', 'email', 'max:255', 'unique:users,email'],
            'password' => ['required', PasswordRule::min(8)],
            'device_name' => ['required', 'string', 'max:100'],
        ]);

        $user = User::create([
            'name' => $data['name'],
            'email' => $data['email'],
            'password' => $data['password'], // hashed by the model cast
        ]);

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
        ], 201);
    }

    public function login(Request $request): JsonResponse
    {
        $data = $request->validate([
            'email' => ['required', 'email'],
            'password' => ['required', 'string'],
            'device_name' => ['required', 'string', 'max:100'],
        ]);

        $user = User::where('email', $data['email'])->first();

        if (! $user || ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages([
                'email' => ['The email or password is incorrect.'],
            ]);
        }

        abort_if($user->blocked_at !== null, 403, 'This account is blocked.');

        return response()->json([
            'token' => $user->createToken($data['device_name'])->plainTextToken,
        ]);
    }

    public function forgotPassword(Request $request): JsonResponse
    {
        $request->validate(['email' => ['required', 'email']]);

        Password::sendResetLink($request->only('email'));

        // Same reply either way, so nobody can test which emails exist
        return response()->json(['message' => 'If that email is registered, a reset link is on its way.']);
    }

    public function logout(Request $request): Response
    {
        $data = $request->validate(['fcm_token' => ['nullable', 'string', 'max:512']]);

        if (! empty($data['fcm_token'])) {
            $request->user()->devices()->where('fcm_token', $data['fcm_token'])->delete();
        }

        $request->user()->currentAccessToken()->delete();

        return response()->noContent();
    }
}
```

### 8.4 Profile controller

`app/Http/Controllers/Api/ProfileController.php`

```php
<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Device;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\ValidationException;

class ProfileController extends Controller
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user();
        $answered = $user->answers()->count();
        $correct = $user->answers()->where('is_correct', true)->count();

        return response()->json(['data' => [
            'id' => $user->id,
            'name' => $user->name,
            'email' => $user->email,
            'points' => (int) $user->answers()->sum('points_awarded'),
            'answered' => $answered,
            'correct' => $correct,
            'accuracy' => $answered > 0 ? (int) round($correct / $answered * 100) : 0,
        ]]);
    }

    public function update(Request $request): JsonResponse
    {
        $request->user()->update(
            $request->validate(['name' => ['required', 'string', 'max:100']])
        );

        return $this->show($request);
    }

    public function destroy(Request $request): Response
    {
        $data = $request->validate(['password' => ['required', 'string']]);
        $user = $request->user();

        if (! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages(['password' => ['The password is incorrect.']]);
        }

        DB::transaction(function () use ($user) {
            $user->tokens()->delete();
            $user->delete(); // answers and devices go with it (cascade)
        });

        return response()->noContent();
    }

    public function saveDevice(Request $request): Response
    {
        $data = $request->validate(['fcm_token' => ['required', 'string', 'max:512']]);

        // A phone belongs to whoever logged in on it last
        Device::updateOrCreate(
            ['fcm_token' => $data['fcm_token']],
            ['user_id' => $request->user()->id],
        );

        return response()->noContent();
    }
}
```

### 8.5 Question resource (rule 1 lives here)

`app/Http/Resources/QuestionResource.php`

```php
<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\Storage;

/**
 * Expects `options` and `answers` to be loaded, with `answers` limited to the current user.
 *
 * @mixin \App\Models\Question
 */
class QuestionResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $mine = $this->answers->first();
        $accepting = $this->isAccepting();
        $reveal = $mine !== null || ! $accepting;

        return [
            'id' => $this->id,
            'body' => $this->body,
            'image_url' => $this->image_path ? Storage::disk('public')->url($this->image_path) : null,
            'category' => $this->category,
            'difficulty' => $this->difficulty,
            'points' => $this->points,
            'opens_at' => $this->opens_at?->toIso8601String(),
            'closes_at' => $this->closes_at?->toIso8601String(),
            'can_answer' => $accepting && $mine === null,
            'options' => $this->options->map(fn ($o) => ['id' => $o->id, 'body' => $o->body])->values(),
            'my_answer' => $mine ? [
                'option_id' => $mine->option_id,
                'is_correct' => $mine->is_correct,
                'points_awarded' => $mine->points_awarded,
            ] : null,
            'correct_option_id' => $this->when($reveal, fn () => $this->options->firstWhere('is_correct', true)?->id),
            'explanation' => $this->when($reveal, fn () => $this->explanation),
        ];
    }
}
```

### 8.6 Question controller

`app/Http/Controllers/Api/QuestionController.php`

```php
<?php

namespace App\Http\Controllers\Api;

use App\Enums\QuestionStatus;
use App\Http\Controllers\Controller;
use App\Http\Resources\QuestionResource;
use App\Models\Answer;
use App\Models\Question;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Validation\Rule;

class QuestionController extends Controller
{
    public function index(Request $request): AnonymousResourceCollection
    {
        $questions = Question::query()
            ->whereIn('status', [QuestionStatus::Live, QuestionStatus::Closed])
            ->with($this->relationsFor($request))
            ->orderByDesc('opens_at')
            ->orderByDesc('id')
            ->paginate(20);

        return QuestionResource::collection($questions);
    }

    public function show(Request $request, Question $question): QuestionResource
    {
        abort_unless($question->isVisible(), 404);

        return new QuestionResource($question->load($this->relationsFor($request)));
    }

    public function answer(Request $request, Question $question): QuestionResource
    {
        abort_unless($question->isVisible(), 404);
        abort_unless($question->isAccepting(), 409, 'This question has closed.');

        $data = $request->validate([
            'option_id' => [
                'required', 'integer',
                Rule::exists('options', 'id')->where('question_id', $question->id),
            ],
        ]);

        $isCorrect = $question->options()
            ->whereKey($data['option_id'])
            ->where('is_correct', true)
            ->exists();

        try {
            Answer::create([
                'user_id' => $request->user()->id,
                'question_id' => $question->id,
                'option_id' => $data['option_id'],
                'is_correct' => $isCorrect,
                'points_awarded' => $isCorrect ? $question->points : 0,
            ]);
        } catch (UniqueConstraintViolationException) {
            abort(409, 'You have already answered this question.');
        }

        return new QuestionResource($question->load($this->relationsFor($request)));
    }

    /** Only ever load the current user's own answer. */
    private function relationsFor(Request $request): array
    {
        return [
            'options',
            'answers' => fn ($query) => $query->where('user_id', $request->user()->id),
        ];
    }
}
```

### 8.7 Password reset page

The email link opens a small web page, because it must also work on a computer.

`routes/web.php`

```php
<?php

use App\Models\User;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Password;
use Illuminate\Support\Facades\Route;
use Illuminate\Validation\Rules\Password as PasswordRule;

Route::view('/', 'welcome');

Route::get('/reset-password/{token}', fn (Request $request, string $token) => view('reset-password', [
    'token' => $token,
    'email' => $request->query('email'),
]))->name('password.reset');

Route::post('/reset-password', function (Request $request) {
    $request->validate([
        'token' => ['required'],
        'email' => ['required', 'email'],
        'password' => ['required', 'confirmed', PasswordRule::min(8)],
    ]);

    $status = Password::reset(
        $request->only('email', 'password', 'password_confirmation', 'token'),
        function (User $user, string $password) {
            $user->forceFill(['password' => $password])->save();
            $user->tokens()->delete(); // log out every phone
        }
    );

    return $status === Password::PASSWORD_RESET
        ? back()->with('done', 'Password changed. You can log in to the app now.')
        : back()->withErrors(['email' => __($status)]);
})->middleware('throttle:6,1')->name('password.update');
```

`resources/views/reset-password.blade.php`

```html
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Reset password</title>
</head>
<body style="font-family: sans-serif; max-width: 360px; margin: 48px auto; padding: 0 16px">
    <h1>Reset password</h1>

    @if (session('done'))
        <p>{{ session('done') }}</p>
    @else
        @foreach ($errors->all() as $error)
            <p style="color: #b00020">{{ $error }}</p>
        @endforeach

        <form method="POST" action="{{ route('password.update') }}">
            @csrf
            <input type="hidden" name="token" value="{{ $token }}">
            <p><label>Email<br><input type="email" name="email" value="{{ old('email', $email) }}" required></label></p>
            <p><label>New password<br><input type="password" name="password" minlength="8" required></label></p>
            <p><label>Repeat password<br><input type="password" name="password_confirmation" minlength="8" required></label></p>
            <button type="submit">Change password</button>
        </form>
    @endif
</body>
</html>
```

With `MAIL_MAILER=log`, the reset email is written to `storage/logs/laravel.log` while you develop.

### 8.8 Try it

```bash
curl -X POST http://localhost:8000/api/v1/auth/register \
  -H "Accept: application/json" -H "Content-Type: application/json" \
  -d '{"name":"Test","email":"test@example.com","password":"password123","device_name":"curl"}'
```

**Done when:** register, login, `/me` and `/questions` work in Postman, and `/me` without a token returns 401.

---

## 9. Phase 3: admin panel

### 9.1 First admin

```bash
php artisan make:filament-user
php artisan tinker --execute="App\Models\User::where('email', 'admin@example.com')->firstOrFail()->forceFill(['role' => 'admin'])->save();"
```

Use the email you typed in the first command. Until the second command runs, that user is refused at `/admin`, which is correct.

### 9.2 Question screens

```bash
php artisan make:filament-resource Question
php artisan make:policy QuestionPolicy --model=Question
```

Replace the two generated files below and keep the rest.

`app/Filament/Resources/Questions/Schemas/QuestionForm.php`

```php
<?php

namespace App\Filament\Resources\Questions\Schemas;

use App\Models\Question;
use Filament\Forms\Components\DateTimePicker;
use Filament\Forms\Components\FileUpload;
use Filament\Forms\Components\Repeater;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\Textarea;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\Toggle;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;

class QuestionForm
{
    public static function configure(Schema $schema): Schema
    {
        $locked = fn (?Question $record): bool => $record?->isLocked() ?? false;

        return $schema->components([
            Section::make('Question')
                ->disabled($locked)
                ->columnSpanFull()
                ->columns(3)
                ->schema([
                    Textarea::make('body')->label('Question')->required()->rows(3)->columnSpanFull(),
                    FileUpload::make('image_path')
                        ->label('Picture (optional)')
                        ->image()
                        ->disk('public')
                        ->directory('questions')
                        ->visibility('public')
                        ->maxSize(2048)
                        ->columnSpanFull(),
                    TextInput::make('category')->maxLength(60),
                    Select::make('difficulty')
                        ->options(['easy' => 'Easy', 'medium' => 'Medium', 'hard' => 'Hard'])
                        ->default('medium')
                        ->required(),
                    TextInput::make('points')->integer()->minValue(1)->maxValue(1000)->default(10)->required(),
                ]),

            Section::make('Answers')
                ->description('Turn on "Correct" for exactly one option.')
                ->disabled($locked)
                ->columnSpanFull()
                ->schema([
                    Repeater::make('options')
                        ->hiddenLabel()
                        ->relationship()
                        ->orderColumn('sort')
                        ->minItems(2)
                        ->maxItems(6)
                        ->defaultItems(4)
                        ->columns(2)
                        ->schema([
                            TextInput::make('body')->label('Option')->required()->maxLength(255),
                            Toggle::make('is_correct')
                                ->label('Correct')
                                ->inline(false)
                                ->required()             // with distinct(): at least one must be on
                                ->distinct()             // and never more than one
                                ->fixIndistinctState(),  // turning one on turns the others off
                        ]),
                    Textarea::make('explanation')
                        ->helperText('Shown with the correct answer.')
                        ->rows(3),
                ]),

            Section::make('Timing (Sri Lanka time)')
                ->disabled($locked)
                ->columnSpanFull()
                ->columns(3)
                ->schema([
                    Select::make('status')
                        ->options(fn (?Question $record): array => $record?->isLocked()
                            ? ['live' => 'Live', 'closed' => 'Closed']
                            : ['draft' => 'Draft', 'scheduled' => 'Scheduled'])
                        ->default('draft')
                        ->live()
                        ->required(),
                    DateTimePicker::make('opens_at')
                        ->label('Opens')
                        ->timezone('Asia/Colombo')
                        ->seconds(false)
                        ->requiredIf('status', 'scheduled'),
                    DateTimePicker::make('closes_at')
                        ->label('Closes')
                        ->timezone('Asia/Colombo')
                        ->seconds(false)
                        ->after('opens_at')
                        ->requiredIf('status', 'scheduled'),
                ]),
        ]);
    }
}
```

`app/Filament/Resources/Questions/Tables/QuestionsTable.php`

```php
<?php

namespace App\Filament\Resources\Questions\Tables;

use App\Enums\QuestionStatus;
use App\Models\Question;
use Filament\Actions\Action;
use Filament\Actions\EditAction;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;

class QuestionsTable
{
    public static function configure(Table $table): Table
    {
        return $table
            ->defaultSort('opens_at', 'desc')
            ->columns([
                TextColumn::make('body')->label('Question')->limit(60)->searchable(),
                TextColumn::make('status')
                    ->badge()
                    ->formatStateUsing(fn (QuestionStatus $state): string => ucfirst($state->value))
                    ->color(fn (QuestionStatus $state): string => match ($state) {
                        QuestionStatus::Draft => 'gray',
                        QuestionStatus::Scheduled => 'warning',
                        QuestionStatus::Live => 'success',
                        QuestionStatus::Closed => 'info',
                    }),
                TextColumn::make('opens_at')->label('Opens')->dateTime('d M Y, H:i')->timezone('Asia/Colombo')->sortable(),
                TextColumn::make('closes_at')->label('Closes')->dateTime('d M Y, H:i')->timezone('Asia/Colombo')->sortable(),
                TextColumn::make('answers_count')->label('Answers')->counts('answers'),
                TextColumn::make('correct_answers_count')->label('Correct')->counts('correctAnswers'),
            ])
            ->filters([
                SelectFilter::make('status')->options([
                    'draft' => 'Draft',
                    'scheduled' => 'Scheduled',
                    'live' => 'Live',
                    'closed' => 'Closed',
                ]),
            ])
            ->recordActions([
                EditAction::make(),
                Action::make('closeNow')
                    ->label('Close now')
                    ->color('danger')
                    ->requiresConfirmation()
                    ->visible(fn (Question $record): bool => $record->status === QuestionStatus::Live)
                    ->action(fn (Question $record) => $record->update([
                        'status' => QuestionStatus::Closed,
                        'closes_at' => now(),
                    ])),
            ]);
    }
}
```

`app/Policies/QuestionPolicy.php` stops anyone deleting a question that people have answered:

```php
<?php

namespace App\Policies;

use App\Models\Question;
use App\Models\User;

class QuestionPolicy
{
    public function viewAny(User $user): bool
    {
        return $user->role === 'admin';
    }

    public function view(User $user, Question $question): bool
    {
        return $user->role === 'admin';
    }

    public function create(User $user): bool
    {
        return $user->role === 'admin';
    }

    public function update(User $user, Question $question): bool
    {
        return $user->role === 'admin';
    }

    public function delete(User $user, Question $question): bool
    {
        return $user->role === 'admin' && ! $question->isLocked();
    }

    public function deleteAny(User $user): bool
    {
        return false;
    }
}
```

### 9.3 Other admin screens

| Screen | How | Needs |
| --- | --- | --- |
| Users | `php artisan make:filament-resource User` | Columns: name, email, role, answers count, points. Actions: Block / Unblock, Make admin |
| Results per question | `php artisan make:filament-relation-manager QuestionResource answers id`, then register it in `QuestionResource::getRelations()` | Read only: user name, chosen option, right or wrong, time |
| Dashboard | `php artisan make:filament-widget StatsOverview --stats-overview` | Total users, live questions, answers today, accuracy today |

Block action for the Users table:

```php
Action::make('toggleBlock')
    ->label(fn (User $record): string => $record->blocked_at ? 'Unblock' : 'Block')
    ->requiresConfirmation()
    ->hidden(fn (User $record): bool => $record->is(auth()->user())) // cannot lock yourself out
    ->action(function (User $record): void {
        $record->forceFill(['blocked_at' => $record->blocked_at ? null : now()])->save();
    }),
```

Set `role` with `forceFill()` in the same way, because it is deliberately not fillable.

**Done when:** you can create a question with 4 options, saving with none or two marked correct is stopped, and a normal user is refused at `/admin`.

---

## 10. Phase 4: scheduling and notifications

### 10.1 Firebase project

1. Create a project at `console.firebase.google.com`.
2. Add an Android app with your exact package name and download `google-services.json`. It goes in `android/app/`.
3. Go to Project settings, Service accounts, Generate new private key.
4. Save that file as `backend/storage/app/firebase-auth.json`. It is a secret: never commit it, and never put it in the Android app.

### 10.2 The command that runs every minute

`app/Console/Commands/TickQuestions.php`

```php
<?php

namespace App\Console\Commands;

use App\Enums\QuestionStatus;
use App\Jobs\NotifyQuestionLive;
use App\Models\Question;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class TickQuestions extends Command
{
    protected $signature = 'questions:tick';

    protected $description = 'Open questions that are due and close questions that have ended';

    public function handle(): int
    {
        // Close first. This also covers questions whose whole window
        // passed while the server was down: they close without a push.
        Question::query()
            ->whereIn('status', [QuestionStatus::Scheduled, QuestionStatus::Live])
            ->where('closes_at', '<=', now())
            ->update(['status' => QuestionStatus::Closed]);

        $due = Question::query()
            ->where('status', QuestionStatus::Scheduled)
            ->where('opens_at', '<=', now())
            ->pluck('id');

        foreach ($due as $id) {
            // The status change and the queued job are saved together
            // (the queue is in the same database), so neither can be lost.
            DB::transaction(function () use ($id) {
                // Rule 5: only one process can move it from scheduled to live
                $claimed = Question::query()
                    ->whereKey($id)
                    ->where('status', QuestionStatus::Scheduled)
                    ->update(['status' => QuestionStatus::Live]);

                if ($claimed === 1) {
                    NotifyQuestionLive::dispatch($id);
                }
            });
        }

        return self::SUCCESS;
    }
}
```

`routes/console.php`

```php
<?php

use Illuminate\Support\Facades\Schedule;

Schedule::command('questions:tick')->everyMinute()->withoutOverlapping(5);
Schedule::command('sanctum:prune-expired --hours=24')->daily();
```

### 10.3 The jobs

The first job splits all phones into groups of 500. The second sends one group, so a failure retries only that group.

`app/Jobs/NotifyQuestionLive.php`

```php
<?php

namespace App\Jobs;

use App\Models\Device;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Queue\Queueable;

class NotifyQuestionLive implements ShouldQueue
{
    use Queueable;

    public int $tries = 1;

    public function __construct(public int $questionId) {}

    public function handle(): void
    {
        Device::query()
            ->whereIn('user_id', fn ($query) => $query->select('id')->from('users')->whereNull('blocked_at'))
            ->select(['id', 'fcm_token'])
            ->chunkById(500, function ($devices) {
                SendQuestionPush::dispatch($this->questionId, $devices->pluck('fcm_token')->all());
            });
    }
}
```

`app/Jobs/SendQuestionPush.php`

```php
<?php

namespace App\Jobs;

use App\Models\Device;
use App\Models\Question;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Queue\Queueable;
use Kreait\Firebase\Contract\Messaging;
use Kreait\Firebase\Messaging\CloudMessage;
use Kreait\Firebase\Messaging\Notification;

class SendQuestionPush implements ShouldQueue
{
    use Queueable;

    public int $tries = 3;

    public array $backoff = [10, 60];

    /** @param list<string> $tokens */
    public function __construct(public int $questionId, public array $tokens) {}

    public function handle(Messaging $messaging): void
    {
        $question = Question::find($this->questionId);

        if (! $question || ! $question->isAccepting()) {
            return;
        }

        $secondsLeft = (int) now()->diffInSeconds($question->closes_at, true);

        $message = CloudMessage::new()
            ->withNotification(Notification::create('New question', 'A new question is open. Can you solve it?'))
            ->withData(['question_id' => (string) $question->id])
            ->withAndroidConfig([
                'priority' => 'high',
                // Do not deliver after the question has closed (FCM maximum is 28 days)
                'ttl' => min(max($secondsLeft, 60), 2419200).'s',
                'notification' => [
                    'channel_id' => 'questions',
                    // A retry replaces the old notification instead of adding a second one
                    'tag' => 'question-'.$question->id,
                ],
            ]);

        $report = $messaging->sendMulticast($message, $this->tokens);

        // Forget phones that uninstalled the app
        if ($report->unknownTokens() !== []) {
            Device::whereIn('fcm_token', $report->unknownTokens())->delete();
        }
    }
}
```

> Firebase is moving from registration tokens to Firebase Installation IDs. As of December 2026 its docs say both are supported, and this Laravel package sends to tokens, so this guide uses tokens. Check the FCM docs again before a major update.

### 10.4 Run it locally

Use three terminals:

```bash
php artisan serve
php artisan queue:work
php artisan schedule:work
```

**Done when:** a question scheduled 2 minutes ahead becomes "Live" by itself, and one job is processed in the queue terminal.

---

## 11. Phase 5: Android app

### 11.1 Create the project

In Android Studio: New Project, **Empty Activity** (the Compose one), your package name, minimum SDK 26. Save it in `brainbell/android`. Copy `google-services.json` into `android/app/`.

Keep the Android Gradle Plugin, Kotlin and `compileSdk` versions that Android Studio generates. If the build asks for a higher `compileSdk`, raise it; `targetSdk` stays at 36. For libraries below without a version here, use the latest stable one it suggests.

Root `build.gradle.kts`, inside `plugins { }`:

```kotlin
id("com.google.gms.google-services") version "4.6.0" apply false
```

`app/build.gradle.kts` (add these to what is already there):

```kotlin
plugins {
    // ...existing plugins
    id("org.jetbrains.kotlin.plugin.serialization") // same version as your Kotlin plugin
    id("com.google.gms.google-services")
}

android {
    defaultConfig {
        minSdk = 26
        targetSdk = 36
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    buildTypes {
        debug {
            // 10.0.2.2 is your computer, seen from the emulator
            buildConfigField("String", "API_URL", "\"http://10.0.2.2:8000/api/v1/\"")
        }
        release {
            isMinifyEnabled = true
            buildConfigField("String", "API_URL", "\"https://yourdomain.com/api/v1/\"")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:<latest>")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:<latest>")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:<latest>")
    implementation("androidx.navigation:navigation-compose:<latest>")

    implementation("com.squareup.retrofit2:retrofit:<latest>")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:<latest>")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:<latest>")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:<latest>")

    implementation("io.coil-kt.coil3:coil-compose:<latest>")
    implementation("io.coil-kt.coil3:coil-network-okhttp:<latest>")

    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")
}
```

### 11.2 Manifest

`app/src/main/AndroidManifest.xml`

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <application
        android:name=".QuizApp"
        android:allowBackup="false"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:theme="@style/Theme.BrainBell">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".push.PushService"
            android:exported="false">
            <intent-filter>
                <action android:name="com.google.firebase.MESSAGING_EVENT" />
            </intent-filter>
        </service>

        <meta-data
            android:name="com.google.firebase.messaging.default_notification_channel_id"
            android:value="questions" />
    </application>
</manifest>
```

`allowBackup="false"` keeps the login token out of cloud backups. Use the theme name that Android Studio generated.

Android blocks plain `http` by default. Allow it in debug builds only, with `app/src/debug/AndroidManifest.xml`:

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:usesCleartextTraffic="true" />
</manifest>
```

### 11.3 Data layer

`data/Models.kt`

```kotlin
package com.brainbell.quiz.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable data class Envelope<T>(val data: T)

@Serializable data class RegisterBody(
    val name: String,
    val email: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
)

@Serializable data class LoginBody(
    val email: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
)

@Serializable data class EmailBody(val email: String)
@Serializable data class NameBody(val name: String)
@Serializable data class PasswordBody(val password: String)
@Serializable data class TokenResponse(val token: String)
@Serializable data class DeviceBody(@SerialName("fcm_token") val fcmToken: String)
@Serializable data class LogoutBody(@SerialName("fcm_token") val fcmToken: String?)
@Serializable data class AnswerBody(@SerialName("option_id") val optionId: Long)

@Serializable data class Profile(
    val id: Long,
    val name: String,
    val email: String,
    val points: Int,
    val answered: Int,
    val correct: Int,
    val accuracy: Int,
)

@Serializable data class Option(val id: Long, val body: String)

@Serializable data class MyAnswer(
    @SerialName("option_id") val optionId: Long,
    @SerialName("is_correct") val isCorrect: Boolean,
    @SerialName("points_awarded") val pointsAwarded: Int,
)

@Serializable data class Question(
    val id: Long,
    val body: String,
    @SerialName("image_url") val imageUrl: String? = null,
    val category: String? = null,
    val difficulty: String,
    val points: Int,
    @SerialName("opens_at") val opensAt: String? = null,
    @SerialName("closes_at") val closesAt: String? = null,
    @SerialName("can_answer") val canAnswer: Boolean,
    val options: List<Option>,
    @SerialName("my_answer") val myAnswer: MyAnswer? = null,
    // Missing from the reply until the user has answered or the question has closed
    @SerialName("correct_option_id") val correctOptionId: Long? = null,
    val explanation: String? = null,
)
```

`data/Session.kt`

```kotlin
package com.brainbell.quiz.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the login token. The UI watches [token]: null means "show login". */
class Session(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val _token = MutableStateFlow(prefs.getString("token", null))
    val token: StateFlow<String?> = _token

    fun save(token: String) {
        prefs.edit { putString("token", token) }
        _token.value = token
    }

    fun clear() {
        prefs.edit { remove("token") }
        _token.value = null
    }
}
```

`data/Api.kt`

```kotlin
package com.brainbell.quiz.data

import com.brainbell.quiz.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface Api {
    @POST("auth/register") suspend fun register(@Body body: RegisterBody): TokenResponse
    @POST("auth/login") suspend fun login(@Body body: LoginBody): TokenResponse
    @POST("auth/forgot-password") suspend fun forgotPassword(@Body body: EmailBody): Response<Unit>
    @POST("auth/logout") suspend fun logout(@Body body: LogoutBody): Response<Unit>

    @GET("me") suspend fun me(): Envelope<Profile>
    @PATCH("me") suspend fun updateMe(@Body body: NameBody): Envelope<Profile>
    @HTTP(method = "DELETE", path = "me", hasBody = true)
    suspend fun deleteMe(@Body body: PasswordBody): Response<Unit>
    @PUT("devices") suspend fun saveDevice(@Body body: DeviceBody): Response<Unit>

    @GET("questions") suspend fun questions(@Query("page") page: Int): Envelope<List<Question>>
    @GET("questions/{id}") suspend fun question(@Path("id") id: Long): Envelope<Question>
    @POST("questions/{id}/answer")
    suspend fun answer(@Path("id") id: Long, @Body body: AnswerBody): Envelope<Question>
}

fun createApi(session: Session): Api {
    val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val sentToken = session.token.value
            val request = chain.request().newBuilder()
                .header("Accept", "application/json")
                .apply { sentToken?.let { header("Authorization", "Bearer $it") } }
                .build()
            val response = chain.proceed(request)
            // Token was removed on the server: log out here too
            if (response.code == 401 && sentToken != null && sentToken == session.token.value) {
                session.clear()
            }
            response
        }
        .build()

    val json = Json {
        ignoreUnknownKeys = true // the server can add fields without breaking old apps
        explicitNulls = false
    }

    return Retrofit.Builder()
        .baseUrl(BuildConfig.API_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(Api::class.java)
}
```

Calls that return `Response<Unit>` do not throw on 4xx or 5xx. Check `isSuccessful` on them, especially for account deletion.

`QuizApp.kt`

```kotlin
package com.brainbell.quiz

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Session
import com.brainbell.quiz.data.createApi
import com.brainbell.quiz.push.PushRegistrar

class QuizApp : Application() {
    lateinit var session: Session
        private set
    lateinit var api: Api
        private set
    lateinit var push: PushRegistrar
        private set

    override fun onCreate() {
        super.onCreate()
        session = Session(this)
        api = createApi(session)
        push = PushRegistrar(api, session)

        // Must match channel_id in the Laravel job
        val channel = NotificationChannel(
            "questions", "New questions", NotificationManager.IMPORTANCE_HIGH,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
```

### 11.4 Push notifications

`push/PushRegistrar.kt`

```kotlin
package com.brainbell.quiz.push

import android.util.Log
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.DeviceBody
import com.brainbell.quiz.data.Session
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class PushRegistrar(private val api: Api, private val session: Session) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Call after login and each time the app starts while logged in. */
    fun sync() {
        if (session.token.value == null) return
        scope.launch {
            try {
                api.saveDevice(DeviceBody(FirebaseMessaging.getInstance().token.await()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Push", "Could not save the push token, will retry next start", e)
            }
        }
    }

    /** Used at logout so this phone stops getting notifications. */
    suspend fun currentToken(): String? =
        try {
            FirebaseMessaging.getInstance().token.await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
}
```

`push/PushService.kt`

```kotlin
package com.brainbell.quiz.push

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.brainbell.quiz.MainActivity
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PushService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        (application as QuizApp).push.sync()
    }

    /** Runs only while the app is open. In the background, Android shows the notification itself. */
    override fun onMessageReceived(message: RemoteMessage) {
        val questionId = message.data["question_id"] ?: return

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(this, MainActivity::class.java)
            .putExtra("question_id", questionId)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(
            this, questionId.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(this, "questions")
            .setSmallIcon(R.drawable.ic_notification) // white icon on transparent background
            .setContentTitle(message.notification?.title ?: "New question")
            .setContentText(message.notification?.body)
            .setContentIntent(tap)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(this).notify("question-$questionId", 0, notification)
    }
}
```

Create `ic_notification` in Android Studio: right-click `res`, New, Image Asset, Notification Icons.

### 11.5 Activity and navigation

`MainActivity.kt`

```kotlin
package com.brainbell.quiz

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brainbell.quiz.ui.AppNavigation
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val openQuestionId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start, so rotating the phone does not reopen it
        if (savedInstanceState == null) readIntent(intent)

        setContent {
            MaterialTheme {
                val questionId by openQuestionId.collectAsStateWithLifecycle()
                AppNavigation(
                    app = application as QuizApp,
                    openQuestionId = questionId,
                    onQuestionOpened = { openQuestionId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readIntent(intent)
    }

    // Android puts the push "data" fields into the intent when the notification is tapped
    private fun readIntent(intent: Intent) {
        intent.getStringExtra("question_id")?.toLongOrNull()?.let { openQuestionId.value = it }
    }
}
```

`ui/AppNavigation.kt`

```kotlin
package com.brainbell.quiz.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.brainbell.quiz.QuizApp

@Composable
fun AppNavigation(app: QuizApp, openQuestionId: Long?, onQuestionOpened: () -> Unit) {
    val token by app.session.token.collectAsStateWithLifecycle()

    if (token == null) {
        AuthNavigation(app) // login, register, forgot password
        return
    }

    val nav = rememberNavController()

    LaunchedEffect(token) { app.push.sync() }

    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                app = app,
                onQuestion = { nav.navigate("question/$it") },
                onProfile = { nav.navigate("profile") },
            )
        }
        composable("profile") { ProfileScreen(app, onBack = { nav.popBackStack() }) }
        composable(
            "question/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            QuestionScreen(app, entry.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
        }
    }

    LaunchedEffect(openQuestionId) {
        if (openQuestionId != null) {
            nav.navigate("question/$openQuestionId") { launchSingleTop = true }
            onQuestionOpened()
        }
    }
}
```

In `MainActivity`, replace `MaterialTheme` with the theme Android Studio generated in `ui/theme`, so dark mode works.

If a logged-out user taps a notification, they see login first. The question opens straight after they log in.

### 11.6 Question screen (the main screen)

`ui/QuestionViewModel.kt`

```kotlin
package com.brainbell.quiz.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brainbell.quiz.data.AnswerBody
import com.brainbell.quiz.data.Api
import com.brainbell.quiz.data.Question
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class QuestionState(
    val loading: Boolean = true,
    val question: Question? = null,
    val selectedId: Long? = null,
    val sending: Boolean = false,
    val error: String? = null,
)

class QuestionViewModel(private val api: Api, private val id: Long) : ViewModel() {
    private val _state = MutableStateFlow(QuestionState())
    val state: StateFlow<QuestionState> = _state

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val question = api.question(id).data
                _state.update { it.copy(loading = false, question = question) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = messageFor(e)) }
            }
        }
    }

    fun select(optionId: Long) = _state.update { it.copy(selectedId = optionId) }

    fun submit() {
        val optionId = _state.value.selectedId ?: return
        if (_state.value.sending) return // ignore double taps

        viewModelScope.launch {
            _state.update { it.copy(sending = true, error = null) }
            try {
                val result = api.answer(id, AnswerBody(optionId)).data
                _state.update { it.copy(sending = false, question = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(sending = false, error = messageFor(e)) }
                // Already answered or closed: show the real state from the server
                if (e is HttpException && e.code() == 409) load()
            }
        }
    }

    private fun messageFor(e: Exception): String = when {
        e is HttpException && e.code() == 404 -> "This question is not available."
        e is HttpException -> "Something went wrong. Please try again."
        else -> "No connection. Check your internet and try again."
    }
}
```

`ui/QuestionScreen.kt`

```kotlin
package com.brainbell.quiz.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.brainbell.quiz.QuizApp
import com.brainbell.quiz.data.Question

private val Green = Color(0xFF2E7D32)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionScreen(app: QuizApp, id: Long, onBack: () -> Unit) {
    val vm = viewModel(key = "question-$id") { QuestionViewModel(app.api, id) }
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Question") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        val question = state.question
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                question != null -> QuestionContent(question, state, vm::select, vm::submit)
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(state.error.orEmpty())
                    Button(onClick = vm::load) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
private fun QuestionContent(
    question: Question,
    state: QuestionState,
    onSelect: (Long) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(question.body, style = MaterialTheme.typography.titleLarge)

        question.imageUrl?.let {
            AsyncImage(model = it, contentDescription = "Picture for this question", modifier = Modifier.fillMaxWidth())
        }

        question.options.forEach { option ->
            val isCorrect = option.id == question.correctOptionId
            val isMine = option.id == question.myAnswer?.optionId
            val isSelected = question.canAnswer && option.id == state.selectedId

            val color = when {
                isCorrect -> Green
                isMine -> MaterialTheme.colorScheme.error
                isSelected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            // Words as well as colour, for colour-blind users
            val label = when {
                isCorrect && isMine -> "Your answer, correct"
                isCorrect -> "Correct answer"
                isMine -> "Your answer"
                isSelected -> "Selected"
                else -> null
            }

            OutlinedCard(
                onClick = { onSelect(option.id) },
                enabled = question.canAnswer && !state.sending,
                border = BorderStroke(if (label != null) 2.dp else 1.dp, color),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(option.body, color = MaterialTheme.colorScheme.onSurface)
                    if (label != null) {
                        Text(label, color = color, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (question.canAnswer) {
            Button(
                onClick = onSubmit,
                enabled = state.selectedId != null && !state.sending,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.sending) "Checking..." else "Submit answer") }
        } else {
            val mine = question.myAnswer
            Text(
                when {
                    mine == null -> "This question has closed."
                    mine.isCorrect -> "Correct! +${mine.pointsAwarded} points"
                    else -> "Not quite. The correct answer is marked above."
                },
                style = MaterialTheme.typography.titleMedium,
            )
            question.explanation?.let { Text(it) }
        }

        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
```

### 11.7 Remaining screens

Build these with the same pattern: one view model with a state class, one screen.

| Screen | Shows | Actions |
| --- | --- | --- |
| Login | Email, password | Login, go to register, go to forgot password |
| Register | Name, email, password | Create account; show 422 errors under each field |
| Forgot password | Email | Send link; always show the same message |
| Home | Points, accuracy, "Open now" list, "Past questions" list | Tap a question, pull to refresh, load next page |
| Profile | Name, email, stats | Edit name, notification settings, log out, delete account |

Details that are easy to miss:

- **Notification permission:** Android 13 and newer needs a runtime request. On Home, first explain why ("Get told when a new question opens"), then request `POST_NOTIFICATIONS` with `rememberLauncherForActivityResult`. If refused, keep the app working and do not ask on every start.
- **Notification settings button:** open `Settings.ACTION_APP_NOTIFICATION_SETTINGS`. Android already has the on/off switch.
- **Log out:** call `api.logout(LogoutBody(push.currentToken()))`, then `session.clear()` even if the call fails.
- **Delete account:** ask for the password and confirm clearly. Clear the session only if the server says it succeeded.
- **Refresh Home when it returns to the screen**, so an answered question moves to "Past".
- **Show times locally:** `OffsetDateTime.parse(closesAt).atZoneSameInstant(ZoneId.systemDefault())`.
- **Device name:** send `Build.MODEL`.

**Done when:** on a real phone you can register, get a notification with the app closed, tap it, answer wrongly, and see the correct answer.

---

## 12. Phase 6: testing

### 12.1 Backend tests

These cover the rules in section 2. Create a separate `brainbell_test` MySQL database and set `DB_CONNECTION=mysql` and `DB_DATABASE=brainbell_test` in `phpunit.xml`. The tests erase whatever database they use.

`tests/Feature/QuestionRulesTest.php`

```php
<?php

namespace Tests\Feature;

use App\Jobs\NotifyQuestionLive;
use App\Models\Question;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Queue;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class QuestionRulesTest extends TestCase
{
    use RefreshDatabase;

    private function question(array $attributes = []): Question
    {
        $question = Question::create($attributes + [
            'body' => '2 + 2 = ?',
            'explanation' => 'Two and two make four.',
            'points' => 10,
            'status' => 'live',
            'opens_at' => now()->subMinute(),
            'closes_at' => now()->addHour(),
        ]);
        $question->options()->createMany([
            ['body' => '3', 'is_correct' => false, 'sort' => 1],
            ['body' => '4', 'is_correct' => true, 'sort' => 2],
        ]);

        return $question;
    }

    public function test_correct_answer_is_hidden_until_the_user_answers(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();

        $this->getJson("/api/v1/questions/{$question->id}")
            ->assertOk()
            ->assertJsonMissingPath('data.correct_option_id')
            ->assertJsonMissingPath('data.explanation')
            ->assertJsonMissingPath('data.options.0.is_correct');
    }

    public function test_wrong_answer_returns_the_correct_one_and_no_points(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        [$wrong, $right] = $question->options()->get()->all();

        $this->postJson("/api/v1/questions/{$question->id}/answer", ['option_id' => $wrong->id])
            ->assertOk()
            ->assertJsonPath('data.my_answer.is_correct', false)
            ->assertJsonPath('data.my_answer.points_awarded', 0)
            ->assertJsonPath('data.correct_option_id', $right->id);
    }

    public function test_second_attempt_is_refused(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        [$wrong, $right] = $question->options()->get()->all();
        $url = "/api/v1/questions/{$question->id}/answer";

        $this->postJson($url, ['option_id' => $wrong->id])->assertOk();
        $this->postJson($url, ['option_id' => $right->id])->assertStatus(409);
        $this->assertDatabaseCount('answers', 1);
    }

    public function test_late_answer_is_refused_even_before_the_scheduler_runs(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question(['closes_at' => now()->subSecond()]);

        $this->postJson("/api/v1/questions/{$question->id}/answer", [
            'option_id' => $question->options()->first()->id,
        ])->assertStatus(409);
    }

    public function test_scheduled_question_is_not_visible(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question(['status' => 'scheduled', 'opens_at' => now()->addHour()]);

        $this->getJson("/api/v1/questions/{$question->id}")->assertNotFound();
        $this->getJson('/api/v1/questions')->assertOk()->assertJsonCount(0, 'data');
    }

    public function test_option_from_another_question_is_rejected(): void
    {
        Sanctum::actingAs(User::factory()->create());
        $question = $this->question();
        $other = $this->question();

        $this->postJson("/api/v1/questions/{$question->id}/answer", [
            'option_id' => $other->options()->first()->id,
        ])->assertStatus(422);
    }

    public function test_question_opens_once_and_notifies_once(): void
    {
        Queue::fake();
        $question = $this->question(['status' => 'scheduled']);

        $this->artisan('questions:tick')->assertSuccessful();
        $this->artisan('questions:tick')->assertSuccessful();

        $this->assertSame('live', $question->fresh()->status->value);
        Queue::assertPushed(NotifyQuestionLive::class, 1);
    }

    public function test_registering_cannot_create_an_admin(): void
    {
        $this->postJson('/api/v1/auth/register', [
            'name' => 'Sneaky',
            'email' => 'sneaky@example.com',
            'password' => 'password123',
            'device_name' => 'test',
            'role' => 'admin',
        ])->assertCreated();

        $this->assertDatabaseHas('users', ['email' => 'sneaky@example.com', 'role' => 'user']);
    }
}
```

```bash
php artisan test
```

### 12.2 Test by hand on real phones

- [ ] Notification arrives with the app open, in the background, and swiped away
- [ ] Tapping it opens the right question in all three cases
- [ ] Notifications refused: the app still works
- [ ] Airplane mode: clear message, no crash, retry works
- [ ] Phone clock set wrong: a closed question still cannot be answered
- [ ] Fast double tap on Submit: one answer saved
- [ ] Log out: no more notifications on that phone
- [ ] Largest font size and dark mode: everything readable
- [ ] One Xiaomi, Oppo or Vivo phone, because their battery savers can delay notifications

---

## 13. Phase 7: deploy the server

Example for Ubuntu 24.04 on a VPS with 2 GB memory. Point your domain at the server first.

Avoid cheap shared hosting: it often cannot keep a queue worker running, and then notifications do not go out.

### 13.1 Install

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y nginx mysql-server supervisor git unzip composer \
  php8.3-fpm php8.3-cli php8.3-mysql php8.3-mbstring php8.3-xml php8.3-curl php8.3-zip php8.3-gd php8.3-intl php8.3-bcmath
sudo mysql_secure_installation
```

Create the production database and user as in 7.1. Then:

```bash
sudo mkdir -p /var/www/brainbell && sudo chown $USER:www-data /var/www/brainbell
git clone YOUR_REPO_URL /var/www/brainbell
cd /var/www/brainbell/backend
composer install --no-dev --optimize-autoloader
cp .env.example .env && php artisan key:generate
sudo chown -R $USER:www-data storage bootstrap/cache
sudo chmod -R ug+rwX storage bootstrap/cache
```

In the production `.env`, set the database values from 7.1 and these:

```ini
APP_ENV=production
APP_DEBUG=false
APP_URL=https://yourdomain.com
QUEUE_CONNECTION=database
MAIL_MAILER=smtp
```

Add your mail provider's SMTP details. Upload `firebase-auth.json` with `scp`, not Git, and make it readable by the `www-data` group. Then:

```bash
php artisan migrate --force
php artisan storage:link
php artisan optimize
php artisan filament:optimize
```

Create the first admin as in 9.1.

### 13.2 Nginx and HTTPS

`/etc/nginx/sites-available/brainbell`

```nginx
server {
    listen 80;
    server_name yourdomain.com;
    root /var/www/brainbell/backend/public;
    index index.php;
    client_max_body_size 5M;

    location / {
        try_files $uri $uri/ /index.php?$query_string;
    }

    location ~ \.php$ {
        include fastcgi_params;
        fastcgi_param SCRIPT_FILENAME $realpath_root$fastcgi_script_name;
        fastcgi_pass unix:/run/php/php8.3-fpm.sock;
    }

    location ~ /\.(?!well-known) {
        deny all;
    }
}
```

```bash
sudo ln -s /etc/nginx/sites-available/brainbell /etc/nginx/sites-enabled/
sudo nginx -t && sudo systemctl reload nginx
sudo apt install -y certbot python3-certbot-nginx
sudo certbot --nginx -d yourdomain.com
```

### 13.3 Scheduler and queue (both are required)

`/etc/cron.d/brainbell`

```cron
* * * * * www-data cd /var/www/brainbell/backend && php artisan schedule:run >> /dev/null 2>&1
```

`/etc/supervisor/conf.d/brainbell.conf`

```ini
[program:brainbell-worker]
command=php /var/www/brainbell/backend/artisan queue:work --sleep=1 --tries=3 --max-time=3600
user=www-data
autostart=true
autorestart=true
stopwaitsecs=90
redirect_stderr=true
stdout_logfile=/var/www/brainbell/backend/storage/logs/worker.log
```

```bash
sudo supervisorctl reread && sudo supervisorctl update
```

### 13.4 Backups and updates

- Run `mysqldump` every night and copy the file **off the server**. Restore one backup before launch to prove it works.
- Allow only SSH, HTTP and HTTPS: `sudo ufw allow OpenSSH && sudo ufw allow 'Nginx Full' && sudo ufw enable`.
- To update: `git pull`, `composer install --no-dev --optimize-autoloader`, `php artisan migrate --force`, `php artisan optimize`, `php artisan queue:restart`.

**Done when:** a question scheduled on the live site reaches your phone on time with your computer turned off.

---

## 14. Phase 8: release on Google Play

1. **Create the Play Console account early.** It costs USD 25 once and needs identity checks. Ideally the client owns it.
2. **Plan for the testing rule.** A personal account created after 13 November 2023 needs a closed test with at least 12 testers, opted in for 14 days in a row, before it can apply for public release. Google usually reviews that application within 7 days.
3. **Create the upload key.** In Android Studio: Build, Generate Signed App Bundle. Back up the key and passwords in two places.
4. **Test the release build.** Code shrinking can break things that work in debug. Install the release build and repeat the main flow.
5. **Prepare two web pages** on your domain:
   - Privacy policy: what you store (name, email, answers, notification token), why, and how to delete it.
   - Account deletion: how to ask for deletion without the app. Google requires this **as well as** the delete option inside the app.
6. **Fill in the store listing:** icon (512 x 512), feature graphic (1024 x 500), phone screenshots, descriptions, content rating, target age and the Data safety form.
7. **Word it carefully.** Say "IQ-style puzzles" or "brain training quiz". Do not claim that it measures IQ.
8. **Give the reviewer a test login** under App access, and keep one question live during review.
9. Upload the bundle to closed testing, collect feedback, apply for production, then release to 20% of users first.

For every update, raise `versionCode` by 1.

---

## 15. Prompts for an AI coding tool

Save this file as `README.md` in the repo root. Run one prompt at a time, test the result, and commit before the next one.

**Backend**

> Read README.md. Do only sections 7 and 8. Create the Laravel project in `backend/` using the code in the guide. Add the tests from section 12.1 that apply so far. Run them and fix any failures. Do not weaken a test to make it pass.

**Admin panel**

> Read README.md section 9. Build the Question, User and dashboard screens in Filament 5. A question must have exactly one correct option, and must be locked once it is live or closed. Check Filament 5's own docs before using any method that is not in the guide.

**Scheduling**

> Read README.md section 10. Add the tick command, both jobs and the schedule. Make sure a question opens once even if the command runs twice at the same moment. Run all tests.

**Android foundation**

> Read README.md sections 6 and 11.1 to 11.5. Set up the Android project in `android/` with the data layer, push and navigation. Replace every `<latest>` with the current stable version. Build the debug app and fix all errors.

**Android screens**

> Read README.md sections 11.6 and 11.7. Build the question screen from the guide, then the remaining screens in the same pattern. Handle loading, empty, error and offline states on each one.

**Final review**

> Check the whole project against the 8 rules in README.md section 2. For each rule, show the code that enforces it and the test that proves it. List anything missing.

---

## 16. Common problems

| Problem | Likely cause |
| --- | --- |
| Question stays "Scheduled" | Scheduler is not running: use `schedule:work` locally, cron on the server |
| Question goes live but no notification | Queue worker is not running, or look in `php artisan queue:failed` |
| Notification only shows while the app is open | Permission refused, or the channel ID differs from `questions` |
| Notification arrives late | Phone battery saver; allow background activity for the app |
| Question opens 5.5 hours early or late | A time field is missing `->timezone('Asia/Colombo')`, or `APP_TIMEZONE` is not UTC |
| Emulator cannot reach the API | Use `10.0.2.2`, not `localhost` |
| Real phone cannot reach the API | Run `php artisan serve --host=0.0.0.0` and use your computer's Wi-Fi IP in the debug `API_URL` |
| `Route [login] not defined` | The request is missing `Accept: application/json` |
| Images do not load | `php artisan storage:link` was not run, or `APP_URL` is wrong |
| 403 at `/admin` | The user's `role` is not `admin` |
| Works in debug, crashes in release | Code shrinking: read the crash, then add the keep rule the library documents |

## References

- Laravel 13: https://laravel.com/docs/13.x
- Filament 5: https://filamentphp.com/docs/5.x
- Laravel Firebase: https://github.com/kreait/laravel-firebase
- FCM on Android: https://firebase.google.com/docs/cloud-messaging/android/client
- Jetpack Compose: https://developer.android.com/develop/ui/compose
- Play target API rule: https://support.google.com/googleplay/android-developer/answer/11926878
- Play testing rule: https://support.google.com/googleplay/android-developer/answer/14151465
- Play account deletion rule: https://support.google.com/googleplay/android-developer/answer/13327111
