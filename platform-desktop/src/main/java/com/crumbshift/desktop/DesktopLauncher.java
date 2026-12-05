package com.crumbshift.desktop;

import com.crumbshift.GraphicsSettings;
import com.crumbshift.Main;
import com.jme3.system.AppSettings;
import java.util.Locale;

/**
 * Desktop entry point for Jaime's Horror on Windows, Linux, and macOS.
 */
public final class DesktopLauncher {

    private DesktopLauncher() {
    }

    /**
     * Validates the desktop platform, applies saved display preferences, and launches the game.
     *
     * @param args
     *            command-line arguments
     */
    public static void main(String[] args) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String platform = "unsupported OS";
        if (os.contains("mac")) {
            platform = "macos";
        } else if (os.contains("win")) {
            platform = "windows";
        } else if (os.contains("linux")) {
            platform = "linux";
        }
        if (!java.util.List.of("windows", "linux", "macos").contains(platform)) {
            throw new IllegalStateException("This project was not configured for " + platform);
        }

        GraphicsSettings userSettings = GraphicsSettings.load();
        Main game = new Main(userSettings);
        AppSettings settings = new AppSettings(true);
        settings.setTitle(Main.GAME_TITLE);
        settings.setWidth(userSettings.getResolutionWidth());
        settings.setHeight(userSettings.getResolutionHeight());
        settings.setFullscreen(userSettings.isFullscreen());
        settings.setVSync(true);
        String rendererOverride = System.getProperty("jme.renderer", System.getenv("JME_RENDERER"));
        if (rendererOverride != null && !rendererOverride.isBlank()) {
            settings.setRenderer(rendererOverride.trim());
        } else {
            settings.setRenderer(AppSettings.ANGLE_GLES3);
        }
        game.setSettings(settings);
        game.setShowSettings(false);

        game.start();
    }
}
