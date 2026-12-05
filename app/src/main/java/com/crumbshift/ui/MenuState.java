package com.crumbshift.ui;

import com.crumbshift.GraphicsSettings;
import com.crumbshift.Main;
import com.crumbshift.gameplay.SurvivalRules;
import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.simsilica.lemur.Button;
import com.simsilica.lemur.Command;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.style.ElementId;

/**
 * Manages the Lemur menu screens: Main Menu (New Game, Options, Quit), Pause Menu, Graphics/Audio Options,
 * and End-of-Run Summary screen.
 */
public final class MenuState extends BaseAppState {

    /**
     * Screens that can be displayed by {@link MenuState}.
     */
    public enum Screen {
        NONE, MAIN, PAUSE, OPTIONS, END
    }

    /**
     * Callbacks dispatched to the application coordinator when menu actions are chosen.
     */
    public interface Listener {

        /**
         * Starts a brand new game session from scratch.
         */
        void onNewGame();

        /**
         * Resumes an active paused session.
         */
        void onResumeGame();

        /**
         * Returns from gameplay or end screen to the main menu.
         */
        void onReturnToMainMenu();

        /**
         * Applies updated graphics, audio, and sensitivity settings immediately.
         */
        void onSettingsChanged();

        /**
         * Exits the application cleanly.
         */
        void onQuit();
    }

    private final GraphicsSettings settings;
    private final Listener listener;

    private SimpleApplication simpleApp;
    private Container activePanel;
    private Screen currentScreen = Screen.NONE;
    private Screen optionsReturnScreen = Screen.MAIN;

    private int lastWidth = -1;
    private int lastHeight = -1;

    /**
     * Creates the Lemur menu state.
     *
     * @param settings
     *            live user settings edited by the Options screen
     * @param listener
     *            application callback handler
     */
    public MenuState(GraphicsSettings settings, Listener listener) {
        this.settings = settings;
        this.listener = listener;
    }

    @Override
    protected void initialize(Application app) {
        this.simpleApp = (SimpleApplication) app;
        showMainMenu();
    }

    @Override
    protected void cleanup(Application app) {
        hideAll();
    }

    @Override
    protected void onEnable() {
        // Screen selection is controlled explicitly via showMainMenu / showPauseMenu / showEndScreen.
    }

    @Override
    protected void onDisable() {
        hideAll();
    }

    @Override
    public void update(float tpf) {
        int width = getApplication().getCamera().getWidth();
        int height = getApplication().getCamera().getHeight();
        if (activePanel != null && (width != lastWidth || height != lastHeight)) {
            centerPanel(activePanel);
        }
    }

    /**
     * Returns the currently displayed menu screen.
     *
     * @return active screen enum
     */
    public Screen getCurrentScreen() {
        return currentScreen;
    }

    /**
     * Hides any open menu panel.
     */
    public void hideAll() {
        if (activePanel != null) {
            activePanel.removeFromParent();
            activePanel = null;
        }
        currentScreen = Screen.NONE;
    }

