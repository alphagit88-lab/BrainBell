<?php

namespace Tests\Feature;

use App\Models\Event;
use App\Models\Puzzle;
use App\Models\Question;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Kreait\Firebase\Contract\Messaging;
use RuntimeException;
use Tests\TestCase;

class SendAlertsTest extends TestCase
{
    use RefreshDatabase;

    /** @var list<array> */
    private array $sent = [];

    private bool $broken = false;

    protected function setUp(): void
    {
        parent::setUp();
        $this->mock(Messaging::class)->shouldReceive('send')->andReturnUsing(function ($message) {
            throw_if($this->broken, new RuntimeException('Firebase is down'));
            $this->sent[] = json_decode(json_encode($message), true);

            return [];
        });
        $this->travelTo('2027-03-10 12:00:00'); // 17:30 in Colombo
    }

    private function titles(): array
    {
        $this->sent = [];
        $this->artisan('alerts:send')->assertSuccessful();

        return array_column(array_column($this->sent, 'notification'), 'title');
    }

    public function test_only_open_things_are_announced_and_only_once(): void
    {
        $question = fn (string $status, $opens, $closes) => Question::create(['body' => 'Q', 'status' => $status, 'opens_at' => $opens, 'closes_at' => $closes]);
        $question('draft', now()->subHour(), now()->addHour());
        $question('closed', now()->subHour(), now()->addHour());
        $question('scheduled', now()->subHours(2), now()->subHour()); // missed while the server was off
        $question('scheduled', now()->addMinutes(5), now()->addHour());
        Event::create(['title' => 'Draft', 'kind' => 'trip', 'place' => 'Kandy', 'starts_at' => now()->addDay()]);
        Event::create(['title' => 'Kandy trip', 'kind' => 'trip', 'place' => 'Kandy', 'starts_at' => now()->addDay(), 'publish_at' => now()]);

        $this->assertSame(['New event'], $this->titles());
        $this->assertSame('members-test', $this->sent[0]['topic']);
        $this->assertSame('Kandy trip', $this->sent[0]['notification']['body']);

        $this->travel(5)->minutes();
        $this->assertSame(['New question'], $this->titles());
        $this->assertSame('3300s', $this->sent[0]['android']['ttl']);
        $this->assertSame([], $this->titles());
    }

    public function test_a_failed_alert_is_tried_again(): void
    {
        Event::create(['title' => 'Trip', 'kind' => 'trip', 'place' => 'Kandy', 'starts_at' => now()->addDay(), 'publish_at' => now()]);

        $this->broken = true;
        $this->assertSame([], $this->titles());
        $this->broken = false;
        $this->assertSame(['New event'], $this->titles());
    }

    public function test_puzzles_get_one_alert_a_day_and_never_at_night(): void
    {
        $puzzle = fn () => Puzzle::create(['kind' => 'word', 'body' => 'P', 'answer' => 'A', 'show_on' => '2027-03-11']);
        $puzzle();

        $this->assertSame([], $this->titles()); // still the day before
        $this->travelTo('2027-03-11 02:00:00'); // 07:30
        $this->assertSame([], $this->titles());
        $this->travelTo('2027-03-11 02:30:00'); // 08:00
        $this->assertSame(['Daily Brain Spark'], $this->titles());
        $puzzle();
        $this->assertSame([], $this->titles());
    }
}
