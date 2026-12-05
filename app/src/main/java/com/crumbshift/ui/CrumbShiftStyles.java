package com.crumbshift.ui;

import com.jme3.math.ColorRGBA;
import com.simsilica.lemur.GuiGlobals;
import com.simsilica.lemur.Insets3f;
import com.simsilica.lemur.component.QuadBackgroundComponent;
import com.simsilica.lemur.component.TbtQuadBackgroundComponent;
import com.simsilica.lemur.style.Attributes;
import com.simsilica.lemur.style.Styles;

/**
 * Registers the bespoke industrial-horror Lemur UI style ("crumbshift") using 9-slice riveted iron panel
 * frames, bronze-bordered hammered iron button plaques, spectral cyan spirit banners, and a styled Hunger
 * progress bar.
 */
public final class CrumbShiftStyles {

    /**
     * Name of the registered Lemur style set as default at startup.
     */
    public static final String STYLE_NAME = "crumbshift";

    private CrumbShiftStyles() {
    }

    /**
     * Registers all Jaime's Horror Lemur selectors and makes {@link #STYLE_NAME} the default style.
     */
    public static void register() {
        Styles styles = GuiGlobals.getInstance().getStyles();

        ColorRGBA warmAmber = new ColorRGBA(0.98f, 0.76f, 0.36f, 1.0f);
        ColorRGBA parchment = new ColorRGBA(0.93f, 0.90f, 0.83f, 1.0f);
        ColorRGBA mutedSteel = new ColorRGBA(0.76f, 0.80f, 0.84f, 1.0f);

        // Main menu, pause, options, and end-screen riveted iron panel frame (256x256 9-slice).
        TbtQuadBackgroundComponent ironPanel = TbtQuadBackgroundComponent
                .create("Textures/UI/panel_frame.png", 0.65f, 48, 48, 208, 208, 0.02f, false);
        ironPanel.setMargin(14f, 12f);

        Attributes containerAttrs = styles.getSelector("container", STYLE_NAME);
        containerAttrs.set("background", ironPanel);
        containerAttrs.set("insets", new Insets3f(26f, 34f, 26f, 34f));

        // Compact translucent rusted-iron border frame for HUD readouts (128x128 9-slice).
        TbtQuadBackgroundComponent hudPanel = TbtQuadBackgroundComponent.create("Textures/UI/hud_frame.png",
                0.85f, 16, 16, 112, 112, 0.02f, false);
        hudPanel.setMargin(8f, 6f);

        Attributes hudAttrs = styles.getSelector("hudPanel", STYLE_NAME);
        hudAttrs.set("background", hudPanel);
        hudAttrs.set("insets", new Insets3f(10f, 14f, 10f, 14f));

        // Spectral cyan-tinted iron frame for the Fickle Spirit monster-direction banner.
        TbtQuadBackgroundComponent spiritBg = hudPanel.clone();
        spiritBg.setColor(new ColorRGBA(0.55f, 0.92f, 1.0f, 0.95f));
        Attributes spiritAttrs = styles.getSelector("spiritBanner", STYLE_NAME);
        spiritAttrs.set("background", spiritBg);
        spiritAttrs.set("insets", new Insets3f(9f, 16f, 9f, 16f));

        // Bronze-tinted plaque for contextual [E] interaction prompts.
        TbtQuadBackgroundComponent promptBg = TbtQuadBackgroundComponent
                .create("Textures/UI/button_normal.png", 0.55f, 42, 22, 342, 74, 0.02f, false);
        promptBg.setMargin(10f, 6f);
        Attributes promptAttrs = styles.getSelector("promptBanner", STYLE_NAME);
        promptAttrs.set("background", promptBg);
        promptAttrs.set("insets", new Insets3f(8f, 18f, 8f, 18f));

        // Typography hierarchy.
        Attributes labelAttrs = styles.getSelector("label", STYLE_NAME);
        labelAttrs.set("color", parchment);
        labelAttrs.set("fontSize", 16f);

        Attributes titleAttrs = styles.getSelector("title", STYLE_NAME);
        titleAttrs.set("color", warmAmber);
        titleAttrs.set("fontSize", 32f);
        titleAttrs.set("insets", new Insets3f(4f, 6f, 10f, 6f));

        Attributes subtitleAttrs = styles.getSelector("subtitle", STYLE_NAME);
        subtitleAttrs.set("color", mutedSteel);
        subtitleAttrs.set("fontSize", 15f);
        subtitleAttrs.set("insets", new Insets3f(0f, 6f, 14f, 6f));

        // Hammered iron & bronze corner-riveted button plaques (384x96 9-slice).
        TbtQuadBackgroundComponent btnNormal = TbtQuadBackgroundComponent
                .create("Textures/UI/button_normal.png", 0.62f, 42, 22, 342, 74, 0.02f, false);
        btnNormal.setMargin(14f, 8f);
        TbtQuadBackgroundComponent btnHover = TbtQuadBackgroundComponent
                .create("Textures/UI/button_hover.png", 0.62f, 42, 22, 342, 74, 0.02f, false);
        btnHover.setMargin(14f, 8f);

        Attributes buttonAttrs = styles.getSelector("button", STYLE_NAME);
        buttonAttrs.set("background", btnNormal);
        buttonAttrs.set("color", parchment);
        buttonAttrs.set("focusColor", warmAmber);
        buttonAttrs.set("highlightColor", warmAmber);
        buttonAttrs.set("fontSize", 18f);
        buttonAttrs.set("insets", new Insets3f(6f, 14f, 6f, 14f));

        Attributes pressedAttrs = styles.getSelector("button", "down", STYLE_NAME);
        pressedAttrs.set("background", btnHover);

        // Styled industrial Hunger progress bar.
        Attributes barContainer = styles.getSelector("progress", "container", STYLE_NAME);
        barContainer.set("background",
                new QuadBackgroundComponent(new ColorRGBA(0.08f, 0.09f, 0.11f, 0.92f)));
        barContainer.set("insets", new Insets3f(2f, 2f, 2f, 2f));

        Attributes barValue = styles.getSelector("progress", "value", STYLE_NAME);
        barValue.set("background", new QuadBackgroundComponent(new ColorRGBA(0.92f, 0.64f, 0.22f, 0.96f)));

        Attributes barLabel = styles.getSelector("progress", "label", STYLE_NAME);
        barLabel.set("color", new ColorRGBA(0.98f, 0.96f, 0.90f, 1.0f));
        barLabel.set("fontSize", 14f);

        styles.setDefaultStyle(STYLE_NAME);
    }
}
