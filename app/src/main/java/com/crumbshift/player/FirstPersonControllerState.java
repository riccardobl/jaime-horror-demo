package com.crumbshift.player;

import com.crumbshift.GraphicsSettings;
import com.crumbshift.audio.AudioManagerState;
import com.crumbshift.world.FactoryMap;
import com.crumbshift.world.FactoryWorldState;
import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.collision.shapes.CapsuleCollisionShape;
import com.jme3.bullet.control.CharacterControl;
import com.jme3.input.InputManager;
import com.jme3.input.Joystick;
import com.jme3.input.JoystickAxis;
import com.jme3.input.JoystickButton;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.light.SpotLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;

/**
 * First-person player controller with JBullet capsule wall collision, mouse and gamepad look, handheld
 * flashlight, stealth locker hiding, spectral trap snare slow, and interaction queries.
 */
public final class FirstPersonControllerState extends BaseAppState implements ActionListener, AnalogListener {

    /**
     * Kind of interactive object currently targeted by the player.
     */
    public enum InteractionType {
        NONE, LOCKER_ENTER, LOCKER_EXIT, BISCUIT, SUMMON_CIRCLE, BREAKER, EXIT_GATE
    }

    /**
     * Snapshot of the closest actionable world interaction within reach.
     */
    public static final class InteractionTarget {
        private InteractionType type = InteractionType.NONE;
        private String prompt = "";
        private FactoryWorldState.LockerProp locker;
        private FactoryWorldState.BiscuitProp biscuit;
        private FactoryWorldState.CircleProp circle;
        private FactoryWorldState.BreakerProp breaker;

        /**
         * Returns the interaction category.
         *
         * @return interaction type
         */
        public InteractionType getType() {
            return type;
        }

        /**
         * Returns the HUD prompt string for this interaction.
         *
         * @return prompt text
         */
        public String getPrompt() {
            return prompt;
        }

        /**
         * Returns the targeted locker, if applicable.
         *
         * @return locker prop or null
         */
        public FactoryWorldState.LockerProp getLocker() {
            return locker;
        }

        /**
         * Returns the targeted biscuit, if applicable.
         *
         * @return biscuit prop or null
         */
        public FactoryWorldState.BiscuitProp getBiscuit() {
            return biscuit;
        }

        /**
         * Returns the targeted summoning circle, if applicable.
         *
         * @return circle prop or null
         */
        public FactoryWorldState.CircleProp getCircle() {
            return circle;
        }

        /**
         * Returns the targeted power breaker, if applicable.
         *
         * @return breaker prop or null
         */
        public FactoryWorldState.BreakerProp getBreaker() {
            return breaker;
        }

        /**
         * Clears the reusable target fields before re-evaluating proximity.
         */
        void clear() {
            type = InteractionType.NONE;
            prompt = "";
            locker = null;
            biscuit = null;
            circle = null;
            breaker = null;
        }
    }

    /**
     * Callback notified when the player presses the Interact key on a valid target.
     */
    public interface InteractionHandler {

        /**
         * Handles the confirmed interaction on the render thread.
         *
         * @param target
         *            active target selected by the player
         */
        void onInteract(InteractionTarget target);
    }

    private static final String ACT_FORWARD = "CrumbMoveForward";
    private static final String ACT_BACKWARD = "CrumbMoveBackward";
    private static final String ACT_LEFT = "CrumbMoveLeft";
    private static final String ACT_RIGHT = "CrumbMoveRight";
    private static final String ACT_SPRINT = "CrumbSprint";
    private static final String ACT_INTERACT = "CrumbInteract";
    private static final String ACT_FLASHLIGHT = "CrumbFlashlight";
    private static final String ACT_LOOK_LEFT = "CrumbLookLeft";
    private static final String ACT_LOOK_RIGHT = "CrumbLookRight";
    private static final String ACT_LOOK_UP = "CrumbLookUp";
    private static final String ACT_LOOK_DOWN = "CrumbLookDown";

    private static final float CAPSULE_RADIUS = 0.42f;
    private static final float CAPSULE_HEIGHT = 1.05f;
    private static final float EYE_OFFSET_Y = 0.62f;
    private static final float WALK_SPEED = 0.088f;
    private static final float SPRINT_SPEED = 0.145f;
    private static final float SNARE_SPEED_FACTOR = 0.14f;
    private static final float INTERACT_REACH = 3.25f;

