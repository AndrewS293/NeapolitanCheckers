package com.checkers.logic;

import com.checkers.variants.GameFactory;
import com.checkers.variants.VariantRegistry;
import com.checkers.variants.international.InternationalRules;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class InternationalRulesTest {
    private final GameLogic game = new GameFactory(VariantRegistry.defaults())
            .createGame(InternationalRules.ID);
    private final Board board = game.getBoard();

    @Test
    void setsUpFiftyPlayableSquaresAndWhiteMovesFirst() {
        assertEquals(10, board.getBoardSize());
        int playable = 0;
        for (int index = 0; index < board.getCellCount(); index++) {
            if (board.isPlayableIndex(index)) playable++;
            int row = board.rowOf(index);
            boolean occupied = board.isPlayableIndex(index) && (row < 4 || row > 5);
            assertEquals(occupied, !board.isEmpty(index));
            assertFalse(board.getPiece(index).isKing());
        }
        assertEquals(50, playable);
        assertEquals(20, game.countPieces(Piece.red));
        assertEquals(20, game.countPieces(Piece.black));
        assertEquals(Piece.red, game.getCurrentPlayer()); // Stored ID of the white side.
        assertTrue(game.move(61, 50));
        assertEquals(Piece.black, game.getCurrentPlayer());
    }

    @Test
    void menMoveForwardAndCaptureInBothDirections() {
        board.clear();
        put(Piece.red, 54);
        put(Piece.black, 10);
        assertEquals(List.of(43, 45), game.getLegalDestinations(54));
        assertFalse(game.move(54, 63));
        put(Piece.black, 43, 65);
        assertEquals(List.of(32, 76), game.getLegalDestinations(54));
        assertFalse(game.move(54, 45));
        assertEquals(65, game.applyMoveStep(54, 76).capturedIndex());
        assertTrue(board.isEmpty(65));
    }

    @Test
    void maximumCaptureFiltersAcrossPiecesAndAcrossPaths() {
        board.clear();
        put(Piece.red, 54, 90, 96);
        put(Piece.black, 43, 45, 25, 81);
        assertEquals(List.of(36), game.getLegalDestinations(54));
        assertTrue(game.getLegalDestinations(90).isEmpty());
        assertTrue(game.getLegalDestinations(96).isEmpty());
        assertFalse(game.move(54, 32));
        assertTrue(game.move(54, 36));
        assertEquals(Piece.red, game.getCurrentPlayer());
        assertEquals(36, game.getForcedJumpIndex());
        assertFalse(game.move(90, 72));
        assertFalse(board.isEmpty(45));
        assertTrue(game.move(36, 14));
        assertTrue(board.isEmpty(45));
        assertTrue(board.isEmpty(25));
        assertEquals(Piece.black, game.getCurrentPlayer());
    }

    @Test
    void kingAndManCanChooseTiedCapturesOfKingOrMan() {
        board.clear();
        put(Piece.red, 90);
        put(Piece.red_king, 54);
        put(Piece.black_king, 81);
        put(Piece.black, 45);
        assertEquals(List.of(72), game.getLegalDestinations(90));
        assertEquals(List.of(36, 27, 18, 9), game.getLegalDestinations(54));
    }

    @Test
    void kingSlidesUntilBlockedAndCanLandBeyondDistantOpponent() {
        board.clear();
        put(Piece.red_king, 90);
        put(Piece.red, 45);
        put(Piece.black, 10);
        assertTrue(game.isValidMove(90, 54));
        assertFalse(game.isValidMove(90, 45));
        assertFalse(game.isValidMove(90, 36));
        board.removePiece(45);
        put(Piece.black, 63);
        assertEquals(List.of(54, 45, 36, 27, 18, 9), game.getLegalDestinations(90));
    }

    @Test
    void capturedPiecesBlockReverseFlightAndCannotBeCapturedTwice() {
        board.clear();
        put(Piece.red_king, 54);
        put(Piece.black, 32, 65);
        var turns = game.getRules().getLegalTurns(board, Piece.red);
        assertFalse(turns.isEmpty());
        assertTrue(turns.stream().allMatch(turn -> turn.getCapturedCount() == 1));
        assertTrue(game.move(54, 21));
        assertTrue(board.isEmpty(32));
        assertFalse(board.isEmpty(65));
        assertEquals(Piece.black, game.getCurrentPlayer());
    }

    @Test
    void manCanRevisitItsStartThroughFourDifferentCaptures() {
        board.clear();
        put(Piece.red, 54);
        put(Piece.black, 45, 47, 67, 65);
        var turns = game.getRules().getLegalTurns(board, Piece.red);
        assertEquals(2, turns.size());
        for (var turn : turns) {
            assertEquals(54, turn.getEndIndex());
            assertEquals(4, new HashSet<>(turn.steps().stream()
                    .map(Move.MoveStep::capturedIndex).toList()).size());
        }
    }

    @Test
    void promotionIsDeferredAndRequiresFinishingOnLastRow() {
        board.clear();
        put(Piece.red, 21);
        put(Piece.black, 12, 14);
        assertTrue(game.move(21, 3));
        assertFalse(board.getPiece(3).isKing());
        assertEquals(List.of(25), game.getLegalDestinations(3));
        assertTrue(game.move(3, 25));
        assertFalse(board.getPiece(25).isKing());
        assertEquals(GameLogic.GameState.RED_WON, game.getGameState());

        GameLogic promotion = new GameLogic(new InternationalRules());
        promotion.getBoard().clear();
        promotion.getBoard().setPiece(21, new Piece(Piece.red));
        promotion.getBoard().setPiece(12, new Piece(Piece.black));
        assertTrue(promotion.move(21, 3));
        assertTrue(promotion.getBoard().getPiece(3).isKing());
    }

    @Test
    void winsWhenOpponentIsBlockedOrResigns() {
        board.clear();
        put(Piece.red, 54);
        put(Piece.black, 90);
        assertTrue(game.move(54, 43));
        assertEquals(GameLogic.GameState.RED_WON, game.getGameState());

        var resignation = new GameLogic(new InternationalRules());
        resignation.resign(Piece.red);
        assertEquals(GameLogic.GameState.BLACK_WON, resignation.getGameState());
    }

    @Test
    void positionRepeatsWithSameSideToMove() {
        board.clear();
        put(Piece.red_king, 90);
        put(Piece.black_king, 5);
        put(Piece.red, 76, 98);
        put(Piece.black, 1, 23);
        for (int cycle = 0; cycle < 3; cycle++) {
            assertTrue(game.move(90, 81));
            if (cycle == 2) break;
            assertTrue(game.move(5, 14));
            assertTrue(game.move(81, 90));
            assertTrue(game.move(14, 5));
        }
        assertEquals(GameLogic.GameState.DRAW, game.getGameState());
    }

    @Test
    void quietManMoveResetsKingOnlyCounter() {
        board.clear();
        put(Piece.red_king, 90);
        put(Piece.black_king, 5);
        put(Piece.red, 76, 98);
        put(Piece.black, 1, 23);
        assertTrue(game.move(90, 81));
        assertTrue(game.move(5, 14));
        assertEquals(2, game.getTurnsWithoutProgress());
        assertTrue(game.move(76, 65));
        assertEquals(0, game.getTurnsWithoutProgress());
    }

    @Test
    void fiveMoveEndgameLimitCountsFiveTurnsPerSide() {
        board.clear();
        put(Piece.red_king, 90);
        put(Piece.black_king, 5);
        playQuietKingsUntilDraw(10);
    }

    @Test
    void sixteenMoveEndgameLimitCountsSixteenTurnsPerSide() {
        board.clear();
        put(Piece.red_king, 90);
        put(Piece.red, 94, 98);
        put(Piece.black_king, 5);
        playQuietKingsUntilDraw(32);
    }

    @Test
    void kingOnlyDrawCountsTwentyFiveTurnsPerSide() {
        board.clear();
        put(Piece.red_king, 90, 92);
        put(Piece.black_king, 5, 9);
        playQuietKingsUntilDraw(50);
    }

    @Test
    void savedCaptureStepsReplayDeferredRemovalAndPromotion() {
        board.clear();
        put(Piece.red, 45);
        put(Piece.black, 34, 12);
        var saved = new ObjectMapper().createArrayNode();
        saved.addObject().put("move_number", 1).putObject("move_data")
                .put("fromRow", 4).put("fromCol", 5).put("toRow", 2).put("toCol", 3);
        saved.addObject().put("move_number", 2).putObject("move_data")
                .put("start", 23).put("end", 1);
        var replay = new GameReplay(saved, game);
        var afterFirstJump = replay.next();
        assertEquals(23, afterFirstJump.getForcedJumpIndex());
        assertFalse(afterFirstJump.getBoard().isEmpty(34));
        var afterSecondJump = replay.next();
        assertTrue(afterSecondJump.getBoard().isEmpty(34));
        assertTrue(afterSecondJump.getBoard().isEmpty(12));
        assertTrue(afterSecondJump.getBoard().getPiece(1).isKing());
        assertFalse(replay.previous().getBoard().isEmpty(34));
    }

    private void playQuietKingsUntilDraw(int expectedTurns) {
        GameLogic position = game;
        Random random = new Random(17);
        for (int turn = 1; turn <= expectedTurns; turn++) {
            var nextPositions = new java.util.ArrayList<GameLogic>();
            for (var move : position.getRules().getLegalTurns(
                    position.getBoard(), position.getCurrentPlayer())) {
                if (move.getCapturedCount() != 0
                        || !position.getBoard().getPiece(move.getStartIndex()).isKing()) continue;
                GameLogic next = position.copy();
                assertTrue(next.move(move.getStartIndex(), move.getEndIndex()));
                if ((!next.isGameOver() || turn == expectedTurns)
                        && !next.hasAnyJump(next.getCurrentPlayer())) {
                    nextPositions.add(next);
                }
            }
            assertFalse(nextPositions.isEmpty(), "No quiet continuation at turn " + turn);
            position = nextPositions.get(random.nextInt(nextPositions.size()));
            assertEquals(turn == expectedTurns, position.isGameOver(), "Turn " + turn);
        }
        assertEquals(GameLogic.GameState.DRAW, position.getGameState());
    }

    private void put(int type, int... indices) {
        for (int index : indices) {
            assertTrue(board.isPlayableIndex(index), "Invalid fixture square " + index);
            board.setPiece(index, new Piece(type));
        }
    }
}
