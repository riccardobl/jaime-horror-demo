package com.crumbshift;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Properties;

/**
 * User-configurable graphics, audio, and control settings persisted outside the app bundle.
 */
public final class GraphicsSettings {

    /**
     * Quality presets offered in the Options menu.
     */
    public enum Preset {
        LOW, MEDIUM, HIGH
    }

    private Preset preset = Preset.MEDIUM;
    private boolean softBloom = true;
    private boolean shadows = false;
    private boolean fxaa = true;
    private int resolutionWidth = 1280;
    private int resolutionHeight = 720;
    private boolean fullscreen = false;
    private float masterVolume = 0.85f;
    private float mouseSensitivity = 1.0f;

    /**
     * Creates default settings matching the Medium graphics preset.
     */
    public GraphicsSettings() {
        applyPreset(Preset.MEDIUM);
    }

    /**
     * Applies one of the standard quality presets while preserving volume and sensitivity.
     *
     * @param newPreset
     *            quality preset to apply
     */
    public void applyPreset(Preset newPreset) {
        this.preset = newPreset;
        if (newPreset == Preset.LOW) {
            softBloom = false;
            shadows = false;
            fxaa = false;
        } else if (newPreset == Preset.MEDIUM) {
            softBloom = true;
            shadows = false;
            fxaa = true;
        } else {
            softBloom = true;
            shadows = true;
            fxaa = true;
        }
    }

    /**
     * Returns the active graphics preset.
     *
     * @return current preset
     */
    public Preset getPreset() {
        return preset;
    }

    /**
     * Returns whether Soft Bloom post-processing is enabled.
     *
     * @return true if Soft Bloom is active
     */
    public boolean isSoftBloom() {
        return softBloom;
    }

    /**
     * Enables or disables Soft Bloom.
     *
     * @param enabled
     *            true to enable Soft Bloom
     */
    public void setSoftBloom(boolean enabled) {
        this.softBloom = enabled;
    }

    /**
     * Returns whether real-time shadows are enabled.
     *
     * @return true if real-time shadows are enabled
     */
    public boolean isShadows() {
        return shadows;
    }

    /**
     * Enables or disables real-time shadows.
     *
     * @param enabled
     *            true to enable shadows
     */
    public void setShadows(boolean enabled) {
        this.shadows = enabled;
    }

    /**
     * Returns whether FXAA anti-aliasing is enabled.
     *
     * @return true if FXAA is enabled
     */
    public boolean isFxaa() {
        return fxaa;
    }

    /**
     * Enables or disables FXAA anti-aliasing.
     *
     * @param enabled
     *            true to enable FXAA
     */
    public void setFxaa(boolean enabled) {
        this.fxaa = enabled;
    }

    /**
     * Returns the configured window width in pixels.
     *
     * @return resolution width
     */
    public int getResolutionWidth() {
        return resolutionWidth;
    }

    /**
     * Returns the configured window height in pixels.
     *
     * @return resolution height
     */
    public int getResolutionHeight() {
        return resolutionHeight;
    }

    /**
     * Updates the preferred resolution dimensions.
     *
     * @param width
     *            width in pixels
     * @param height
     *            height in pixels
     */
    public void setResolution(int width, int height) {
        this.resolutionWidth = Math.max(800, width);
        this.resolutionHeight = Math.max(600, height);
    }

    /**
     * Returns whether fullscreen mode is preferred.
     *
     * @return true for fullscreen
     */
    public boolean isFullscreen() {
        return fullscreen;
    }

    /**
     * Sets fullscreen mode preference.
     *
     * @param fullscreen
     *            true for fullscreen
     */
    public void setFullscreen(boolean fullscreen) {
        this.fullscreen = fullscreen;
    }

    /**
     * Returns the master audio volume in [0, 1].
     *
     * @return master volume scalar
     */
    public float getMasterVolume() {
        return masterVolume;
    }

    /**
     * Sets master audio volume clamped to [0, 1].
     *
     * @param volume
     *            master volume scalar
     */
    public void setMasterVolume(float volume) {
        this.masterVolume = Math.max(0f, Math.min(1f, volume));
    }

    /**
     * Returns the mouse look sensitivity multiplier.
     *
     * @return mouse sensitivity multiplier
     */
    public float getMouseSensitivity() {
        return mouseSensitivity;
    }