    private final FactoryMap map;
    private final GraphicsSettings graphicsSettings;
    private final InteractionHandler interactionHandler;
    private final InteractionTarget currentTarget = new InteractionTarget();

    private final Vector3f walkDirection = new Vector3f();
    private final Vector3f normalizedMoveDir = new Vector3f();
    private final Vector3f camForward = new Vector3f();
    private final Vector3f camLeft = new Vector3f();
    private final Vector3f eyePosition = new Vector3f();
    private final Quaternion lookRotation = new Quaternion();
    private final ColdAtmosphereEffects coldEffects = new ColdAtmosphereEffects();

    private CharacterControl characterControl;
    private SpotLight flashlight;
    private SimpleApplication simpleApp;

    private boolean moveForward = false;
    private boolean moveBackward = false;
    private boolean moveLeft = false;
    private boolean moveRight = false;
    private boolean sprintHeld = false;
    private boolean flashlightOn = true;
    private boolean hidingInLocker = false;
    private FactoryWorldState.LockerProp activeLocker;
    private float yaw = FastMath.PI;
    private float pitch = 0f;
    private float headBobTimer = 0f;
    private float footstepTimer = 0f;
    private float propBumpCooldown = 0f;
    private float snareRemaining = 0f;
    private boolean sprintingThisFrame = false;
    private boolean controlsActive = false;

    /**
     * Creates the first-person player controller.
     *
     * @param map
     *            factory map providing start coordinates
     * @param graphicsSettings
     *            user settings providing mouse sensitivity
     * @param interactionHandler
     *            handler invoked when pressing Interact on a world object
     */
    public FirstPersonControllerState(FactoryMap map, GraphicsSettings graphicsSettings,
            InteractionHandler interactionHandler) {
        this.map = map;
        this.graphicsSettings = graphicsSettings;
        this.interactionHandler = interactionHandler;
    }

    @Override
    protected void initialize(Application app) {
        this.simpleApp = (SimpleApplication) app;

        // Configure camera perspective for 90 deg horizontal FOV and wall-safe near plane.
        configureCameraFrustum(app.getCamera());

        // Create JBullet capsule collider sized so the camera near-plane corners stay inside.
        CapsuleCollisionShape capsule = new CapsuleCollisionShape(CAPSULE_RADIUS, CAPSULE_HEIGHT, 1);
        characterControl = new CharacterControl(capsule, 0.3f);
        characterControl.setGravity(26f);
        characterControl.setFallSpeed(24f);
        characterControl.setJumpSpeed(0f);

        BulletAppState bulletState = getState(BulletAppState.class);
        if (bulletState != null) {
            bulletState.getPhysicsSpace().add(characterControl);
        }

        // Attach handheld warm-white flashlight spot light to rootNode.
        flashlight = new SpotLight();
        flashlight.setSpotRange(34.0f);
        flashlight.setSpotInnerAngle(11f * FastMath.DEG_TO_RAD);
        flashlight.setSpotOuterAngle(30f * FastMath.DEG_TO_RAD);
        flashlight.setColor(new ColorRGBA(7.8f, 7.0f, 5.6f, 1f));
        simpleApp.getRootNode().addLight(flashlight);

        // Initialize cold-breath vapor puffs and fading floor footprints.
        coldEffects.initialize(app.getAssetManager(), simpleApp.getRootNode());

        registerInputs(app.getInputManager());
        resetPlayer();
    }

    @Override
    protected void cleanup(Application app) {
        unregisterInputs(app.getInputManager());
        coldEffects.cleanup();
        BulletAppState bulletState = getState(BulletAppState.class);
        if (bulletState != null && bulletState.getPhysicsSpace() != null && characterControl != null) {
            bulletState.getPhysicsSpace().remove(characterControl);
        }
        if (flashlight != null) {
            simpleApp.getRootNode().removeLight(flashlight);
            flashlight = null;
        }
        app.getInputManager().setCursorVisible(true);
    }

    @Override
    protected void onEnable() {
        controlsActive = true;
        clearInputs();
        getApplication().getInputManager().setCursorVisible(false);
    }

