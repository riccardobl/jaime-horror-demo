package com.crumbshift.ui;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.simsilica.lemur.Container;
import com.simsilica.lemur.HAlignment;
import com.simsilica.lemur.Label;
import com.simsilica.lemur.ProgressBar;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.SpringGridLayout;
import com.simsilica.lemur.style.ElementId;

/**
 * Displays the industrial-horror Lemur HUD: visual Hunger progress bar, power breaker progress, biscuit
 * count, Fickle Spirit monster-direction banner, temporary alerts, center reticle, and riveted bronze
 * interaction prompts.
 */
public final class HudState extends BaseAppState {

    private static final ColorRGBA HUNGER_GOOD = new ColorRGBA(0.92f, 0.64f, 0.22f, 0.96f);
    private static final ColorRGBA HUNGER_LOW = new ColorRGBA(0.92f, 0.22f, 0.18f, 0.98f);
    private static final ColorRGBA SPIRIT_COLOR = new ColorRGBA(0.55f, 0.98f, 1.0f, 1f);
    private static final ColorRGBA ALERT_WARN = new ColorRGBA(1.0f, 0.44f, 0.52f, 1f);
    private static final ColorRGBA PROMPT_COLOR = new ColorRGBA(0.99f, 0.85f, 0.48f, 1f);

    private SimpleApplication simpleApp;
    private Container statsPanel;
    private ProgressBar hungerBar;
    private QuadBackgroundComponent hungerFillBg;
    private Label objectiveLabel;
    private Label biscuitCountLabel;

    private Container spiritPanel;
    private Label spiritLabel;

    private Container alertPanel;
    private Label alertLabel;
    private float alertTimer = 0f;

    private Container promptPanel;
    private Label promptLabel;
    private Label reticleLabel;

    private Container statusPanel;
    private Label statusLabel;

    private int lastWidth = -1;
    private int lastHeight = -1;

    @Override
    protected void initialize(Application app) {
        this.simpleApp = (SimpleApplication) app;

        // Top-left riveted iron survival & objective gauge.
        statsPanel = new Container(new SpringGridLayout(), new ElementId("hudPanel"));
        Label header = statsPanel.addChild(new Label("SHIFT STATUS"));
        header.setColor(new ColorRGBA(0.95f, 0.72f, 0.34f, 1f));
        header.setFontSize(13f);

        hungerBar = statsPanel.addChild(new ProgressBar());
        hungerBar.setPreferredSize(new Vector3f(230f, 22f, 0f));
        hungerBar.setProgressPercent(1.0);
        hungerBar.setMessage("HUNGER  100%");
        hungerFillBg = new QuadBackgroundComponent(HUNGER_GOOD.clone());
        hungerBar.getValueIndicator().setBackground(hungerFillBg);

        objectiveLabel = statsPanel.addChild(new Label("BREAKERS: 0 / 3  (Exit Locked)"));
        objectiveLabel.setFontSize(15f);
        biscuitCountLabel = statsPanel.addChild(new Label("BISCUITS EATEN: 0"));
        biscuitCountLabel.setFontSize(15f);

        // Top-center spectral cyan iron banner for the Fickle Spirit monster tracker.
        spiritPanel = new Container(new SpringGridLayout(), new ElementId("spiritBanner"));
        spiritLabel = spiritPanel.addChild(new Label(""));
        spiritLabel.setColor(SPIRIT_COLOR);
        spiritLabel.setFontSize(16f);
        spiritLabel.setTextHAlignment(HAlignment.Center);

        // Upper-center toast for traps, hiding, breaker unlocks, and spirit mischief.
        alertPanel = new Container(new SpringGridLayout(), new ElementId("hudPanel"));
        alertLabel = alertPanel.addChild(new Label(""));
        alertLabel.setColor(ALERT_WARN);
        alertLabel.setTextHAlignment(HAlignment.Center);

        // Center reticle and riveted bronze [E] interaction prompt plaque.
        reticleLabel = new Label("+");
        reticleLabel.setFontSize(22f);
        reticleLabel.setColor(new ColorRGBA(0.96f, 0.94f, 0.88f, 0.80f));

        promptPanel = new Container(new SpringGridLayout(), new ElementId("promptBanner"));
        promptLabel = promptPanel.addChild(new Label(""));
        promptLabel.setColor(PROMPT_COLOR);
        promptLabel.setFontSize(16f);
        promptLabel.setTextHAlignment(HAlignment.Center);

        // Bottom-left flashlight / stealth / controls footer.
        statusPanel = new Container(new SpringGridLayout(), new ElementId("hudPanel"));
        statusLabel = statusPanel.addChild(new Label(""));
        statusLabel.setFontSize(14f);
    }

