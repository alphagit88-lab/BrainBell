<?php

namespace App\Http\Controllers\Api\Admin;

use App\Http\Controllers\Controller;
use App\Models\Puzzle;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Validation\Rule;
use Illuminate\Validation\ValidationException;

class PuzzleController extends Controller
{
    public function index(): JsonResponse
    {
        $page = Puzzle::orderByDesc('show_on')->orderByDesc('id')->paginate(20);

        return response()->json(['data' => ['total' => $page->total(), 'pages' => $page->lastPage(), 'items' => $page->items()]]);
    }

    public function store(Request $request): JsonResponse
    {
        return response()->json(['data' => Puzzle::create($this->validated($request))], 201);
    }

    public function update(Request $request, Puzzle $puzzle): Response
    {
        $puzzle->update($this->validated($request, $puzzle));

        return response()->noContent();
    }

    public function destroy(Puzzle $puzzle): Response
    {
        $puzzle->delete();

        return response()->noContent();
    }

    private function validated(Request $request, ?Puzzle $puzzle = null): array
    {
        $data = $request->validate([
            'kind' => ['required', Rule::in(Puzzle::KINDS)],
            'body' => ['required', 'string', 'max:1000'],
            'answer' => ['required', 'string', 'max:255'],
            'show_on' => ['required', 'date_format:Y-m-d'],
        ]);

        if (Puzzle::whereDate('show_on', $data['show_on'])->whereKeyNot($puzzle?->id)->count() >= 2) {
            throw ValidationException::withMessages(['show_on' => 'This day already has 2 puzzles. Choose another day.']);
        }

        return $data;
    }
}