    @Override
    protected void onDisable() {
        controlsActive = false;
        clearInputs();
        getApplication().getInputManager().setCursorVisible(true);
    }

    /**
     * Resets player position, look angle, flashlight, locker state, cold effects, and snare timers for a new
     * run.
     */
    public void resetPlayer() {
        clearInputs();
        hidingInLocker = false;
        activeLocker = null;
        snareRemaining = 0f;
        headBobTimer = 0f;
        footstepTimer = 0f;
        propBumpCooldown = 0f;
        flashlightOn = true;
        coldEffects.reset();
        // Start facing east (+X) down the loading dock toward the welcome biscuit, steel locker, and exit
        // gate.
        yaw = FastMath.HALF_PI;
        pitch = -0.06f;

        Vector3f start = map.getPlayerStartWorld();
        if (characterControl != null) {
            characterControl.setEnabled(true);
            characterControl.setWalkDirection(Vector3f.ZERO);
            characterControl.setPhysicsLocation(new Vector3f(start.x, 1.05f, start.z));
        }
        updateCameraAndFlashlight(0f);
    }

    /**
     * Clears all held directional and sprint flags (used on focus loss or pausing).
     */
    public void clearInputs() {
        moveForward = false;
        moveBackward = false;
        moveLeft = false;
        moveRight = false;
        sprintHeld = false;
        sprintingThisFrame = false;
        if (characterControl != null) {
            characterControl.setWalkDirection(Vector3f.ZERO);
        }
    }

    /**
     * Steps the player inside the specified metal locker, disabling capsule movement and dimming the
     * flashlight.
     *
     * @param locker
     *            locker to hide inside
     */
    public void enterLocker(FactoryWorldState.LockerProp locker) {
        hidingInLocker = true;
        activeLocker = locker;
        clearInputs();
        if (characterControl != null) {
            characterControl.setEnabled(false);
        }
        // Face outward through the locker vent slats.
        yaw = locker.getFacingYaw();
        pitch = 0f;
        flashlightOn = false;
        AudioManagerState audio = getState(AudioManagerState.class);
        if (audio != null) {
            audio.playLockerDoor();
        }
    }

    /**
     * Steps the player back out of the active locker into the corridor.
     */
    public void exitLocker() {
        if (!hidingInLocker || activeLocker == null) {
            return;
        }
        Vector3f exit = activeLocker.getExitPosition();
        hidingInLocker = false;
        activeLocker = null;
        if (characterControl != null) {
            characterControl.setPhysicsLocation(new Vector3f(exit.x, 1.05f, exit.z));
            characterControl.setEnabled(true);
            characterControl.setWalkDirection(Vector3f.ZERO);
        }
        AudioManagerState audio = getState(AudioManagerState.class);
        if (audio != null) {
            audio.playLockerDoor();
        }
    }

    /**
     * Carries the player instantly to a safe factory location during a spectral emergency rescue.
     *
     * @param worldX
     *            safe destination world X
     * @param worldZ
     *            safe destination world Z
     */
    public void rescueTeleportTo(float worldX, float worldZ) {
        hidingInLocker = false;
        activeLocker = null;
        snareRemaining = 0f;
        if (characterControl != null) {
            characterControl.setEnabled(true);
            characterControl.setWalkDirection(Vector3f.ZERO);
            characterControl.setPhysicsLocation(new Vector3f(worldX, 1.05f, worldZ));
        }
        updateCameraAndFlashlight(0f);
    }

    /**
     * Applies a spectral trap snare slow for the specified duration.
     *
     * @param seconds
     *            snare duration in seconds
     */
    public void applySnare(float seconds) {
        snareRemaining = Math.max(snareRemaining, seconds);
    }

    /**
     * Returns true while the player is slowed by a ghost's spectral trap.
     *
     * @return true when snared
     */
    public boolean isSnared() {
        return snareRemaining > 0f;
    }

    /**
     * Returns remaining snare seconds.
     *
     * @return snare seconds remaining
     */
    public float getSnareRemaining() {
        return snareRemaining;
    }

    /**
     * Returns whether the player is currently hidden inside a locker.
     *
     * @return true if hiding
     */
    public boolean isHidingInLocker() {
        return hidingInLocker;
    }

