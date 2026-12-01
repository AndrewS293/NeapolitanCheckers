package com.checkers.variants.international;

import com.checkers.config.GameConfig;
import com.checkers.logic.Board;
import com.checkers.logic.Piece;
import com.checkers.rules.MaximumCaptureRules;

public final class InternationalRules extends MaximumCaptureRules {
    public static final String ID = "INTERNATIONAL";

    private static final GameConfig CONFIG = new GameConfig(ID, 10, 4, 20,
            GameConfig.SquareLayout.DARK_SQUARES_ONLY, true);

    @Override public String getVariantId() { return ID; }
    @Override public String getDisplayName() { return "International Checkers"; }
    @Override public GameConfig getConfig() { return CONFIG; }

    @Override public int getDrawTurnLimit() { return 50; }
    @Override public boolean resetsDrawOnManMove() { return true; }

    @Override
    public int getEndgameDrawTurnLimit(Board board) {
        int redPieces = 0;
        int blackPieces = 0;
        boolean redHasKing = false;
        boolean blackHasKing = false;
        for (int index = 0; index < board.getCellCount(); index++) {
            if (!board.isPlayableIndex(index)) continue;
            Piece piece = board.getPiece(index);
            if (piece.isRed()) {
                redPieces++;
                redHasKing |= piece.isKing();
            } else if (piece.isBlack()) {
                blackPieces++;
                blackHasKing |= piece.isKing();
            }
        }

        if (!redHasKing || !blackHasKing || Math.min(redPieces, blackPieces) != 1) {
            return 0;
        }
        // FMJD Annex 1, articles 6.3 and 6.4. A turn is one player's move.
        return switch (Math.max(redPieces, blackPieces)) {
            case 1, 2 -> 10;
            case 3 -> 32;
            default -> 0;
        };
    }
}
