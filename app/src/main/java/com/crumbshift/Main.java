package com.crumbshift;

import com.crumbshift.ai.MonsterState;
import com.crumbshift.audio.AudioManagerState;
import com.crumbshift.gameplay.GameplayModeState;
import com.crumbshift.gameplay.SurvivalRules;
import com.crumbshift.player.FirstPersonControllerState;
import com.crumbshift.spirit.GhostState;
import com.crumbshift.ui.CrumbShiftStyles;
import com.crumbshift.ui.HudState;
import com.crumbshift.ui.MenuState;
import com.crumbshift.world.FactoryMap;
import com.crumbshift.world.FactoryWorldState;
import com.jme3.app.SimpleApplication;
import com.jme3.bullet.BulletAppState;
import com.jme3.input.KeyInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.post.filters.KHRToneMapFilter;
import com.jme3.post.filters.SoftBloomFilter;
import com.jme3.post.filters.TranslucentBucketFilter;
import com.jme3.shadow.DirectionalLightShadowRenderer;
import com.jme3.shadow.EdgeFilteringMode;
import com.simsilica.lemur.GuiGlobals;

/**
 * Main entry point for Jaime's Horror shared across desktop launchers. Configures PBR post-processing (Soft
 * Bloom + Khronos PBR Neutral tone mapping), Lemur UI styling, physics, audio, and gameplay/menu state
 * transitions.
 */