    /**
     * Returns whether the handheld flashlight is currently illuminated.
     *
     * @return true when flashlight is on
     */
    public boolean isFlashlightOn() {
        return flashlightOn && !hidingInLocker;
    }

    /**
     * Returns whether the player actively sprinted on the latest frame.
     *
     * @return true if sprinting
     */
    public boolean isSprinting() {
        return sprintingThisFrame;
    }

    /**
     * Returns the player's current world position (either physics location or locker interior).
     *
     * @param store
     *            destination vector, or null to allocate
     * @return player world position
     */
    public Vector3f getPlayerPosition(Vector3f store) {
        Vector3f target = (store != null) ? store : new Vector3f();
        if (hidingInLocker && activeLocker != null) {
            return target.set(activeLocker.getInsidePosition());
        }
        if (characterControl != null) {
            return target.set(characterControl.getPhysicsLocation());
        }
        return target.set(map.getPlayerStartWorld());
    }

    /**
     * Returns the player's horizontal forward look vector.
     *
     * @param store
     *            destination vector, or null to allocate
     * @return horizontal forward unit vector
     */
    public Vector3f getHorizontalForward(Vector3f store) {
        Vector3f target = (store != null) ? store : new Vector3f();
        return target.set(FastMath.sin(yaw), 0f, FastMath.cos(yaw)).normalizeLocal();
    }

    /**
     * Returns the closest valid interaction currently within reach.
     *
     * @return reusable interaction target descriptor
     */
    public InteractionTarget getCurrentTarget() {
        return currentTarget;
    }

    @Override
    public void update(float tpf) {
        if (!controlsActive) {
            return;
        }

        if (snareRemaining > 0f) {
            snareRemaining = Math.max(0f, snareRemaining - tpf);
        }
        if (propBumpCooldown > 0f) {
            propBumpCooldown = Math.max(0f, propBumpCooldown - tpf);
        }

        AudioManagerState audio = getState(AudioManagerState.class);

        // Update physical walking motion when not hidden inside a locker.
        sprintingThisFrame = false;
        if (!hidingInLocker && characterControl != null) {
            camForward.set(FastMath.sin(yaw), 0f, FastMath.cos(yaw)).normalizeLocal();
            camLeft.set(camForward.z, 0f, -camForward.x);
            walkDirection.set(0f, 0f, 0f);
            if (moveForward) {
                walkDirection.addLocal(camForward);
            }
            if (moveBackward) {
                walkDirection.subtractLocal(camForward);
            }
            if (moveLeft) {
                walkDirection.addLocal(camLeft);
            }
            if (moveRight) {
                walkDirection.subtractLocal(camLeft);
            }

            boolean moving = walkDirection.lengthSquared() > 0.001f;
            if (moving) {
                walkDirection.normalizeLocal();
                normalizedMoveDir.set(walkDirection);
                boolean canSprint = sprintHeld && snareRemaining <= 0f;
                sprintingThisFrame = canSprint;
                float speed = canSprint ? SPRINT_SPEED : WALK_SPEED;
                if (snareRemaining > 0f) {
                    speed *= SNARE_SPEED_FACTOR;
                }
                walkDirection.multLocal(speed);
                headBobTimer += tpf * (canSprint ? 12.5f : 8.0f);

                // Push any movable physics barrels, crates, or tins in the player's path.
                FactoryWorldState world = getState(FactoryWorldState.class);
                if (world != null && world.pushNearbyDynamicProps(characterControl.getPhysicsLocation(),
                        normalizedMoveDir, canSprint) && propBumpCooldown <= 0f) {
                    propBumpCooldown = 0.45f;
                    if (audio != null) {
                        audio.playPropBump();
                    }
                    com.crumbshift.ai.MonsterState monster = getState(com.crumbshift.ai.MonsterState.class);
                    if (monster != null) {
                        Vector3f pos = characterControl.getPhysicsLocation();
                        monster.hearNoise(pos.x, pos.z, canSprint ? 15.0f : 9.0f);
                    }
                }

                // Trigger rhythmic footstep audio and stamp temporary fading boot footprints.
                footstepTimer -= tpf;
                if (footstepTimer <= 0f) {
                    footstepTimer = canSprint ? 0.34f : 0.50f;
                    coldEffects.stampFootprint(characterControl.getPhysicsLocation(), normalizedMoveDir.x,
                            normalizedMoveDir.z);
                    if (audio != null) {
                        audio.playFootstep();
                    }
                }
            } else {
                footstepTimer = 0.08f;
            }
            characterControl.setWalkDirection(walkDirection);
        }

        updateCameraAndFlashlight(tpf);
        coldEffects.update(tpf, getApplication().getCamera(), sprintingThisFrame, hidingInLocker, audio);
        updateInteractionTarget();
    }

