package com.checkers.variants.senegalese;

import com.checkers.config.GameConfig;
import com.checkers.rules.MaximumCaptureRules;

public final class SenegaleseRules extends MaximumCaptureRules {
    private final GameConfig config;

    public SenegaleseRules() {
        this(new GameConfig("SENEGALESE", 10, 4, 20,
                GameConfig.SquareLayout.DARK_SQUARES_ONLY, true));
    }

    public SenegaleseRules(GameConfig config) {
        if (config == null || !"SENEGALESE".equals(config.getVariantId())) {
            throw new IllegalArgumentException("Wrong GameConfig");
        }
        this.config = config;
    }

    @Override public String getVariantId() { return "SENEGALESE"; }
    @Override public String getDisplayName() { return "Senegalese Checkers"; }
    @Override public GameConfig getConfig() { return config; }
}
