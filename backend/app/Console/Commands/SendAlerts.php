<?php

namespace App\Console\Commands;

use App\Models\Event;
use App\Models\Puzzle;
use App\Models\Question;
use Carbon\CarbonInterface;
use Illuminate\Console\Command;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Support\Str;
use Kreait\Firebase\Contract\Messaging;
use Kreait\Firebase\Messaging\CloudMessage;
use Throwable;

/**
 * Tells every phone about new content. Phones join the topic when someone logs in.
 * `notified_at` is saved only after Firebase accepts the message, so a failed one is tried again a minute later.
 */
class SendAlerts extends Command
{
    protected $signature = 'alerts:send';

    protected $description = 'Send phone notifications for new questions, events and puzzles';

    public function handle(): int
    {
        Question::visible()->where('closes_at', '>', now())->whereNull('notified_at')->get()
            ->filter->isAccepting()
            ->each(fn (Question $question) => $this->send(
                $question->newQuery()->whereKey($question->id),
                "question-{$question->id}", 'New question', 'A new question is open. Can you solve it?', $question->closes_at,
            ));

        Event::upcoming()->whereNull('notified_at')->get()
            ->each(fn (Event $event) => $this->send(
                $event->newQuery()->whereKey($event->id),
                "event-{$event->id}", 'New event', Str::limit($event->title, 100), $event->starts_at,
            ));

        // One alert a day for the puzzles, in the daytime
        $local = now(config('services.push.timezone'));
        $puzzles = Puzzle::whereDate('show_on', $local->toDateString());
        if ($local->hour >= 8 && $local->hour < 20 && $puzzles->clone()->exists() && $puzzles->clone()->whereNotNull('notified_at')->doesntExist()) {
            $this->send($puzzles, 'puzzles', 'Daily Brain Spark', "Today's fun puzzle is ready.", $local->copy()->endOfDay());
        }

        return self::SUCCESS;
    }

    private function send(Builder $rows, string $tag, string $title, string $body, CarbonInterface $until): void
    {
        $seconds = (int) now()->diffInSeconds($until, true);
        $message = CloudMessage::new()
            ->toTopic(config('services.push.topic'))
            ->withNotification(['title' => $title, 'body' => $body])
            ->withAndroidConfig([
                'priority' => 'high',
                'ttl' => min(max($seconds, 60), 2419200).'s', // nothing old arrives late; Firebase allows 28 days at most
                'notification' => ['channel_id' => 'news', 'tag' => $tag], // the same tag replaces an alert sent twice
            ]);

        try {
            app(Messaging::class)->send($message);
            $rows->update(['notified_at' => now()]);
            $this->info("Sent: $title");
        } catch (Throwable $e) { // one failed alert must not stop the others
            report($e);
            $this->error("Not sent: $title. {$e->getMessage()}");
        }
    }
}