    /**
     * Configures perspective vertical FOV from the viewport aspect ratio to deliver ~90° horizontal FOV.
     *
     * @param cam
     *            gameplay camera
     */
    private static void configureCameraFrustum(Camera cam) {
        float aspect = (float) cam.getWidth() / (float) Math.max(1, cam.getHeight());
        float halfHorizontalRad = FastMath.DEG_TO_RAD * 45.0f;
        float verticalFovDeg = 2.0f * FastMath.RAD_TO_DEG
                * FastMath.atan(FastMath.tan(halfHorizontalRad) / aspect);
        // Near plane of 0.12m stays well inside the 0.42m capsule radius at every pitch and corner angle.
        cam.setFrustumPerspective(verticalFovDeg, aspect, 0.12f, 95.0f);
    }

    /**
     * Synchronizes camera eye transform, audio listener, and flashlight spotlight beam.
     *
     * @param tpf
     *            elapsed frame seconds
     */
    private void updateCameraAndFlashlight(float tpf) {
        Camera cam = getApplication().getCamera();
        lookRotation.fromAngles(pitch, yaw, 0f);
        cam.setRotation(lookRotation);

        if (hidingInLocker && activeLocker != null) {
            eyePosition.set(activeLocker.getInsidePosition());
        } else if (characterControl != null) {
            Vector3f phys = characterControl.getPhysicsLocation();
            float bob = FastMath.sin(headBobTimer) * (sprintingThisFrame ? 0.045f : 0.024f);
            eyePosition.set(phys.x, phys.y + EYE_OFFSET_Y + bob, phys.z);
        }
        cam.setLocation(eyePosition);

        // Keep OpenAL 3D audio listener aligned with the player's ears.
        getApplication().getListener().setLocation(eyePosition);
        getApplication().getListener().setRotation(lookRotation);

        if (flashlight != null) {
            if (isFlashlightOn()) {
                flashlight.setPosition(eyePosition);
                flashlight.setDirection(cam.getDirection());
                flashlight.setSpotRange(34.0f);
                flashlight.setColor(new ColorRGBA(7.8f, 7.0f, 5.6f, 1f));
            } else {
                flashlight.setColor(ColorRGBA.BlackNoAlpha);
            }
        }
    }