    @Override
    protected void cleanup(Application app) {
        detachHudPanels();
    }

    @Override
    protected void onEnable() {
        attachHudPanels();
        layoutHud();
    }

    @Override
    protected void onDisable() {
        detachHudPanels();
    }

    @Override
    public void update(float tpf) {
        Camera cam = getApplication().getCamera();
        if (cam.getWidth() != lastWidth || cam.getHeight() != lastHeight) {
            layoutHud();
        }
        if (alertTimer > 0f) {
            alertTimer -= tpf;
            if (alertTimer <= 0f) {
                alertPanel.removeFromParent();
            }
        }
    }

    /**
     * Updates all live HUD widgets from current gameplay state.
     *
     * @param hungerPercent
     *            player hunger in [0, 100]
     * @param breakersPulled
     *            activated breakers count
     * @param totalBreakers
     *            total required breakers
     * @param biscuitsEaten
     *            total biscuits eaten this run
     * @param spiritActive
     *            true when the Fickle Spirit is summoned
     * @param spiritSeconds
     *            remaining spirit duration in seconds
     * @param monsterHint
     *            relative monster direction callout from the spirit
     * @param interactionPrompt
     *            current [E] interaction prompt, or empty string
     * @param flashlightOn
     *            true when flashlight is lit
     * @param hiding
     *            true when hidden inside a locker
     * @param snared
     *            true when immobilized by a spectral trap
     */
    public void updateHud(float hungerPercent, int breakersPulled, int totalBreakers, int biscuitsEaten,
            boolean spiritActive, float spiritSeconds, String monsterHint, String interactionPrompt,
            boolean flashlightOn, boolean hiding, boolean snared) {
        if (!isEnabled() || statsPanel == null) {
            return;
        }

        // Update visual Hunger progress bar and tint it crimson when critically low.
        int pct = Math.max(0, Math.min(100, Math.round(hungerPercent)));
        hungerBar.setProgressPercent(pct / 100.0);
        hungerBar.setMessage("HUNGER  " + pct + "%");
        hungerFillBg.setColor(pct <= 28 ? HUNGER_LOW : HUNGER_GOOD);

        if (breakersPulled >= totalBreakers) {
            objectiveLabel
                    .setText("BREAKERS: " + breakersPulled + " / " + totalBreakers + "  (EXIT UNLOCKED!)");
            objectiveLabel.setColor(new ColorRGBA(0.35f, 0.96f, 0.46f, 1f));
        } else {
            objectiveLabel
                    .setText("BREAKERS: " + breakersPulled + " / " + totalBreakers + "  (Find Switches)");
            objectiveLabel.setColor(new ColorRGBA(0.93f, 0.90f, 0.83f, 1f));
        }
        biscuitCountLabel.setText("BISCUITS EATEN: " + biscuitsEaten);

        // Show or hide the Fickle Spirit tracking banner.
        if (spiritActive) {
            spiritLabel.setText("SPIRIT ACTIVE (" + Math.max(1, Math.round(spiritSeconds))
                    + "s) - MONSTER IS " + monsterHint + " - GO THE OPPOSITE WAY!");
            if (spiritPanel.getParent() == null) {
                simpleApp.getGuiNode().attachChild(spiritPanel);
            }
            centerHorizontally(spiritPanel, getApplication().getCamera().getHeight() - 18f);
        } else if (spiritPanel.getParent() != null) {
            spiritPanel.removeFromParent();
        }

        // Contextual interaction prompt near screen center.
        if (interactionPrompt != null && !interactionPrompt.isEmpty()) {
            promptLabel.setText(interactionPrompt);
            if (promptPanel.getParent() == null) {
                simpleApp.getGuiNode().attachChild(promptPanel);
            }
            centerHorizontally(promptPanel, getApplication().getCamera().getHeight() * 0.41f);
        } else if (promptPanel.getParent() != null) {
            promptPanel.removeFromParent();
        }

        // Bottom status strip.
        String stateTag;
        if (snared) {
            stateTag = "SNARED BY SPIRIT TRAP!";
            statusLabel.setColor(ALERT_WARN);
        } else if (hiding) {
            stateTag = "HIDDEN IN LOCKER  ([E] Exit)";
            statusLabel.setColor(SPIRIT_COLOR);
        } else {
            stateTag = "FLASHLIGHT: " + (flashlightOn ? "ON" : "OFF")
                    + "   |   WASD Move  |  SHIFT Sprint  |  E Interact  |  F Light  |  ESC Pause";
            statusLabel.setColor(new ColorRGBA(0.84f, 0.86f, 0.88f, 1f));
        }
        statusLabel.setText(stateTag);
    }

