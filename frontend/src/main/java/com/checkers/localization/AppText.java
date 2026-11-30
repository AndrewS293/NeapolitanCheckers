package com.checkers.localization;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;
import javafx.geometry.NodeOrientation;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;

/** Shared translations and persisted language preference for the JavaFX app. */
public final class AppText {
    private static final String PREFERENCE_KEY = "language";
    private static final Preferences PREFERENCES =
            Preferences.userNodeForPackage(AppText.class);

    private AppText() { }

    public static AppLanguage language() {
        return AppLanguage.fromCode(PREFERENCES.get(PREFERENCE_KEY, "en"));
    }

    public static void setLanguage(AppLanguage language) {
        if (language == null) {
            throw new IllegalArgumentException("Language cannot be null.");
        }
        PREFERENCES.put(PREFERENCE_KEY, language.code());
    }

    public static List<AppLanguage> languages() {
        return List.of(AppLanguage.values());
    }

    public static String text(String english) {
        if (language() == AppLanguage.ENGLISH) {
            return english;
        }

        Map<String, String> map = loadBundle(language());
        return map.getOrDefault(english, english);
    }

    public static String text(String english, Object... arguments) {
        String translated = text(english);
        return MessageFormat.format(translated, arguments);
    }

    public static void applyOrientation(Parent parent) {
        parent.setNodeOrientation(language() == AppLanguage.ARABIC
                ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT);
    }

    public static ComboBox<AppLanguage> languagePicker(Runnable onChanged) {
        ComboBox<AppLanguage> picker = new ComboBox<>();
        picker.getItems().setAll(languages());
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(AppLanguage language) {
                return language == null ? "" : language.displayName();
            }

            @Override
            public AppLanguage fromString(String value) {
                return AppLanguage.byDisplayName().get(value);
            }
        });
        picker.getSelectionModel().select(language());
        picker.setOnAction(event -> {
            AppLanguage selected = picker.getValue();
            if (selected != null && selected != language()) {
                setLanguage(selected);
                onChanged.run();
            }
        });
        return picker;
    }

    private static Map<String, String> loadBundle(AppLanguage language) {
        String baseName = "messages";
        String resourceName = String.format("%s_%s.properties", baseName, language.code());
        Map<String, String> map = new HashMap<>();

        try (InputStream stream = AppText.class.getResourceAsStream("/" + resourceName);
             BufferedReader reader = stream == null
                     ? null
                     : new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            if (reader != null) {
                reader.lines().forEach(line -> {
                    if (line.isBlank() || line.startsWith("#")) {
                        return;
                    }
                    String[] parts = line.split("=", 2);
                    if (parts.length == 2) {
                        map.put(parts[0], parts[1]);
                    }
                });
            }
        } catch (IOException e) {
            // Fallback to English properties or empty
            // e.printStackTrace();
        }

        return map;
    }
}
