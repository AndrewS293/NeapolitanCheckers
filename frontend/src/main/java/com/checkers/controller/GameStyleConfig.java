package com.checkers.controller;

import javafx.scene.paint.Color;

public class GameStyleConfig {
    public static final int BOARD_SIZE = 8;
    public static final double SQUARE_SIZE = 60.0;
    public static final Color DARK_SQUARE_COLOR = Color.BROWN;
    public static final Color LIGHT_SQUARE_COLOR = Color.LIGHTGRAY;
    public static final Color BLACK_PIECE_COLOR = Color.BLACK;
    public static final Color RED_PIECE_COLOR = Color.RED;
    static Color squareColor(String variantId, boolean dark) {
        if ("SENEGALESE".equalsIgnoreCase(variantId)) {
            return Color.web(dark ? "#53785E" : "#F4E8C7");
        }
        if ("TURKISH".equalsIgnoreCase(variantId)) {
            return Color.web(dark ? "#D2691E" : "#F5DEB3");
        }
        return Color.web(dark ? "#926C52" : "#F1DCC0");
    }

    static Color internationalPieceColor(boolean white) {
        return Color.web(white ? "#FFF6E6" : "#29343D");
    }

    public static final Color PIECE_OUTLINE_COLOR = Color.DARKGRAY;
}
