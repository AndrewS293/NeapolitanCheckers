
package com.checkers.controller;

import com.checkers.localization.AppText;
import javafx.scene.Parent;
import javafx.scene.control.Button;

public final class AppTheme {

    public static final String BACKGROUND = "#F2E9EB";
    public static final String SURFACE = "#ffffff";
    public static final String INK = "#173c36";
    public static final String MUTED = "#52635d";
    public static final String PRIMARY = "#245c50";
    public static final String ACCENT = "#a64b3c";
    public static final String BORDER = "#cbd6ce";

    private AppTheme() { }

    public static void applyBackground(Parent root) {
        AppText.applyOrientation(root);
        root.setStyle("-fx-background-color: " + BACKGROUND + ";"
                + " -fx-font-family: 'Arial';");
    }

    public static void stylePrimaryButton(Button button) {
        button.setStyle("-fx-background-color: " + PRIMARY + ";"
                + " -fx-text-fill: white;"
                + " -fx-font-size: 14px;"
                + " -fx-padding: 10px 20px;"
                + " -fx-background-radius: 12px;"
                + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.15), 8, 0, 0, 3);");
    }

    public static void styleSecondaryButton(Button button) {
        button.setStyle("-fx-background-color: " + SURFACE + ";"
                + " -fx-text-fill: " + INK + ";"
                + " -fx-font-size: 14px;"
                + " -fx-border-color: " + BORDER + ";"
                + " -fx-padding: 10px 20px;"
                + " -fx-background-radius: 12px;"
                + " -fx-border-radius: 12px;"
                + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.10), 6, 0, 0, 2);");
    }
}
