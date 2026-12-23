package com.smooththai.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.smooththai.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Simple JSON-backed config for SmoothThai. Stores the Thai font scale multiplier, the selected
 * font, and whether Caxton should be installed automatically; the font settings are applied to
 * {@code minecraft:font/default.json} at resource load time.
 */
public final class SmoothThaiConfig {

    public static final double MIN_FONT_SCALE = 0.5;
    public static final double MAX_FONT_SCALE = 2.0;

    /** Thai fonts, in the order they are offered in the settings UI. */
    public static final List<String> FONTS = List.of(
            "noto_sans_thai", "sarabun", "prompt", "kanit", "ibm_plex_sans_thai",
            "mitr", "mali", "k2d", "niramit");
    public static final String DEFAULT_FONT = FONTS.get(0);

    private static final double DEFAULT_FONT_SCALE = 1.0;
    private static final String FONT_SCALE_KEY = "font_scale";
    private static final String FONT_KEY = "font";
    private static final String CAXTON_KEY = "caxton";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static boolean loaded;
    private static double fontScale = DEFAULT_FONT_SCALE;
    private static String font = DEFAULT_FONT;
    private static boolean caxtonEnabled = true;
    private static volatile FontAvailability fontAvailability = fileName -> true;

    private SmoothThaiConfig() {
    }

    /**
     * Lets a version-specific layer (currently 1.21.1, where fonts are downloaded on demand)
     * tell the shared font-rewriting mixin whether the selected font file is actually available.
     * Other versions keep the default of always being available.
     */
    @FunctionalInterface
    public interface FontAvailability {
        boolean isAvailable(String fileName);
    }

    /** Fonts the player added by hand; supplied by the client layer that owns the fonts folder. */
    public interface UserFonts {
        boolean exists(String id);

        String displayName(String id);
    }

    public static final String USER_FONT_PREFIX = "user_";
    private static volatile UserFonts userFonts;

    public static synchronized void setUserFonts(UserFonts fonts) {
        userFonts = fonts;
        // A saved user font id can only be validated once the hook exists, so re-read the file.
        loaded = false;
    }

    public static boolean isUserFont(String id) {
        return id != null && id.startsWith(USER_FONT_PREFIX);
    }

    public static void setFontAvailability(FontAvailability availability) {
        fontAvailability = availability != null ? availability : fileName -> true;
    }

    public static boolean isFontFileAvailable(String fileName) {
        return fontAvailability.isAvailable(fileName);
    }

    public static synchronized double getFontScale() {
        ensureLoaded();
        return fontScale;
    }

    public static synchronized void setFontScale(double scale) {
        loaded = true;
        fontScale = clamp(scale);
        save();
    }

    public static synchronized String getFont() {
        ensureLoaded();
        return font;
    }

    public static synchronized void setFont(String id) {
        loaded = true;
        font = normalizeFont(id);
        save();
    }

    /** Whether SmoothThai may download Caxton into {@code mods/} automatically. */
    public static synchronized boolean isCaxtonEnabled() {
        ensureLoaded();
        return caxtonEnabled;
    }

    public static synchronized void setCaxtonEnabled(boolean enabled) {
        loaded = true;
        caxtonEnabled = enabled;
        save();
    }

    /** Index of the selected font in {@link #FONTS}; drives the Sodium integer option. */
    public static synchronized int getFontIndex() {
        ensureLoaded();
        return Math.max(0, FONTS.indexOf(font));
    }

    public static synchronized void setFontIndex(int index) {
        setFont(FONTS.get(Math.max(0, Math.min(FONTS.size() - 1, index))));
    }

    /** File name (within {@code font/} and {@code textures/font/}) of the selected font. */
    public static String fontFile() {
        return getFont() + ".ttf";
    }

    /** Localised display name of a bundled font id. */
    public static Component fontName(String id) {
        UserFonts custom = userFonts;
        if (isUserFont(id) && custom != null) {
            return Component.literal(custom.displayName(id));
        }
        return Component.translatable("options.smooththai.font." + id);
    }

    /** Label shown on the font selector widget, e.g. "Thai Font: Sarabun". */
    public static Component fontSelectionLabel() {
        return Component.translatable("options.smooththai.font_selection")
                .append(Component.literal(": "))
                .append(fontName(getFont()));
    }

    /** Advances the selected font by {@code step} entries, wrapping around. */
    public static synchronized void cycleFont(int step) {
        int size = FONTS.size();
        int index = (FONTS.indexOf(getFont()) + step) % size;
        if (index < 0) {
            index += size;
        }
        setFontIndex(index);
    }

    private static String normalizeFont(String id) {
        UserFonts custom = userFonts;
        if (isUserFont(id) && custom != null && custom.exists(id)) {
            return id;
        }
        return id != null && FONTS.contains(id) ? id : DEFAULT_FONT;
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;

        Path file = configFile();
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try (var reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            if (json.has(FONT_SCALE_KEY)) {
                fontScale = clamp(json.get(FONT_SCALE_KEY).getAsDouble());
            }
            if (json.has(FONT_KEY)) {
                font = normalizeFont(json.get(FONT_KEY).getAsString());
            }
            if (json.has(CAXTON_KEY)) {
                caxtonEnabled = json.get(CAXTON_KEY).getAsBoolean();
            }
        } catch (Exception e) {
            Constants.LOG.warn("SmoothThai: could not read config {}, using defaults", file, e);
        }
    }

    private static void save() {
        Path file = configFile();
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            JsonObject json = new JsonObject();
            json.addProperty(FONT_SCALE_KEY, fontScale);
            json.addProperty(FONT_KEY, font);
            json.addProperty(CAXTON_KEY, caxtonEnabled);
            Files.writeString(file, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (IOException e) {
            Constants.LOG.warn("SmoothThai: could not save config {}", file, e);
        }
    }

    private static Path configFile() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }
        return minecraft.gameDirectory.toPath().resolve("config").resolve(Constants.MOD_ID + ".json");
    }

    private static double clamp(double value) {
        if (Double.isNaN(value)) {
            return DEFAULT_FONT_SCALE;
        }
        return Math.max(MIN_FONT_SCALE, Math.min(MAX_FONT_SCALE, value));
    }
}