public final class Main extends SimpleApplication
        implements MenuState.Listener, GameplayModeState.SessionEndListener, ActionListener {

    /**
     * The title shown in the game and its desktop window.
     */
    public static final String GAME_TITLE = "Jaime's Horror";

    private static final String ACT_PAUSE = "CrumbTogglePause";

    private final GraphicsSettings graphicsSettings;
    private FactoryMap factoryMap;
    private FilterPostProcessor postProcessor;
    private SoftBloomFilter softBloomFilter;
    private KHRToneMapFilter toneMapFilter;
    private FogFilter fogFilter;
    private FXAAFilter fxaaFilter;
    private TranslucentBucketFilter translucentFilter;
    private DirectionalLightShadowRenderer shadowRenderer;

    private GameplayModeState gameplayState;
    private MenuState menuState;
    private FactoryWorldState worldState;
    private AudioManagerState audioState;
    private FirstPersonControllerState playerState;

    /**
     * Creates the Jaime's Horror application with the given user graphics settings.
     *
     * @param graphicsSettings
     *            persisted or default graphics and audio settings
     */
    public Main(GraphicsSettings graphicsSettings) {
        this.graphicsSettings = graphicsSettings;
    }

    /**
     * Creates the Jaime's Horror application loading persisted settings from disk.
     */
    public Main() {
        this(GraphicsSettings.load());
    }

    @Override
    public void simpleInitApp() {
        // Disable default debug fly camera and stock ESC-to-quit mapping so Pause works cleanly.
        if (flyCam != null) {
            flyCam.setEnabled(false);
        }
        if (inputManager.hasMapping(INPUT_MAPPING_EXIT)) {
            inputManager.deleteMapping(INPUT_MAPPING_EXIT);
        }
        setDisplayStatView(false);
        setDisplayFps(false);

        viewPort.setBackgroundColor(new ColorRGBA(0.018f, 0.022f, 0.028f, 1f));

        // Initialize Lemur UI and register the shared Jaime's Horror style before building menus.
        GuiGlobals.initialize(this);
        CrumbShiftStyles.register();

        // Build shared world model and attach core application states in dependency order.
        factoryMap = FactoryMap.createDefault();
        BulletAppState bulletState = new BulletAppState();
        stateManager.attach(bulletState);

        audioState = new AudioManagerState(graphicsSettings.getMasterVolume());
        stateManager.attach(audioState);

        worldState = new FactoryWorldState(factoryMap);
        stateManager.attach(worldState);

        MonsterState monsterState = new MonsterState(factoryMap);
        stateManager.attach(monsterState);

        GhostState ghostState = new GhostState(factoryMap);
        stateManager.attach(ghostState);

        HudState hudState = new HudState();
        hudState.setEnabled(false);
        stateManager.attach(hudState);

        gameplayState = new GameplayModeState(factoryMap, this);
        gameplayState.setEnabled(false);
        stateManager.attach(gameplayState);

        playerState = new FirstPersonControllerState(factoryMap, graphicsSettings, gameplayState);
        playerState.setEnabled(false);
        stateManager.attach(playerState);

        menuState = new MenuState(graphicsSettings, this);
        stateManager.attach(menuState);

        // Configure PBR post-processing chain: Soft Bloom -> Khronos PBR Neutral tone mapping -> Fog -> FXAA.
        setupPostProcessing();
        applyGraphicsSettings();

        // Bind Escape key for pausing and resuming gameplay.
        inputManager.addMapping(ACT_PAUSE, new KeyTrigger(KeyInput.KEY_ESCAPE));
        inputManager.addListener(this, ACT_PAUSE);

        // Frame the starting factory scene behind the Main Menu looking east down the lit loading dock.
        Vector3f startPos = factoryMap.getPlayerStartWorld();
        cam.setLocation(new Vector3f(startPos.x - 0.4f, 1.72f, startPos.z));
        cam.setRotation(new Quaternion().fromAngles(-0.07f, (float) (Math.PI * 0.5), 0f));

        // Re-apply graphics settings once states finish initialize() so shadows find the world light.
        enqueue(new Runnable() {
            @Override
            public void run() {
                applyGraphicsSettings();
            }
        });
    }

    @Override
    public void loseFocus() {
        super.loseFocus();
        if (playerState != null) {
            playerState.clearInputs();
        }
        // Automatically pause active gameplay when the window loses focus.
        if (gameplayState != null && gameplayState.isEnabled()) {
            pauseGameplay();
        }
    }

    /**
     * Builds the viewport post-processing chain with Khronos PBR Neutral tone mapping, Soft Bloom, industrial
     * fog, FXAA, and soft translucent particles.
     */
    private void setupPostProcessing() {
        postProcessor = new FilterPostProcessor(assetManager);
        if (settings != null && settings.getSamples() > 1) {
            postProcessor.setNumSamples(settings.getSamples());
        }

        fogFilter = new FogFilter(new ColorRGBA(0.025f, 0.032f, 0.042f, 1f), 0.65f, 48.0f);
        postProcessor.addFilter(fogFilter);

        softBloomFilter = new SoftBloomFilter();
        softBloomFilter.setGlowFactor(0.32f);
        softBloomFilter.setEnabled(graphicsSettings.isSoftBloom());
        postProcessor.addFilter(softBloomFilter);

        // Khronos PBR Neutral tone mapping always stays active for PBR materials.
        toneMapFilter = new KHRToneMapFilter();
        postProcessor.addFilter(toneMapFilter);

        fxaaFilter = new FXAAFilter();
        fxaaFilter.setEnabled(graphicsSettings.isFxaa());
        postProcessor.addFilter(fxaaFilter);

        translucentFilter = new TranslucentBucketFilter(true);
        postProcessor.addFilter(translucentFilter);

        viewPort.addProcessor(postProcessor);
    }

    /**
     * Applies current {@link GraphicsSettings} to post-processing filters, optional shadows, and audio.
     */
    private void applyGraphicsSettings() {
        if (softBloomFilter != null) {
            softBloomFilter.setEnabled(graphicsSettings.isSoftBloom());
        }
        if (fxaaFilter != null) {
            fxaaFilter.setEnabled(graphicsSettings.isFxaa());
        }
        if (audioState != null) {
            audioState.setMasterVolume(graphicsSettings.getMasterVolume());
        }

        // Attach or detach real-time shadow renderer on demand.
        if (graphicsSettings.isShadows()) {
            if (shadowRenderer == null && worldState != null && worldState.getKeyDirectionalLight() != null) {
                shadowRenderer = new DirectionalLightShadowRenderer(assetManager, 1024, 2);
                shadowRenderer.setLight(worldState.getKeyDirectionalLight());
                shadowRenderer.setShadowIntensity(0.45f);
                shadowRenderer.setEdgeFilteringMode(EdgeFilteringMode.PCFPOISSON);
                viewPort.addProcessor(shadowRenderer);
            }
        } else if (shadowRenderer != null) {
            viewPort.removeProcessor(shadowRenderer);
            shadowRenderer = null;
        }
    }

    /**
     * Pauses active gameplay and opens the Lemur Pause Menu.
     */
    private void pauseGameplay() {
        if (gameplayState != null && gameplayState.isEnabled()) {
            gameplayState.setEnabled(false);
        }
        if (menuState != null) {
            menuState.showPauseMenu();
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!ACT_PAUSE.equals(name) || !isPressed) {
            return;
        }
        if (gameplayState != null && gameplayState.isEnabled()) {
            pauseGameplay();
        } else if (menuState != null && menuState.getCurrentScreen() == MenuState.Screen.PAUSE) {
            onResumeGame();
        }
    }

    @Override
    public void onNewGame() {
        if (menuState != null) {
            menuState.hideAll();
        }
        if (gameplayState != null) {
            gameplayState.startFreshRun();
        }
    }

    @Override
    public void onResumeGame() {
        if (menuState != null) {
            menuState.hideAll();
        }
        if (gameplayState != null && gameplayState.isSessionRunning()) {
            gameplayState.setEnabled(true);
        }
    }

    @Override
    public void onReturnToMainMenu() {
        if (gameplayState != null) {
            gameplayState.abortSession();
        }
        if (menuState != null) {
            menuState.showMainMenu();
        }
    }

    @Override
    public void onSettingsChanged() {
        applyGraphicsSettings();
    }

    @Override
    public void onQuit() {
        stop();
    }

    @Override
    public void onSessionEnded(SurvivalRules.Outcome outcome, float elapsedSeconds, int biscuitsEaten,
            int breakersPulled, int totalBreakers, int spiritSummons) {
        if (menuState != null) {
            menuState.showEndScreen(outcome, elapsedSeconds, biscuitsEaten, breakersPulled, totalBreakers,
                    spiritSummons);
        }
    }
}
