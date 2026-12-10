package com.checkers.session;

import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;

public final class RememberedLoginStore {

    private static final String USERNAME_KEY = "rememberedUsername";
    private static final String PASSWORD_KEY = "rememberedPassword";
    private static final Preferences PREFERENCES =
            Preferences.userNodeForPackage(RememberedLoginStore.class);

    private RememberedLoginStore() {
    }

    public static Credentials load() {
        String username = PREFERENCES.get(USERNAME_KEY, null);
        String password = PREFERENCES.get(PASSWORD_KEY, null);
        if (username == null || password == null) {
            return null;
        }
        return new Credentials(username, password);
    }

    public static void save(String username, String password) {
        if (username == null || username.isBlank()
                || password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                    "A username and password are required to remember a login.");
        }
        PREFERENCES.put(USERNAME_KEY, username);
        PREFERENCES.put(PASSWORD_KEY, password);
        flushPreferences();
    }

    public static void clear() {
        PREFERENCES.remove(USERNAME_KEY);
        PREFERENCES.remove(PASSWORD_KEY);
        flushPreferences();
    }

    private static void flushPreferences() {
        try {
            PREFERENCES.flush();
        } catch (BackingStoreException exception) {
            throw new IllegalStateException(
                    "Could not persist remembered login information.", exception);
        }
    }

    public record Credentials(String username, String password) {
    }
}