    /**
     * Finds the nearest interactable prop within reach and populates {@code currentTarget}.
     */
    private void updateInteractionTarget() {
        currentTarget.clear();
        if (hidingInLocker) {
            currentTarget.type = InteractionType.LOCKER_EXIT;
            currentTarget.locker = activeLocker;
            currentTarget.prompt = "[E] Exit Locker";
            return;
        }

        FactoryWorldState world = getState(FactoryWorldState.class);
        if (world == null) {
            return;
        }

        Vector3f playerPos = getPlayerPosition(null);
        float bestScore = Float.MAX_VALUE;

        // Evaluate exit gate.
        Vector3f gatePos = world.getExitGateWorldPos();
        float gateDist = horizontalDistance(playerPos, gatePos);
        if (gateDist <= INTERACT_REACH + 0.5f && gateDist < bestScore) {
            bestScore = gateDist;
            currentTarget.type = InteractionType.EXIT_GATE;
            currentTarget.prompt = world
                    .isExitGateUnlocked() ? "[E] Escape the Factory!"
                                          : "Exit Gate Locked - Activate all 3 Power Breakers";
        }

        // Evaluate available biscuits.
        for (FactoryWorldState.BiscuitProp biscuit : world.getBiscuits()) {
            if (!biscuit.isAvailable()) {
                continue;
            }
            float d = horizontalDistance(playerPos, biscuit.getWorldPosition());
            if (d <= INTERACT_REACH && d < bestScore) {
                bestScore = d;
                currentTarget.clear();
                currentTarget.type = InteractionType.BISCUIT;
                currentTarget.biscuit = biscuit;
                currentTarget.prompt = "[E] Eat Biscuit (+35% Hunger)";
            }
        }

        // Evaluate power breakers.
        for (FactoryWorldState.BreakerProp breaker : world.getBreakers()) {
            if (breaker.isPulled()) {
                continue;
            }
            float d = horizontalDistance(playerPos, breaker.getWorldPosition());
            if (d <= INTERACT_REACH && d < bestScore) {
                bestScore = d;
                currentTarget.clear();
                currentTarget.type = InteractionType.BREAKER;
                currentTarget.breaker = breaker;
                currentTarget.prompt = "[E] Pull Power Breaker";
            }
        }

        // Evaluate summoning circles.
        for (FactoryWorldState.CircleProp circle : world.getCircles()) {
            float d = horizontalDistance(playerPos, circle.getWorldPosition());
            if (d <= INTERACT_REACH + 0.3f && d < bestScore) {
                bestScore = d;
                currentTarget.clear();
                currentTarget.type = InteractionType.SUMMON_CIRCLE;
                currentTarget.circle = circle;
                currentTarget.prompt = circle.isReady() ? "[E] Summon Fickle Spirit" : "Circle Recharging ("
                        + Math.round(circle.getCooldown()) + "s)";
            }
        }

        // Evaluate hiding lockers.
        for (FactoryWorldState.LockerProp locker : world.getLockers()) {
            float d = horizontalDistance(playerPos, locker.getWorldPosition());
            if (d <= INTERACT_REACH && d < bestScore) {
                bestScore = d;
                currentTarget.clear();
                currentTarget.type = InteractionType.LOCKER_ENTER;
                currentTarget.locker = locker;
                currentTarget.prompt = "[E] Hide Inside Locker";
            }
        }
    }

    /**
     * Computes planar XZ distance between two world points.
     *
     * @param a
     *            first point
     * @param b
     *            second point
     * @return distance in meters on XZ plane
     */
    private static float horizontalDistance(Vector3f a, Vector3f b) {
        return (float) Math.hypot(a.x - b.x, a.z - b.z);
    }