    /**
     * Sets the mouse look sensitivity multiplier clamped to [0.3, 2.5].
     *
     * @param sensitivity
     *            multiplier
     */
    public void setMouseSensitivity(float sensitivity) {
        this.mouseSensitivity = Math.max(0.3f, Math.min(2.5f, sensitivity));
    }

    /**
     * Resolves the platform-appropriate per-game writable configuration directory.
     *
     * @return directory path for Jaime's Horror configuration files
     */
    public static Path resolveConfigDirectory() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String home = System.getProperty("user.home", ".");
        if (os.contains("win")) {
            String localAppData = System.getenv("LOCALAPPDATA");
            Path base = (localAppData != null && !localAppData.isEmpty()) ? Paths.get(localAppData) : Paths
                    .get(home, "AppData", "Local");
            return base.resolve("CrumbShift").resolve("config");
        }
        if (os.contains("mac")) {
            return Paths.get(home, "Library", "Application Support", "crumb-shift", "config");
        }
        String xdg = System.getenv("XDG_DATA_HOME");
        Path base = (xdg != null && !xdg.isEmpty() && Paths.get(xdg).isAbsolute()) ? Paths.get(xdg) : Paths
                .get(home, ".local", "share");
        return base.resolve("crumb-shift").resolve("config");
    }

    /**
     * Loads persisted settings from disk, falling back to defaults if absent or invalid.
     *
     * @return loaded settings instance
     */
    public static GraphicsSettings load() {
        GraphicsSettings settings = new GraphicsSettings();
        Path file = resolveConfigDirectory().resolve("settings.properties");
        if (!Files.isRegularFile(file)) {
            return settings;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
            String presetName = props.getProperty("preset", "MEDIUM");
            try {
                settings.applyPreset(Preset.valueOf(presetName));
            } catch (IllegalArgumentException ignored) {
                settings.applyPreset(Preset.MEDIUM);
            }
            settings.softBloom = Boolean
                    .parseBoolean(props.getProperty("softBloom", String.valueOf(settings.softBloom)));
            settings.shadows = Boolean
                    .parseBoolean(props.getProperty("shadows", String.valueOf(settings.shadows)));
            settings.fxaa = Boolean.parseBoolean(props.getProperty("fxaa", String.valueOf(settings.fxaa)));
            settings.fullscreen = Boolean.parseBoolean(props.getProperty("fullscreen", "false"));
            settings.setResolution(parseInt(props.getProperty("width"), 1280),
                    parseInt(props.getProperty("height"), 720));
            settings.setMasterVolume(parseFloat(props.getProperty("volume"), 0.85f));
            settings.setMouseSensitivity(parseFloat(props.getProperty("sensitivity"), 1.0f));
        } catch (IOException ignored) {
            return settings;
        }
        return settings;
    }

    /**
     * Persists the current settings to the per-game configuration directory.
     */
    public void save() {
        Path dir = resolveConfigDirectory();
        Path file = dir.resolve("settings.properties");
        Properties props = new Properties();
        props.setProperty("preset", preset.name());
        props.setProperty("softBloom", String.valueOf(softBloom));
        props.setProperty("shadows", String.valueOf(shadows));
        props.setProperty("fxaa", String.valueOf(fxaa));
        props.setProperty("fullscreen", String.valueOf(fullscreen));
        props.setProperty("width", String.valueOf(resolutionWidth));
        props.setProperty("height", String.valueOf(resolutionHeight));
        props.setProperty("volume", String.valueOf(masterVolume));
        props.setProperty("sensitivity", String.valueOf(mouseSensitivity));
        try {
            Files.createDirectories(dir);
            try (OutputStream out = Files.newOutputStream(file)) {
                props.store(out, Main.GAME_TITLE + " user preferences");
            }
        } catch (IOException ignored) {
            // Non-fatal if user storage is read-only.
        }
    }

    /**
     * Parses an integer property safely with a fallback default.
     *
     * @param text
     *            raw string value
     * @param fallback
     *            default value on parse failure
     * @return parsed integer or fallback
     */
    private static int parseInt(String text, int fallback) {
        if (text == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    /**
     * Parses a float property safely with a fallback default.
     *
     * @param text
     *            raw string value
     * @param fallback
     *            default value on parse failure
     * @return parsed float or fallback
     */
    private static float parseFloat(String text, float fallback) {
        if (text == null) {
            return fallback;
        }
        try {
            return Float.parseFloat(text.trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