    /**
     * Displays a temporary alert banner across the upper screen.
     *
     * @param message
     *            alert message text
     * @param durationSeconds
     *            how long the banner remains visible
     * @param warning
     *            true for warning crimson-pink accent, false for gold informational accent
     */
    public void showAlert(String message, float durationSeconds, boolean warning) {
        if (!isEnabled() || alertPanel == null) {
            return;
        }
        alertLabel.setText(message);
        alertLabel.setColor(warning ? ALERT_WARN : PROMPT_COLOR);
        alertTimer = durationSeconds;
        if (alertPanel.getParent() == null) {
            simpleApp.getGuiNode().attachChild(alertPanel);
        }
        centerHorizontally(alertPanel, getApplication().getCamera().getHeight() - 82f);
    }

    /**
     * Attaches persistent HUD elements to the GUI node.
     */
    private void attachHudPanels() {
        if (simpleApp == null) {
            return;
        }
        simpleApp.getGuiNode().attachChild(statsPanel);
        simpleApp.getGuiNode().attachChild(reticleLabel);
        simpleApp.getGuiNode().attachChild(statusPanel);
    }

    /**
     * Removes all HUD elements from the GUI node.
     */
    private void detachHudPanels() {
        if (statsPanel != null) {
            statsPanel.removeFromParent();
        }
        if (spiritPanel != null) {
            spiritPanel.removeFromParent();
        }
        if (alertPanel != null) {
            alertPanel.removeFromParent();
        }
        if (promptPanel != null) {
            promptPanel.removeFromParent();
        }
        if (reticleLabel != null) {
            reticleLabel.removeFromParent();
        }
        if (statusPanel != null) {
            statusPanel.removeFromParent();
        }
        alertTimer = 0f;
    }

    /**
     * Positions HUD containers cleanly for the current viewport size.
     */
    private void layoutHud() {
        Camera cam = getApplication().getCamera();
        int width = cam.getWidth();
        int height = cam.getHeight();
        lastWidth = width;
        lastHeight = height;

        statsPanel.setLocalTranslation(18f, height - 18f, 1f);
        statusPanel.setLocalTranslation(18f, 56f, 1f);

        Vector3f retSize = reticleLabel.getPreferredSize();
        reticleLabel.setLocalTranslation((width - retSize.x) * 0.5f, (height + retSize.y) * 0.5f, 1f);
    }

    /**
     * Centers a Lemur container horizontally at the specified Y top coordinate.
     *
     * @param panel
     *            container to center
     * @param topY
     *            screen Y coordinate of the container's top edge
     */
    private void centerHorizontally(Container panel, float topY) {
        Vector3f pref = panel.getPreferredSize();
        float x = (getApplication().getCamera().getWidth() - pref.x) * 0.5f;
        panel.setLocalTranslation(x, topY, 2f);
    }
}