    /**
     * Registers keyboard, mouse, and connected gamepad bindings for first-person control.
     *
     * @param inputManager
     *            engine input manager
     */
    private void registerInputs(InputManager inputManager) {
        inputManager.addMapping(ACT_FORWARD, new KeyTrigger(KeyInput.KEY_W), new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping(ACT_BACKWARD, new KeyTrigger(KeyInput.KEY_S),
                new KeyTrigger(KeyInput.KEY_DOWN));
        inputManager.addMapping(ACT_LEFT, new KeyTrigger(KeyInput.KEY_A), new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping(ACT_RIGHT, new KeyTrigger(KeyInput.KEY_D),
                new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping(ACT_SPRINT, new KeyTrigger(KeyInput.KEY_LSHIFT),
                new KeyTrigger(KeyInput.KEY_RSHIFT));
        inputManager.addMapping(ACT_INTERACT, new KeyTrigger(KeyInput.KEY_E));
        inputManager.addMapping(ACT_FLASHLIGHT, new KeyTrigger(KeyInput.KEY_F));

        inputManager.addMapping(ACT_LOOK_LEFT, new MouseAxisTrigger(MouseInput.AXIS_X, true));
        inputManager.addMapping(ACT_LOOK_RIGHT, new MouseAxisTrigger(MouseInput.AXIS_X, false));
        inputManager.addMapping(ACT_LOOK_UP, new MouseAxisTrigger(MouseInput.AXIS_Y, false));
        inputManager.addMapping(ACT_LOOK_DOWN, new MouseAxisTrigger(MouseInput.AXIS_Y, true));

        // Bind physical gamepads if connected.
        Joystick[] joysticks = inputManager.getJoysticks();
        if (joysticks != null && joysticks.length > 0) {
            Joystick pad = joysticks[0];
            JoystickAxis xAxis = pad.getXAxis();
            JoystickAxis yAxis = pad.getYAxis();
            if (xAxis != null) {
                xAxis.assignAxis(ACT_RIGHT, ACT_LEFT);
            }
            if (yAxis != null) {
                yAxis.assignAxis(ACT_BACKWARD, ACT_FORWARD);
            }
            JoystickButton btnA = pad.getButton(JoystickButton.BUTTON_0);
            if (btnA != null) {
                btnA.assignButton(ACT_INTERACT);
            }
            JoystickButton btnB = pad.getButton(JoystickButton.BUTTON_1);
            if (btnB != null) {
                btnB.assignButton(ACT_FLASHLIGHT);
            }
        }

        inputManager.addListener(this, ACT_FORWARD, ACT_BACKWARD, ACT_LEFT, ACT_RIGHT, ACT_SPRINT,
                ACT_INTERACT, ACT_FLASHLIGHT, ACT_LOOK_LEFT, ACT_LOOK_RIGHT, ACT_LOOK_UP, ACT_LOOK_DOWN);
    }

    /**
     * Removes all input mappings and listeners owned by this state.
     *
     * @param inputManager
     *            engine input manager
     */
    private void unregisterInputs(InputManager inputManager) {
        inputManager.removeListener(this);
        String[] mappings = { ACT_FORWARD, ACT_BACKWARD, ACT_LEFT, ACT_RIGHT, ACT_SPRINT, ACT_INTERACT,
                ACT_FLASHLIGHT, ACT_LOOK_LEFT, ACT_LOOK_RIGHT, ACT_LOOK_UP, ACT_LOOK_DOWN };
        for (String mapping : mappings) {
            if (inputManager.hasMapping(mapping)) {
                inputManager.deleteMapping(mapping);
            }
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
        if (!controlsActive) {
            return;
        }
        if (ACT_FORWARD.equals(name)) {
            moveForward = isPressed;
        } else if (ACT_BACKWARD.equals(name)) {
            moveBackward = isPressed;
        } else if (ACT_LEFT.equals(name)) {
            moveLeft = isPressed;
        } else if (ACT_RIGHT.equals(name)) {
            moveRight = isPressed;
        } else if (ACT_SPRINT.equals(name)) {
            sprintHeld = isPressed;
        } else if (ACT_FLASHLIGHT.equals(name) && isPressed && !hidingInLocker) {
            flashlightOn = !flashlightOn;
            AudioManagerState audio = getState(AudioManagerState.class);
            if (audio != null) {
                audio.playFlashlightClick();
            }
        } else if (ACT_INTERACT.equals(name) && isPressed) {
            if (currentTarget.getType() != InteractionType.NONE && interactionHandler != null) {
                interactionHandler.onInteract(currentTarget);
            }
        }
    }

    @Override
    public void onAnalog(String name, float value, float tpf) {
        if (!controlsActive) {
            return;
        }
        float sens = 2.1f * graphicsSettings.getMouseSensitivity();
        if (ACT_LOOK_LEFT.equals(name)) {
            yaw += value * sens;
        } else if (ACT_LOOK_RIGHT.equals(name)) {
            yaw -= value * sens;
        } else if (ACT_LOOK_UP.equals(name)) {
            pitch = FastMath.clamp(pitch - value * sens, -1.25f, 1.25f);
        } else if (ACT_LOOK_DOWN.equals(name)) {
            pitch = FastMath.clamp(pitch + value * sens, -1.25f, 1.25f);
        }

        // Constrain horizontal look angle slightly while peering out of a locker.
        if (hidingInLocker && activeLocker != null) {
            float baseYaw = activeLocker.getFacingYaw();
            float delta = wrapAngle(yaw - baseYaw);
            yaw = baseYaw + FastMath.clamp(delta, -0.75f, 0.75f);
            pitch = FastMath.clamp(pitch, -0.45f, 0.45f);
        }
    }

    /**
     * Wraps an angle in radians into the range [-PI, PI].
     *
     * @param angle
     *            angle in radians
     * @return wrapped angle
     */
    private static float wrapAngle(float angle) {
        float wrapped = angle;
        while (wrapped > FastMath.PI) {
            wrapped -= FastMath.TWO_PI;
        }
        while (wrapped < -FastMath.PI) {
            wrapped += FastMath.TWO_PI;
        }
        return wrapped;
    }
}