    /**
     * Displays the Main Menu with New Game, Options, and Quit buttons.
     */
    public void showMainMenu() {
        clearPanel();
        currentScreen = Screen.MAIN;
        getApplication().getInputManager().setCursorVisible(true);

        Container panel = new Container();
        Label title = panel.addChild(new Label(Main.GAME_TITLE, new ElementId("title")));
        title.setTextHAlignment(HAlignment.Center);

        Label subtitle = panel.addChild(new Label(
                "Escape the dark biscuit factory. Hide in lockers.\n"
                        + "Eat biscuits to survive. Summon the Fickle Spirit at your peril.",
                new ElementId("subtitle")));
        subtitle.setTextHAlignment(HAlignment.Center);

        addMenuButton(panel, "New Game", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onNewGame();
            }
        });
        addMenuButton(panel, "Options", new Command<Button>() {
            @Override
            public void execute(Button source) {
                optionsReturnScreen = Screen.MAIN;
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "Quit", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onQuit();
            }
        });

        presentPanel(panel);
    }

    /**
     * Displays the in-game Pause Menu.
     */
    public void showPauseMenu() {
        clearPanel();
        currentScreen = Screen.PAUSE;
        getApplication().getInputManager().setCursorVisible(true);

        Container panel = new Container();
        Label title = panel.addChild(new Label("PAUSED", new ElementId("title")));
        title.setTextHAlignment(HAlignment.Center);

        addMenuButton(panel, "Resume", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onResumeGame();
            }
        });
        addMenuButton(panel, "Options", new Command<Button>() {
            @Override
            public void execute(Button source) {
                optionsReturnScreen = Screen.PAUSE;
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "Restart Run", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onNewGame();
            }
        });
        addMenuButton(panel, "Main Menu", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onReturnToMainMenu();
            }
        });

        presentPanel(panel);
    }

    /**
     * Displays the Graphics, Audio, and Controls Options screen.
     */
    public void showOptionsMenu() {
        clearPanel();
        currentScreen = Screen.OPTIONS;
        getApplication().getInputManager().setCursorVisible(true);

        Container panel = new Container();
        Label title = panel.addChild(new Label("OPTIONS", new ElementId("title")));
        title.setTextHAlignment(HAlignment.Center);

        addMenuButton(panel, "Graphics Preset: " + settings.getPreset().name(), new Command<Button>() {
            @Override
            public void execute(Button source) {
                GraphicsSettings.Preset next = nextPreset(settings.getPreset());
                settings.applyPreset(next);
                settings.save();
                listener.onSettingsChanged();
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "Soft Bloom: " + onOff(settings.isSoftBloom()), new Command<Button>() {
            @Override
            public void execute(Button source) {
                settings.setSoftBloom(!settings.isSoftBloom());
                settings.save();
                listener.onSettingsChanged();
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "Real-Time Shadows: " + onOff(settings.isShadows()), new Command<Button>() {
            @Override
            public void execute(Button source) {
                settings.setShadows(!settings.isShadows());
                settings.save();
                listener.onSettingsChanged();
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "FXAA Anti-Aliasing: " + onOff(settings.isFxaa()), new Command<Button>() {
            @Override
            public void execute(Button source) {
                settings.setFxaa(!settings.isFxaa());
                settings.save();
                listener.onSettingsChanged();
                showOptionsMenu();
            }
        });
        addMenuButton(panel, "Resolution (Next Launch): " + settings.getResolutionWidth() + "x"
                + settings.getResolutionHeight(), new Command<Button>() {
                    @Override
                    public void execute(Button source) {
                        cycleResolution();
                        settings.save();
                        showOptionsMenu();
                    }
                });
        addMenuButton(panel,
                "Display Mode (Next Launch): " + (settings.isFullscreen() ? "Fullscreen" : "Windowed"),
                new Command<Button>() {
                    @Override
                    public void execute(Button source) {
                        settings.setFullscreen(!settings.isFullscreen());
                        settings.save();
                        showOptionsMenu();
                    }
                });
        addMenuButton(panel, "Master Volume: " + Math.round(settings.getMasterVolume() * 100f) + "%",
                new Command<Button>() {
                    @Override
                    public void execute(Button source) {
                        float nextVol = settings.getMasterVolume() + 0.25f;
                        if (nextVol > 1.05f) {
                            nextVol = 0f;
                        }
                        settings.setMasterVolume(Math.min(1f, nextVol));
                        settings.save();
                        listener.onSettingsChanged();
                        showOptionsMenu();
                    }
                });
        addMenuButton(panel, "Mouse Sensitivity: " + String.format("%.1fx", settings.getMouseSensitivity()),
                new Command<Button>() {
                    @Override
                    public void execute(Button source) {
                        float nextSens = settings.getMouseSensitivity() + 0.3f;
                        if (nextSens > 2.25f) {
                            nextSens = 0.7f;
                        }
                        settings.setMouseSensitivity(nextSens);
                        settings.save();
                        showOptionsMenu();
                    }
                });
        addMenuButton(panel, "Back", new Command<Button>() {
            @Override
            public void execute(Button source) {
                if (optionsReturnScreen == Screen.PAUSE) {
                    showPauseMenu();
                } else {
                    showMainMenu();
                }
            }
        });

        presentPanel(panel);
    }

    /**
     * Displays the Win or Loss summary screen with stats and replay controls.
     *
     * @param outcome
     *            session ending reason
     * @param elapsedSeconds
     *            survival duration in seconds
     * @param biscuitsEaten
     *            number of biscuits eaten
     * @param breakersPulled
     *            number of breakers activated
     * @param totalBreakers
     *            total breakers required
     * @param spiritSummons
     *            number of times the ghost was summoned
     */
    public void showEndScreen(SurvivalRules.Outcome outcome, float elapsedSeconds, int biscuitsEaten,
            int breakersPulled, int totalBreakers, int spiritSummons) {
        clearPanel();
        currentScreen = Screen.END;
        getApplication().getInputManager().setCursorVisible(true);

        Container panel = new Container();
        String headline;
        String detail;
        ColorRGBA accent;
        if (outcome == SurvivalRules.Outcome.ESCAPED) {
            headline = "YOU ESCAPED THE FACTORY!";
            detail = "The exit doors slammed behind you into the cold night air.";
            accent = new ColorRGBA(0.35f, 0.96f, 0.48f, 1f);
        } else if (outcome == SurvivalRules.Outcome.STARVED) {
            headline = "COLLAPSED FROM HUNGER";
            detail = "You ran out of biscuits in the dark corridors.";
            accent = new ColorRGBA(0.98f, 0.56f, 0.25f, 1f);
        } else {
            headline = "CAUGHT BY THE STALKER";
            detail = "The factory claimed another night-shift worker.";
            accent = new ColorRGBA(0.98f, 0.28f, 0.24f, 1f);
        }

        Label title = panel.addChild(new Label(headline, new ElementId("title")));
        title.setColor(accent);
        title.setTextHAlignment(HAlignment.Center);

        Label desc = panel.addChild(new Label(detail, new ElementId("subtitle")));
        desc.setTextHAlignment(HAlignment.Center);

        int secs = Math.round(elapsedSeconds);
        String summary = String.format(
                "Time: %02d:%02d   |   Breakers: %d/%d   |   Biscuits: %d   |   Spirits Summoned: %d",
                secs / 60, secs % 60, breakersPulled, totalBreakers, biscuitsEaten, spiritSummons);
        Label stats = panel.addChild(new Label(summary));
        stats.setTextHAlignment(HAlignment.Center);

        addMenuButton(panel, "Play Again", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onNewGame();
            }
        });
        addMenuButton(panel, "Main Menu", new Command<Button>() {
            @Override
            public void execute(Button source) {
                listener.onReturnToMainMenu();
            }
        });

        presentPanel(panel);
    }

    /**
     * Cycles through the three standard quality presets.
     *
     * @param current
     *            active preset
     * @return next preset in sequence
     */
    private static GraphicsSettings.Preset nextPreset(GraphicsSettings.Preset current) {
        if (current == GraphicsSettings.Preset.LOW) {
            return GraphicsSettings.Preset.MEDIUM;
        }
        if (current == GraphicsSettings.Preset.MEDIUM) {
            return GraphicsSettings.Preset.HIGH;
        }
        return GraphicsSettings.Preset.LOW;
    }

    /**
     * Cycles preferred desktop resolution among common 16:9 sizes.
     */
    private void cycleResolution() {
        int w = settings.getResolutionWidth();
        if (w < 1280) {
            settings.setResolution(1280, 720);
        } else if (w < 1600) {
            settings.setResolution(1600, 900);
        } else if (w < 1920) {
            settings.setResolution(1920, 1080);
        } else {
            settings.setResolution(1024, 640);
        }
    }

    /**
     * Formats a boolean toggle label.
     *
     * @param value
     *            toggle flag
     * @return "ON" or "OFF"
     */
    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    /**
     * Adds a styled clickable button with a single click command.
     *
     * @param panel
     *            parent container
     * @param text
     *            button text
     * @param command
     *            click handler
     */
    @SuppressWarnings("unchecked")
    private static void addMenuButton(Container panel, String text, Command<Button> command) {
        Button button = panel.addChild(new Button(text));
        button.setTextHAlignment(HAlignment.Center);
        button.addClickCommands(command);
    }

    /**
     * Removes any previously attached menu panel.
     */
    private void clearPanel() {
        if (activePanel != null) {
            activePanel.removeFromParent();
            activePanel = null;
        }
    }

    /**
     * Attaches and centers a newly built menu panel.
     *
     * @param panel
     *            container to show
     */
    private void presentPanel(Container panel) {
        this.activePanel = panel;
        simpleApp.getGuiNode().attachChild(panel);
        centerPanel(panel);
    }

    /**
     * Centers the active menu panel on screen.
     *
     * @param panel
     *            container to position
     */
    private void centerPanel(Container panel) {
        int width = getApplication().getCamera().getWidth();
        int height = getApplication().getCamera().getHeight();
        lastWidth = width;
        lastHeight = height;

        Vector3f pref = panel.getPreferredSize();
        panel.setLocalTranslation((width - pref.x) * 0.5f, (height + pref.y) * 0.5f, 5f);
    }
}
