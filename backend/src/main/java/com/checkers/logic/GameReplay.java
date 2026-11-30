package com.checkers.logic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.util.ArrayList;
import java.util.List;

public class GameReplay {

    private final List<GameLogic> frames = new ArrayList<>();

    private int position = 0;
    private boolean playing = false;

    public GameReplay(ArrayNode savedMoves) {
        this(savedMoves, new GameLogic());
    }

    public GameReplay(ArrayNode savedMoves, GameLogic initialGame) {
        if (savedMoves == null) {
            throw new IllegalArgumentException("Saved moves are required.");
        }
        if (initialGame == null) {
            throw new IllegalArgumentException("Initial game state is required.");
        }

        GameLogic game = initialGame.copy();
        frames.add(game.copy());
        int expected = 1;

        for (JsonNode saved : savedMoves) {
            JsonNode moveNumber = saved.path("move_number");
            JsonNode moveData = saved.path("move_data");

            if (!moveNumber.isIntegralNumber()
                    || !moveNumber.canConvertToInt()
                    || moveNumber.asInt() != expected) {
                throw new IllegalArgumentException(
                        "Saved moves must be numbered consecutively.");
            }

            JsonNode start = moveData.path("start");
            JsonNode end = moveData.path("end");
            JsonNode fromRow = moveData.path("fromRow");
            JsonNode fromCol = moveData.path("fromCol");
            JsonNode toRow = moveData.path("toRow");
            JsonNode toCol = moveData.path("toCol");

            boolean coords = fromRow.isIntegralNumber()
                    && fromCol.isIntegralNumber()
                    && toRow.isIntegralNumber()
                    && toCol.isIntegralNumber();

            if (!coords
                    && (!start.isIntegralNumber()
                    || !start.canConvertToInt()
                    || !end.isIntegralNumber()
                    || !end.canConvertToInt())) {
                throw new IllegalArgumentException(
                        "Saved move " + expected + " has no valid coordinates.");
            }

            int startIndex = coords
                    ? game.getBoard().indexAt(fromRow.asInt(), fromCol.asInt())
                    : start.asInt();
            int endIndex = coords
                    ? game.getBoard().indexAt(toRow.asInt(), toCol.asInt())
                    : end.asInt();

            if (startIndex < 0
                    || endIndex < 0
                    || !game.move(startIndex, endIndex)) {
                throw new IllegalArgumentException(
                        "Saved move " + expected + " cannot be replayed.");
            }

            frames.add(game.copy());
            expected++;
        }
    }

    public synchronized GameLogic getCurrentGame() {
        return frames.get(position).copy();
    }

    public synchronized int getPosition() {
        return position;
    }

    public int getMoveCount() {
        return frames.size() - 1;
    }

    public synchronized boolean hasNext() {
        return position < getMoveCount();
    }

    public synchronized boolean hasPrevious() {
        return position > 0;
    }

    public synchronized GameLogic next() {
        if (hasNext()) {
            position++;
        }
        if (!hasNext()) {
            playing = false;
        }
        return getCurrentGame();
    }

    public synchronized GameLogic previous() {
        playing = false;
        if (hasPrevious()) {
            position--;
        }
        return getCurrentGame();
    }

    public synchronized GameLogic restart() {
        playing = false;
        position = 0;
        return getCurrentGame();
    }

    public synchronized GameLogic seek(int move) {
        if (move < 0 || move > getMoveCount()) {
            throw new IllegalArgumentException(
                    "Replay position is outside the saved game.");
        }

        playing = false;
        position = move;
        return getCurrentGame();
    }

    public synchronized void play() {
        playing = hasNext();
    }

    public synchronized void pause() {
        playing = false;
    }

    public synchronized boolean isPlaying() {
        return playing;
    }

    public synchronized GameLogic tick() {
        return playing ? next() : getCurrentGame();
    }
}
