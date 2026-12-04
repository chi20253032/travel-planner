package com.example.desktop;

import java.awt.*;
import java.util.Locale;

/**
 * Liquid Glass x Material 3 Expressive Desktop Theme system matching Android ExpressiveThemeId palettes.
 */
public final class LiquidGlassTheme {

    public enum ThemeId {
        OCEAN_TWILIGHT("OCEAN_TWILIGHT", "Ocean Twilight", "#4F46E5", "#06B6D4"),
        SUNSET_RESORT("SUNSET_RESORT", "Sunset Resort", "#EA580C", "#F59E0B"),
        SAKURA_SPRING("SAKURA_SPRING", "Sakura Spring", "#EC4899", "#F472B6"),
        FOREST_ZEN("FOREST_ZEN", "Forest Zen", "#059669", "#10B981"),
        CYBER_NEON("CYBER_NEON", "Cyber Neon", "#7C3AED", "#EC4899"),
        ROYAL_AMBER("ROYAL_AMBER", "Royal Amber", "#B45309", "#F59E0B"),
        NORDIC_FROST("NORDIC_FROST", "Nordic Frost", "#0284C7", "#38BDF8");

        public final String id;
        public final String label;
        public final String primaryHex;
        public final String secondaryHex;

        ThemeId(String id, String label, String primaryHex, String secondaryHex) {
            this.id = id;
            this.label = label;
            this.primaryHex = primaryHex;
            this.secondaryHex = secondaryHex;
        }

        public static ThemeId fromId(String raw) {
            if (raw == null) return OCEAN_TWILIGHT;
            for (ThemeId t : values()) {
                if (t.id.equalsIgnoreCase(raw.trim())) return t;
            }
            return OCEAN_TWILIGHT;
        }
    }

    public final ThemeId themeId;
    public final boolean dark;
    public final Color primary;
    public final Color secondary;
    public final Color bgTop;
    public final Color bgBottom;
    public final Color glassFill;
    public final Color glassBorder;
    public final Color specularHighlight;
    public final Color textPrimary;
    public final Color textSecondary;
    public final Color inputBg;
    public final Color danger;
    public final Color success;

    private LiquidGlassTheme(ThemeId themeId, boolean dark) {
        this.themeId = themeId;
        this.dark = dark;
        this.primary = Color.decode(themeId.primaryHex);
        this.secondary = Color.decode(themeId.secondaryHex);
        if (dark) {
            this.bgTop = new Color(11, 15, 29);
            this.bgBottom = new Color(20, 27, 45);
            this.glassFill = new Color(30, 41, 59, 200);
            this.glassBorder = new Color(255, 255, 255, 42);
            this.specularHighlight = new Color(255, 255, 255, 78);
            this.textPrimary = new Color(241, 245, 249);
            this.textSecondary = new Color(148, 163, 184);
            this.inputBg = new Color(15, 23, 42);
            this.danger = new Color(248, 113, 113);
            this.success = new Color(52, 211, 153);
        } else {
            this.bgTop = new Color(238, 244, 255);
            this.bgBottom = new Color(248, 250, 252);
            this.glassFill = new Color(255, 255, 255, 224);
            this.glassBorder = new Color(203, 213, 225, 195);
            this.specularHighlight = new Color(255, 255, 255, 245);
            this.textPrimary = new Color(15, 23, 42);
            this.textSecondary = new Color(71, 85, 105);
            this.inputBg = new Color(255, 255, 255);
            this.danger = new Color(220, 38, 38);
            this.success = new Color(5, 150, 105);
        }
    }

    public static LiquidGlassTheme create(String themeIdRaw, boolean dark) {
        return new LiquidGlassTheme(ThemeId.fromId(themeIdRaw), dark);
    }

    public static Font uiFont(int style, int size) {
        String[] preferred = {
                "Yu Gothic UI", "Meiryo UI", "Segoe UI", "Malgun Gothic", "Microsoft YaHei UI", Font.SANS_SERIF
        };
        String[] available = GraphicsEnvironment.isHeadless()
                ? new String[0]
                : GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ROOT);
        for (String p : preferred) {
            for (String a : available) {
                if (a.equalsIgnoreCase(p)) {
                    return new Font(a, style, size);
                }
            }
        }
        return new Font(Font.SANS_SERIF, style, size);
    }
}
