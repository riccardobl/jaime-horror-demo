package com.crumbshift.world;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.collision.shapes.CompoundCollisionShape;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.environment.EnvironmentProbeControl;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.light.PointLight;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import jme3tools.optimize.GeometryBatchFactory;

/**
 * Builds and manages the 3D PBR dark factory environment, baked environment probe, static physics colliders,
 * lights, and interactive props (lockers, biscuits, mystical summoning circles, power breakers, and exit
 * gate).
 */
public final class FactoryWorldState extends BaseAppState {

    /**
     * Runtime descriptor for a hideable metal locker.
     */
    public static final class LockerProp {
        private final String id;
        private final Vector3f worldPosition;
        private final Vector3f insidePosition;
        private final Vector3f exitPosition;
        private final float facingYaw;

        LockerProp(String id, Vector3f worldPosition, Vector3f insidePosition, Vector3f exitPosition,
                float facingYaw) {
            this.id = id;
            this.worldPosition = worldPosition;
            this.insidePosition = insidePosition;
            this.exitPosition = exitPosition;
            this.facingYaw = facingYaw;
        }

        /**
         * Returns the unique locker identifier.
         *
         * @return locker id
         */
        public String getId() {
            return id;
        }

        /**
         * Returns the locker center position in world space.
         *
         * @return world position
         */
        public Vector3f getWorldPosition() {
            return worldPosition;
        }

        /**
         * Returns the camera eye anchor inside the locker.
         *
         * @return hiding eye world position
         */
        public Vector3f getInsidePosition() {
            return insidePosition;
        }

        /**
         * Returns the safe standing position directly in front of the locker.
         *
         * @return exit standing position
         */
        public Vector3f getExitPosition() {
            return exitPosition;
        }

        /**
         * Returns the yaw angle the locker door faces in radians.
         *
         * @return yaw angle in radians
         */
        public float getFacingYaw() {
            return facingYaw;
        }
    }

    /**
     * Runtime descriptor for an edible biscuit resting on a crate.
     */
    public static final class BiscuitProp {
        private final String id;
        private final Vector3f worldPosition;
        private final Node visualNode;
        private boolean available = true;
        private float respawnTimer = 0f;

        BiscuitProp(String id, Vector3f worldPosition, Node visualNode) {
            this.id = id;
            this.worldPosition = worldPosition;
            this.visualNode = visualNode;
        }

        /**
         * Returns the unique biscuit identifier.
         *
         * @return biscuit id
         */
        public String getId() {
            return id;
        }

        /**
         * Returns the biscuit world position.
         *
         * @return world position
         */
        public Vector3f getWorldPosition() {
            return worldPosition;
        }

        /**
         * Returns whether this biscuit is currently present and edible.
         *
         * @return true if available
         */
        public boolean isAvailable() {
            return available;
        }

        /**
         * Consumes this biscuit and hides its mesh until it slowly replenishes.
         */
        public void consume() {
            available = false;
            respawnTimer = 48.0f;
            visualNode.setCullHint(Spatial.CullHint.Always);
        }

        /**
         * Restores this biscuit immediately (for session restart or respawn).
         */
        public void restore() {
            available = true;
            respawnTimer = 0f;
            visualNode.setCullHint(Spatial.CullHint.Inherit);
        }

        /**
         * Advances respawn countdown when consumed.
         *
         * @param tpf
         *            elapsed seconds
         */
        void update(float tpf) {
            if (!available) {
                respawnTimer -= tpf;
                if (respawnTimer <= 0f) {
                    restore();
                }
            }
        }
    }

    /**
     * Runtime descriptor for a mystical floor summoning circle.
     */
    public static final class CircleProp {
        private final String id;
        private final Vector3f worldPosition;
        private final Spatial decalSpatial;
        private final PointLight glowLight;
        private float cooldown = 0f;

        CircleProp(String id, Vector3f worldPosition, Spatial decalSpatial, PointLight glowLight) {
            this.id = id;
            this.worldPosition = worldPosition;
            this.decalSpatial = decalSpatial;
            this.glowLight = glowLight;
        }

        /**
         * Returns the circle identifier.
         *
         * @return circle id
         */
        public String getId() {
            return id;
        }

        /**
         * Returns the circle center world position.
         *
         * @return world position
         */
        public Vector3f getWorldPosition() {
            return worldPosition;
        }

        /**
         * Returns whether this circle is off cooldown and ready to summon.
         *
         * @return true if ready
         */
        public boolean isReady() {
            return cooldown <= 0f;
        }

        /**
         * Returns remaining cooldown in seconds.
         *
         * @return cooldown seconds
         */
        public float getCooldown() {
            return cooldown;
        }

        /**
         * Starts the recharge cooldown after summoning a spirit.
         *
         * @param seconds
         *            cooldown duration in seconds
         */
        public void startCooldown(float seconds) {
            this.cooldown = seconds;
        }

        /**
         * Resets cooldown immediately for a fresh session.
         */
        public void reset() {
            this.cooldown = 0f;
        }

        /**
         * Rotates the sigil gently and pulses its light according to readiness.
         *
         * @param tpf
         *            elapsed seconds
         * @param time
         *            total animation clock in seconds
         */
        void update(float tpf, float time) {
            if (cooldown > 0f) {
                cooldown = Math.max(0f, cooldown - tpf);
            }
            decalSpatial.rotate(0f, tpf * (isReady() ? 0.35f : 0.08f), 0f);
            float pulse = isReady() ? (0.75f + 0.25f * FastMath.sin(time * 2.4f)) : 0.22f;
            glowLight.setColor(new ColorRGBA(0.22f * pulse, 0.85f * pulse, 0.95f * pulse, 1f));
        }
    }

    /**
     * Runtime descriptor for a wall-mounted power breaker switch.
     */
    public static final class BreakerProp {
        private final String id;
        private final Vector3f worldPosition;
        private final Spatial leverSpatial;
        private final Material bulbMaterial;
        private final PointLight indicatorLight;
        private boolean pulled = false;

        BreakerProp(String id, Vector3f worldPosition, Spatial leverSpatial, Material bulbMaterial,
                PointLight indicatorLight) {
            this.id = id;
            this.worldPosition = worldPosition;
            this.leverSpatial = leverSpatial;
            this.bulbMaterial = bulbMaterial;
            this.indicatorLight = indicatorLight;
        }

        /**
         * Returns the breaker identifier.
         *
         * @return breaker id
         */
        public String getId() {
            return id;
        }

        /**
         * Returns the breaker world position.
         *
         * @return world position
         */
        public Vector3f getWorldPosition() {
            return worldPosition;
        }

        /**
         * Returns whether this breaker has been pulled.
         *
         * @return true if activated
         */
        public boolean isPulled() {
            return pulled;
        }

        /**
         * Flips the breaker switch on and turns its beacon emerald green.
         */
        public void pull() {
            pulled = true;
            leverSpatial.setLocalRotation(new Quaternion().fromAngleAxis(-0.75f, Vector3f.UNIT_X));
            bulbMaterial.setColor("Emissive", new ColorRGBA(0.15f, 3.2f, 0.65f, 1f));
            bulbMaterial.setColor("BaseColor", new ColorRGBA(0.2f, 0.9f, 0.35f, 1f));
            indicatorLight.setColor(new ColorRGBA(0.25f, 1.35f, 0.45f, 1f));
        }

        /**
         * Resets the breaker switch to its unpulled crimson state.
         */
        public void reset() {
            pulled = false;
            leverSpatial.setLocalRotation(new Quaternion().fromAngleAxis(0.65f, Vector3f.UNIT_X));
            bulbMaterial.setColor("Emissive", new ColorRGBA(3.0f, 0.25f, 0.15f, 1f));
            bulbMaterial.setColor("BaseColor", new ColorRGBA(0.85f, 0.15f, 0.12f, 1f));
            indicatorLight.setColor(new ColorRGBA(1.25f, 0.22f, 0.16f, 1f));
        }
    }

    private final FactoryMap map;
    private final Node worldRoot = new Node("FactoryWorldRoot");
    private final List<LockerProp> lockers = new ArrayList<>();
    private final List<BiscuitProp> biscuits = new ArrayList<>();
    private final List<CircleProp> circles = new ArrayList<>();
    private final List<BreakerProp> breakers = new ArrayList<>();
    private final List<FactoryPropsBuilder.DynamicProp> dynamicProps = new ArrayList<>();
    private final Vector3f scratchPropPos = new Vector3f();
    private final Vector3f scratchImpulse = new Vector3f();

    private Node captureRoomNode;
    private EnvironmentProbeControl environmentProbe;
    private boolean probeCleanedUp = false;
    private RigidBodyControl staticPhysicsBody;
    private DirectionalLight keyDirectionalLight;
    private AmbientLight ambientLight;

    private Vector3f exitGateWorldPos = new Vector3f();
    private Spatial leftGateDoor;
    private Spatial rightGateDoor;
    private Material gateStatusMaterial;
    private PointLight gateLight;
    private boolean exitGateUnlocked = false;
    private float animationTime = 0f;

    /**
     * Creates the 3D world state for the supplied factory layout.
     *
     * @param map
     *            grid layout of the factory
     */
    public FactoryWorldState(FactoryMap map) {
        this.map = map;
    }

    @Override
    protected void initialize(Application app) {
        SimpleApplication simpleApp = (SimpleApplication) app;
        AssetManager assetManager = app.getAssetManager();

        // Load PBR material library with generated normal and roughness maps.
        Material wallMat = createPbrMaterial(assetManager, "Textures/concrete_wall_albedo.png",
                "Textures/concrete_wall_normal.png", "Textures/concrete_wall_roughness.png", 0.08f, 0.92f);
        Material floorMat = createPbrMaterial(assetManager, "Textures/factory_floor_albedo.png",
                "Textures/factory_floor_normal.png", "Textures/factory_floor_roughness.png", 0.06f, 0.86f);
        Material ceilingMat = createPbrMaterial(assetManager, "Textures/concrete_wall_albedo.png",
                "Textures/concrete_wall_normal.png", "Textures/concrete_wall_roughness.png", 0.15f, 0.95f);
        ceilingMat.setColor("BaseColor", new ColorRGBA(0.42f, 0.44f, 0.48f, 1f));
        Material steelMat = createPbrMaterial(assetManager, "Textures/rusted_steel_albedo.png",
                "Textures/rusted_steel_normal.png", "Textures/rusted_steel_roughness.png", 0.68f, 0.62f);
        Material crateMat = createPbrMaterial(assetManager, "Textures/wooden_crate_albedo.png",
                "Textures/wooden_crate_normal.png", "Textures/wooden_crate_roughness.png", 0.04f, 0.88f);
        Material hazardMat = createPbrMaterial(assetManager, "Textures/hazard_albedo.png",
                "Textures/hazard_normal.png", "Textures/hazard_roughness.png", 0.22f, 0.72f);
        Material biscuitMat = createPbrMaterial(assetManager, "Textures/biscuit_albedo.png",
                "Textures/biscuit_normal.png", "Textures/biscuit_roughness.png", 0.02f, 0.85f);
        biscuitMat.setColor("Emissive", new ColorRGBA(0.16f, 0.09f, 0.02f, 1f));

        // Build static architecture, industrial shelves, pipes, hazard trim, and colliders in one pass.
        Node staticGeometry = new Node("StaticFactoryGeometry");
        CompoundCollisionShape staticCollision = new CompoundCollisionShape();
        buildArchitecture(staticGeometry, staticCollision, wallMat, floorMat, ceilingMat, steelMat);
        FactoryPropsBuilder.buildFactoryDressing(map, staticGeometry, staticCollision, assetManager, steelMat,
                crateMat, hazardMat);

        // Optimize static concrete/steel architecture and shelves into batched draw calls.
        GeometryBatchFactory.optimize(staticGeometry);
        staticGeometry.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        worldRoot.attachChild(staticGeometry);

        // Attach base lighting and sparse amber industrial sconces.
        ambientLight = new AmbientLight(new ColorRGBA(0.20f, 0.23f, 0.28f, 1f));
        worldRoot.addLight(ambientLight);

        keyDirectionalLight = new DirectionalLight(new Vector3f(-0.35f, -0.88f, -0.32f).normalizeLocal(),
                new ColorRGBA(0.35f, 0.39f, 0.48f, 1f));
        worldRoot.addLight(keyDirectionalLight);

        buildEmergencyLights(assetManager);

        // Populate interactive gameplay props.
        buildLockers(steelMat, staticCollision);
        buildBiscuits(assetManager, crateMat, biscuitMat, staticCollision);
        buildSummoningCircles(assetManager);
        buildBreakers(assetManager, steelMat);
        buildExitGate(assetManager, steelMat);

        // Register static collision body and movable dynamic physics props with Bullet physics.
        staticPhysicsBody = new RigidBodyControl(staticCollision, 0f);
        worldRoot.addControl(staticPhysicsBody);
        BulletAppState bulletState = getState(BulletAppState.class);
        if (bulletState != null) {
            bulletState.getPhysicsSpace().add(staticPhysicsBody);
        }
        FactoryPropsBuilder.buildMovablePhysicsProps(map, worldRoot, bulletState, assetManager, steelMat,
                crateMat, hazardMat, dynamicProps);

        // Set up a temporary lit industrial capture room for GPU-baked PBR environment lighting.
        captureRoomNode = buildProbeCaptureRoom(assetManager);
        worldRoot.attachChild(captureRoomNode);
        environmentProbe = new EnvironmentProbeControl(assetManager, 128);
        environmentProbe.setPosition(new Vector3f(0f, -20f, 0f));
        environmentProbe.tag(captureRoomNode);
        worldRoot.addControl(environmentProbe);
        probeCleanedUp = false;

        simpleApp.getRootNode().attachChild(worldRoot);
    }

    @Override
    protected void cleanup(Application app) {
        BulletAppState bulletState = getState(BulletAppState.class);
        for (int i = 0; i < dynamicProps.size(); i++) {
            dynamicProps.get(i).cleanup(bulletState);
        }
        dynamicProps.clear();
        if (bulletState != null && bulletState.getPhysicsSpace() != null && staticPhysicsBody != null) {
            bulletState.getPhysicsSpace().remove(staticPhysicsBody);
        }
        if (environmentProbe != null) {
            worldRoot.removeControl(environmentProbe);
            environmentProbe = null;
        }
        if (staticPhysicsBody != null) {
            worldRoot.removeControl(staticPhysicsBody);
            staticPhysicsBody = null;
        }
        worldRoot.removeFromParent();
        worldRoot.detachAllChildren();
        lockers.clear();
        biscuits.clear();
        circles.clear();
        breakers.clear();
    }

    @Override
    protected void onEnable() {
        worldRoot.setCullHint(Spatial.CullHint.Inherit);
    }

    @Override
    protected void onDisable() {
        // Keep visible behind pause/menu overlays.
    }

    @Override
    public void update(float tpf) {
        animationTime += tpf;

        // Detach temporary capture room once the GPU environment probe finishes baking.
        if (!probeCleanedUp && environmentProbe != null && environmentProbe.isReady()) {
            if (captureRoomNode != null) {
                captureRoomNode.removeFromParent();
                captureRoomNode = null;
            }
            probeCleanedUp = true;
        }

        // Update biscuit respawn timers and mystical circle glow animations.
        for (int i = 0; i < biscuits.size(); i++) {
            biscuits.get(i).update(tpf);
        }
        for (int i = 0; i < circles.size(); i++) {
            circles.get(i).update(tpf, animationTime);
        }
    }

    /**
     * Resets all interactive world objects (biscuits, breakers, circles, exit gate, and movable physics
     * props) for a new game.
     */
    public void resetInteractiveProps() {
        for (int i = 0; i < biscuits.size(); i++) {
            biscuits.get(i).restore();
        }
        for (int i = 0; i < circles.size(); i++) {
            circles.get(i).reset();
        }
        for (int i = 0; i < breakers.size(); i++) {
            breakers.get(i).reset();
        }
        for (int i = 0; i < dynamicProps.size(); i++) {
            dynamicProps.get(i).reset();
        }
        setExitGateUnlocked(false);
    }

    /**
     * Applies a physical push impulse to any movable barrel, crate, or tin the moving player bumps into.
     *
     * @param playerPos
     *            player world position
     * @param moveDir
     *            normalized horizontal movement direction
     * @param sprinting
     *            true if the player is sprinting into the object
     * @return true if at least one dynamic prop received a push
     */
    public boolean pushNearbyDynamicProps(Vector3f playerPos, Vector3f moveDir, boolean sprinting) {
        boolean pushed = false;
        float pushStrength = sprinting ? 6.2f : 3.6f;
        for (int i = 0; i < dynamicProps.size(); i++) {
            FactoryPropsBuilder.DynamicProp prop = dynamicProps.get(i);
            RigidBodyControl body = prop.getBody();
            body.getPhysicsLocation(scratchPropPos);
            float dx = scratchPropPos.x - playerPos.x;
            float dz = scratchPropPos.z - playerPos.z;
            float distSq = dx * dx + dz * dz;
            float reach = prop.getPushRadius();
            if (distSq < reach * reach && distSq > 0.0001f) {
                float invDist = 1f / FastMath.sqrt(distSq);
                float awayX = dx * invDist;
                float awayZ = dz * invDist;
                // Only shove objects roughly ahead of the player's motion vector.
                float alignment = awayX * moveDir.x + awayZ * moveDir.z;
                if (alignment > 0.1f) {
                    scratchImpulse.set(awayX * pushStrength, 0.55f, awayZ * pushStrength);
                    body.activate();
                    body.setLinearVelocity(scratchImpulse);
                    pushed = true;
                }
            }
        }
        return pushed;
    }

    /**
     * Unlocks or locks the exit gate visually by opening its doors and switching its beacon color.
     *
     * @param unlocked
     *            true to unlock and open the gate
     */
    public void setExitGateUnlocked(boolean unlocked) {
        this.exitGateUnlocked = unlocked;
        if (leftGateDoor == null || rightGateDoor == null || gateStatusMaterial == null
                || gateLight == null) {
            return;
        }
        if (unlocked) {
            leftGateDoor.setLocalTranslation(-1.35f, 1.55f, 0f);
            rightGateDoor.setLocalTranslation(1.35f, 1.55f, 0f);
            gateStatusMaterial.setColor("Emissive", new ColorRGBA(0.25f, 3.8f, 0.75f, 1f));
            gateStatusMaterial.setColor("BaseColor", new ColorRGBA(0.2f, 0.95f, 0.4f, 1f));
            gateLight.setColor(new ColorRGBA(0.35f, 1.8f, 0.65f, 1f));
        } else {
            leftGateDoor.setLocalTranslation(-0.62f, 1.55f, 0f);
            rightGateDoor.setLocalTranslation(0.62f, 1.55f, 0f);
            gateStatusMaterial.setColor("Emissive", new ColorRGBA(3.0f, 0.25f, 0.15f, 1f));
            gateStatusMaterial.setColor("BaseColor", new ColorRGBA(0.9f, 0.18f, 0.12f, 1f));
            gateLight.setColor(new ColorRGBA(1.3f, 0.22f, 0.15f, 1f));
        }
    }

    /**
     * Returns whether the exit gate is currently unlocked.
     *
     * @return true when unlocked
     */
    public boolean isExitGateUnlocked() {
        return exitGateUnlocked;
    }

    /**
     * Returns the primary directional light so shadow processors can attach to it when enabled.
     *
     * @return key directional light
     */
    public DirectionalLight getKeyDirectionalLight() {
        return keyDirectionalLight;
    }

    /**
     * Returns the exit gate world position.
     *
     * @return exit gate world position
     */
    public Vector3f getExitGateWorldPos() {
        return exitGateWorldPos;
    }

    /**
     * Returns all lockers in the factory.
     *
     * @return unmodifiable list of lockers
     */
    public List<LockerProp> getLockers() {
        return Collections.unmodifiableList(lockers);
    }

    /**
     * Returns all biscuit pickups in the factory.
     *
     * @return unmodifiable list of biscuits
     */
    public List<BiscuitProp> getBiscuits() {
        return Collections.unmodifiableList(biscuits);
    }

    /**
     * Returns all summoning circles in the factory.
     *
     * @return unmodifiable list of summoning circles
     */
    public List<CircleProp> getCircles() {
        return Collections.unmodifiableList(circles);
    }

    /**
     * Returns all power breakers in the factory.
     *
     * @return unmodifiable list of breakers
     */
    public List<BreakerProp> getBreakers() {
        return Collections.unmodifiableList(breakers);
    }

    /**
     * Loads a PBR material with repeating base color, linear normal, and roughness maps.
     *
     * @param assetManager
     *            application asset manager
     * @param albedoPath
     *            relative path to sRGB base color texture
     * @param normalPath
     *            relative path to tangent-space normal map
     * @param roughPath
     *            relative path to linear roughness texture
     * @param metallic
     *            metallic scalar in [0, 1]
     * @param roughness
     *            roughness multiplier
     * @return configured PBR material
     */
    private Material createPbrMaterial(AssetManager assetManager, String albedoPath, String normalPath,
            String roughPath, float metallic, float roughness) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setColor("BaseColor", ColorRGBA.White);
        mat.setFloat("Metallic", metallic);
        mat.setFloat("Roughness", roughness);

        TextureKey albedoKey = new TextureKey(albedoPath, true);
        albedoKey.setGenerateMips(true);
        Texture albedo = assetManager.loadTexture(albedoKey);
        configureRepeatingTexture(albedo);
        mat.setTexture("BaseColorMap", albedo);

        TextureKey normalKey = new TextureKey(normalPath, true);
        normalKey.setGenerateMips(true);
        Texture normal = assetManager.loadTexture(normalKey);
        configureRepeatingTexture(normal);
        mat.setTexture("NormalMap", normal);

        TextureKey roughKey = new TextureKey(roughPath, true);
        roughKey.setGenerateMips(true);
        Texture rough = assetManager.loadTexture(roughKey);
        configureRepeatingTexture(rough);
        mat.setTexture("RoughnessMap", rough);
        return mat;
    }

    /**
     * Applies repeating wrap mode and trilinear filtering to a world texture.
     *
     * @param texture
     *            texture to configure
     */
    private static void configureRepeatingTexture(Texture texture) {
        texture.setWrap(Texture.WrapMode.Repeat);
        texture.setMinFilter(Texture.MinFilter.Trilinear);
        texture.setMagFilter(Texture.MagFilter.Bilinear);
    }

    /**
     * Builds the tiled floor, ceiling, concrete walls, industrial rafters, and matching collision boxes.
     *
     * @param parent
     *            node receiving static meshes
     * @param collision
     *            compound collision shape receiving static colliders
     * @param wallMat
     *            concrete wall PBR material
     * @param floorMat
     *            concrete floor PBR material
     * @param ceilingMat
     *            dark ceiling PBR material
     * @param steelMat
     *            rusted steel beam PBR material
     */
    private void buildArchitecture(Node parent, CompoundCollisionShape collision, Material wallMat,
            Material floorMat, Material ceilingMat, Material steelMat) {
        float totalW = map.getWidth() * FactoryMap.CELL_SIZE;
        float totalD = map.getDepth() * FactoryMap.CELL_SIZE;
        float halfW = totalW * 0.5f;
        float halfD = totalD * 0.5f;

        // Main floor slab with tiled UV coordinates.
        Box floorBox = new Box(halfW, 0.25f, halfD);
        floorBox.scaleTextureCoordinates(new Vector2f(map.getWidth() * 1.2f, map.getDepth() * 1.2f));
        MikktspaceTangentGenerator.generate(floorBox);
        Geometry floorGeo = new Geometry("FactoryFloor", floorBox);
        floorGeo.setMaterial(floorMat);
        floorGeo.setLocalTranslation(halfW, -0.25f, halfD);
        parent.attachChild(floorGeo);
        collision.addChildShape(new BoxCollisionShape(new Vector3f(halfW, 0.25f, halfD)),
                new Vector3f(halfW, -0.25f, halfD));

        // Overhead factory ceiling slab.
        Box ceilBox = new Box(halfW, 0.25f, halfD);
        ceilBox.scaleTextureCoordinates(new Vector2f(map.getWidth(), map.getDepth()));
        MikktspaceTangentGenerator.generate(ceilBox);
        Geometry ceilGeo = new Geometry("FactoryCeiling", ceilBox);
        ceilGeo.setMaterial(ceilingMat);
        ceilGeo.setLocalTranslation(halfW, FactoryMap.CEILING_HEIGHT + 0.25f, halfD);
        parent.attachChild(ceilGeo);
        collision.addChildShape(new BoxCollisionShape(new Vector3f(halfW, 0.25f, halfD)),
                new Vector3f(halfW, FactoryMap.CEILING_HEIGHT + 0.25f, halfD));

        // Solid concrete wall blocks and structural ceiling beams.
        float halfCell = FactoryMap.CELL_SIZE * 0.5f;
        float halfH = FactoryMap.CEILING_HEIGHT * 0.5f;
        Box wallMesh = new Box(halfCell, halfH, halfCell);
        wallMesh.scaleTextureCoordinates(new Vector2f(1f, 1.2f));
        MikktspaceTangentGenerator.generate(wallMesh);
        BoxCollisionShape wallShape = new BoxCollisionShape(new Vector3f(halfCell, halfH, halfCell));

        Box beamMesh = new Box(halfCell, 0.22f, 0.18f);
        MikktspaceTangentGenerator.generate(beamMesh);

        for (int z = 0; z < map.getDepth(); z++) {
            for (int x = 0; x < map.getWidth(); x++) {
                float cx = (x + 0.5f) * FactoryMap.CELL_SIZE;
                float cz = (z + 0.5f) * FactoryMap.CELL_SIZE;
                if (map.isWall(x, z)) {
                    Geometry wall = new Geometry("Wall_" + x + "_" + z, wallMesh);
                    wall.setMaterial(wallMat);
                    wall.setLocalTranslation(cx, halfH, cz);
                    parent.attachChild(wall);
                    collision.addChildShape(wallShape, new Vector3f(cx, halfH, cz));
                } else if ((x + z) % 3 == 0) {
                    // Add steel roof trusses across corridors for industrial depth.
                    Geometry beam = new Geometry("Rafter_" + x + "_" + z, beamMesh);
                    beam.setMaterial(steelMat);
                    beam.setLocalTranslation(cx, FactoryMap.CEILING_HEIGHT - 0.22f, cz);
                    parent.attachChild(beam);
                }
            }
        }
    }

    /**
     * Places warm sodium-amber emergency wall lamps at key intersections and the start room.
     *
     * @param assetManager
     *            asset manager for emissive bulb material
     */
    private void buildEmergencyLights(AssetManager assetManager) {
        Material lampGlass = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        lampGlass.setColor("BaseColor", new ColorRGBA(1.0f, 0.78f, 0.42f, 1f));
        lampGlass.setColor("Emissive", new ColorRGBA(3.4f, 1.9f, 0.6f, 1f));
        lampGlass.setFloat("Roughness", 0.35f);

        int[][] lampCells = { { 7, 13 }, { 7, 11 }, { 3, 9 }, { 11, 9 }, { 7, 7 }, { 5, 5 }, { 11, 5 },
                { 7, 3 }, { 2, 1 }, { 12, 1 }, { 2, 13 }, { 12, 13 } };
        Box fixtureMesh = new Box(0.32f, 0.12f, 0.32f);

        for (int i = 0; i < lampCells.length; i++) {
            int gx = lampCells[i][0];
            int gz = lampCells[i][1];
            if (!map.isWalkable(gx, gz)) {
                continue;
            }
            Vector3f pos = map.cellToWorld(gx, gz, FactoryMap.CEILING_HEIGHT - 0.16f, null);
            Geometry lamp = new Geometry("EmergencyLamp_" + i, fixtureMesh);
            lamp.setMaterial(lampGlass);
            lamp.setLocalTranslation(pos);
            worldRoot.attachChild(lamp);

            PointLight light = new PointLight();
            light.setPosition(new Vector3f(pos.x, pos.y - 0.65f, pos.z));
            light.setRadius(18.0f);
            // Warm sodium-amber pools create high contrast against cool dark concrete.
            light.setColor(new ColorRGBA(4.8f, 3.0f, 1.35f, 1f));
            worldRoot.addLight(light);
        }
    }

    /**
     * Builds hideable steel lockers flushed against walls with louvered vent doors.
     *
     * @param steelMat
     *            rusted steel PBR material
     * @param collision
     *            static collision shape for locker side walls
     */
    private void buildLockers(Material steelMat, CompoundCollisionShape collision) {
        Material darkInterior = steelMat.clone();
        darkInterior.setColor("BaseColor", new ColorRGBA(0.18f, 0.20f, 0.22f, 1f));

        Material handleMat = steelMat.clone();
        handleMat.setColor("BaseColor", new ColorRGBA(0.55f, 0.78f, 0.78f, 1f));
        handleMat.setColor("Emissive", new ColorRGBA(0.16f, 0.36f, 0.38f, 1f));

        List<FactoryMap.Placement> placements = map.getLockers();
        for (int i = 0; i < placements.size(); i++) {
            FactoryMap.Placement p = placements.get(i);
            Vector3f cellCenter = map.cellToWorld(p.getGridX(), p.getGridZ(), 0f, null);
            float yaw = p.getFacingYaw();
            Vector3f forward = new Vector3f(FastMath.sin(yaw), 0f, FastMath.cos(yaw));

            // Push locker flush against the backing wall behind it.
            Vector3f lockerPos = cellCenter.subtract(forward.mult(1.35f));
            Node lockerNode = new Node(p.getId());
            lockerNode.setLocalTranslation(lockerPos);
            lockerNode.setLocalRotation(new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));

            // Back, left, right, top, bottom panels so the inside is hollow when hiding.
            attachBox(lockerNode, "Back", 0.55f, 1.15f, 0.06f, 0f, 1.15f, -0.46f, steelMat);
            attachBox(lockerNode, "Left", 0.06f, 1.15f, 0.46f, -0.52f, 1.15f, 0f, steelMat);
            attachBox(lockerNode, "Right", 0.06f, 1.15f, 0.46f, 0.52f, 1.15f, 0f, steelMat);
            attachBox(lockerNode, "Top", 0.55f, 0.06f, 0.48f, 0f, 2.30f, 0f, steelMat);
            attachBox(lockerNode, "Bottom", 0.55f, 0.05f, 0.48f, 0f, 0.05f, 0f, darkInterior);

            // Front door divided into solid lower/upper sections with horizontal viewing slats at eye height.
            attachBox(lockerNode, "DoorLower", 0.48f, 0.66f, 0.04f, 0f, 0.68f, 0.45f, steelMat);
            attachBox(lockerNode, "DoorTop", 0.48f, 0.24f, 0.04f, 0f, 2.04f, 0.45f, steelMat);
            for (int slat = 0; slat < 4; slat++) {
                float sy = 1.42f + slat * 0.11f;
                attachBox(lockerNode, "Slat_" + slat, 0.46f, 0.025f, 0.04f, 0f, sy, 0.45f, darkInterior);
            }
            // Subtle teal handle bar so lockers stand out under flashlight illumination.
            attachBox(lockerNode, "Handle", 0.04f, 0.16f, 0.05f, 0.36f, 1.18f, 0.50f, handleMat);

            lockerNode.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
            worldRoot.attachChild(lockerNode);

            // Solid box collider prevents walking straight through a closed locker.
            collision.addChildShape(new BoxCollisionShape(new Vector3f(0.55f, 1.15f, 0.48f)),
                    new Vector3f(lockerPos.x, 1.15f, lockerPos.z));

            Vector3f insidePos = new Vector3f(lockerPos.x, 1.56f, lockerPos.z).addLocal(forward.mult(0.05f));
            Vector3f exitPos = new Vector3f(lockerPos.x, 0f, lockerPos.z).addLocal(forward.mult(1.25f));
            lockers.add(new LockerProp(p.getId(), lockerPos, insidePos, exitPos, yaw));
        }
    }

    /**
     * Places wooden shipping crates topped with glowing chocolate chip biscuits.
     *
     * @param assetManager
     *            asset manager for subtle warm biscuit plate accent
     * @param crateMat
     *            wooden crate PBR material
     * @param biscuitMat
     *            biscuit PBR material
     * @param collision
     *            static collision shape for wooden crates
     */
    private void buildBiscuits(AssetManager assetManager, Material crateMat, Material biscuitMat,
            CompoundCollisionShape collision) {
        Material tinMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        tinMat.setColor("BaseColor", new ColorRGBA(0.75f, 0.72f, 0.68f, 1f));
        tinMat.setFloat("Metallic", 0.75f);
        tinMat.setFloat("Roughness", 0.35f);

        Cylinder biscuitMesh = new Cylinder(8, 20, 0.24f, 0.07f, true);
        MikktspaceTangentGenerator.generate(biscuitMesh);
        Cylinder plateMesh = new Cylinder(6, 20, 0.30f, 0.03f, true);
        Box crateMesh = new Box(0.45f, 0.45f, 0.45f);
        MikktspaceTangentGenerator.generate(crateMesh);

        List<FactoryMap.Placement> placements = map.getBiscuits();
        for (int i = 0; i < placements.size(); i++) {
            FactoryMap.Placement p = placements.get(i);
            Vector3f pos = map.cellToWorld(p.getGridX(), p.getGridZ(), 0f, null);

            // Offset crate slightly off corridor center so hallways stay comfortably passable.
            float offsetX = ((p.getGridX() % 2 == 0) ? 0.85f : -0.85f);
            float offsetZ = (p.getId().equals("biscuit-start")) ? 0.0f : 0.45f;
            Vector3f cratePos = new Vector3f(pos.x + offsetX, 0.45f, pos.z + offsetZ);
            if (p.getId().equals("biscuit-start")) {
                cratePos.set(pos.x, 0.45f, pos.z - 0.95f);
            }

            Geometry crateGeo = new Geometry("Crate_" + p.getId(), crateMesh);
            crateGeo.setMaterial(crateMat);
            crateGeo.setLocalTranslation(cratePos);
            crateGeo.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
            worldRoot.attachChild(crateGeo);
            collision.addChildShape(new BoxCollisionShape(new Vector3f(0.45f, 0.45f, 0.45f)), cratePos);

            // Tin tray resting permanently on the crate.
            Geometry plateGeo = new Geometry("Plate_" + p.getId(), plateMesh);
            plateGeo.setMaterial(tinMat);
            plateGeo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
            plateGeo.setLocalTranslation(cratePos.x, 0.92f, cratePos.z);
            worldRoot.attachChild(plateGeo);

            // Detailed 3D chocolate-chip biscuit stack with raised cocoa chunks and crumbs.
            Node biscuitNode = FactoryPropsBuilder.createDetailedBiscuitNode(p.getId(), assetManager,
                    biscuitMat);
            biscuitNode.setLocalTranslation(cratePos.x, 0.96f, cratePos.z);

            worldRoot.attachChild(biscuitNode);
            biscuits.add(new BiscuitProp(p.getId(), new Vector3f(cratePos.x, 1.0f, cratePos.z), biscuitNode));
        }
    }

    /**
     * Places mystical glowing cyan-violet summoning circles with rising ethereal particle motes.
     *
     * @param assetManager
     *            asset manager loading the circle sigil and particle sprite
     */
    private void buildSummoningCircles(AssetManager assetManager) {
        Texture circleTex = assetManager.loadTexture("Textures/summon_circle.png");
        Material circleMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        circleMat.setTexture("ColorMap", circleTex);
        circleMat.setColor("Color", new ColorRGBA(1.2f, 1.35f, 1.45f, 0.92f));
        circleMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        circleMat.getAdditionalRenderState().setDepthWrite(false);

        Material particleMat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
        particleMat.setTexture("Texture", assetManager.loadTexture("Textures/particle_glow.png"));

        List<FactoryMap.Placement> placements = map.getSummoningCircles();
        for (int i = 0; i < placements.size(); i++) {
            FactoryMap.Placement p = placements.get(i);
            Vector3f pos = map.cellToWorld(p.getGridX(), p.getGridZ(), 0.03f, null);

            Node circleHolder = new Node(p.getId());
            circleHolder.setLocalTranslation(pos);

            Quad quad = new Quad(2.6f, 2.6f);
            Geometry sigilGeo = new Geometry("Sigil_" + p.getId(), quad);
            sigilGeo.setMaterial(circleMat);
            sigilGeo.setQueueBucket(RenderQueue.Bucket.Transparent);
            sigilGeo.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
            sigilGeo.setLocalTranslation(-1.3f, 0f, 1.3f);

            Node spinner = new Node("Spinner_" + p.getId());
            spinner.attachChild(sigilGeo);
            circleHolder.attachChild(spinner);

            // Soft rising spirit motes above the summoning circle.
            ParticleEmitter motes = new ParticleEmitter("CircleMotes_" + i, ParticleMesh.Type.Triangle, 20);
            motes.setMaterial(particleMat);
            motes.setImagesX(1);
            motes.setImagesY(1);
            motes.setStartColor(new ColorRGBA(0.35f, 0.95f, 1.0f, 0.75f));
            motes.setEndColor(new ColorRGBA(0.55f, 0.35f, 0.95f, 0.0f));
            motes.setStartSize(0.14f);
            motes.setEndSize(0.03f);
            motes.setLowLife(1.4f);
            motes.setHighLife(2.4f);
            motes.setGravity(0f, -0.35f, 0f);
            motes.getParticleInfluencer().setInitialVelocity(new Vector3f(0f, 0.55f, 0f));
            motes.getParticleInfluencer().setVelocityVariation(0.45f);
            motes.setQueueBucket(RenderQueue.Bucket.Translucent);
            motes.setLocalTranslation(0f, 0.1f, 0f);
            circleHolder.attachChild(motes);

            PointLight light = new PointLight();
            light.setPosition(new Vector3f(pos.x, 0.75f, pos.z));
            light.setRadius(8.5f);
            light.setColor(new ColorRGBA(0.22f, 0.85f, 0.95f, 1f));
            worldRoot.addLight(light);

            worldRoot.attachChild(circleHolder);
            circles.add(new CircleProp(p.getId(), pos, spinner, light));
        }
    }

    /**
     * Builds the three industrial power breaker boxes with interactive levers and status beacons.
     *
     * @param assetManager
     *            asset manager for emissive materials
     * @param steelMat
     *            rusted steel PBR material
     */
    private void buildBreakers(AssetManager assetManager, Material steelMat) {
        List<FactoryMap.Placement> placements = map.getBreakers();
        for (int i = 0; i < placements.size(); i++) {
            FactoryMap.Placement p = placements.get(i);
            Vector3f center = map.cellToWorld(p.getGridX(), p.getGridZ(), 0f, null);
            float yaw = p.getFacingYaw();
            Vector3f forward = new Vector3f(FastMath.sin(yaw), 0f, FastMath.cos(yaw));
            Vector3f boxPos = center.subtract(forward.mult(1.75f));

            Node breakerNode = new Node(p.getId());
            breakerNode.setLocalTranslation(boxPos.x, 1.45f, boxPos.z);
            breakerNode.setLocalRotation(new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));

            attachBox(breakerNode, "Panel", 0.36f, 0.52f, 0.16f, 0f, 0f, 0f, steelMat);

            Node leverPivot = new Node("LeverPivot_" + i);
            leverPivot.setLocalTranslation(0f, -0.05f, 0.16f);
            attachBox(leverPivot, "Arm", 0.04f, 0.24f, 0.04f, 0f, 0.12f, 0.08f, steelMat);
            breakerNode.attachChild(leverPivot);

            Material bulbMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            bulbMat.setFloat("Roughness", 0.3f);
            Geometry bulb = new Geometry("Bulb_" + i, new Box(0.11f, 0.11f, 0.08f));
            bulb.setMaterial(bulbMat);
            bulb.setLocalTranslation(0f, 0.36f, 0.14f);
            breakerNode.attachChild(bulb);

            PointLight light = new PointLight();
            light.setPosition(new Vector3f(boxPos.x + forward.x * 0.6f, 1.9f, boxPos.z + forward.z * 0.6f));
            light.setRadius(7.5f);
            worldRoot.addLight(light);

            worldRoot.attachChild(breakerNode);
            BreakerProp prop = new BreakerProp(p.getId(), new Vector3f(boxPos.x, 1.45f, boxPos.z), leverPivot,
                    bulbMat, light);
            prop.reset();
            breakers.add(prop);
        }
    }

    /**
     * Builds the heavy factory Exit Gate with animated double steel doors and beacon sign.
     *
     * @param assetManager
     *            asset manager for emissive sign material
     * @param steelMat
     *            rusted steel PBR material
     */
    private void buildExitGate(AssetManager assetManager, Material steelMat) {
        FactoryMap.Placement gate = map.getExitGate();
        Vector3f cellCenter = map.cellToWorld(gate.getGridX(), gate.getGridZ(), 0f, null);
        float yaw = gate.getFacingYaw();
        Vector3f forward = new Vector3f(FastMath.sin(yaw), 0f, FastMath.cos(yaw));
        exitGateWorldPos = cellCenter.subtract(forward.mult(1.3f));

        Node gateNode = new Node("ExitGate");
        gateNode.setLocalTranslation(exitGateWorldPos);
        gateNode.setLocalRotation(new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));

        // Heavy doorframe pillars and overhead lintel.
        attachBox(gateNode, "FrameLeft", 0.22f, 1.7f, 0.28f, -1.42f, 1.7f, 0f, steelMat);
        attachBox(gateNode, "FrameRight", 0.22f, 1.7f, 0.28f, 1.42f, 1.7f, 0f, steelMat);
        attachBox(gateNode, "FrameTop", 1.64f, 0.25f, 0.32f, 0f, 3.35f, 0f, steelMat);

        leftGateDoor = attachBox(gateNode, "DoorLeft", 0.60f, 1.55f, 0.10f, -0.62f, 1.55f, 0f, steelMat);
        rightGateDoor = attachBox(gateNode, "DoorRight", 0.60f, 1.55f, 0.10f, 0.62f, 1.55f, 0f, steelMat);

        gateStatusMaterial = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        gateStatusMaterial.setFloat("Roughness", 0.3f);
        Geometry sign = new Geometry("ExitSign", new Box(0.75f, 0.22f, 0.12f));
        sign.setMaterial(gateStatusMaterial);
        sign.setLocalTranslation(0f, 3.72f, 0.18f);
        gateNode.attachChild(sign);

        gateLight = new PointLight();
        gateLight.setPosition(new Vector3f(exitGateWorldPos.x + forward.x * 1.1f, 3.2f,
                exitGateWorldPos.z + forward.z * 1.1f));
        gateLight.setRadius(11.0f);
        worldRoot.addLight(gateLight);

        worldRoot.attachChild(gateNode);
        setExitGateUnlocked(false);
    }

    /**
     * Constructs a small detached dimly lit industrial room below the map for GPU IBL probe capture.
     *
     * @param assetManager
     *            asset manager for unshaded capture gradients
     * @return detached room node positioned around (0, -20, 0)
     */
    private Node buildProbeCaptureRoom(AssetManager assetManager) {
        Node room = new Node("PbrCaptureRoom");
        room.setLocalTranslation(0f, -20f, 0f);

        Material ceilingGlow = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        ceilingGlow.setColor("Color", new ColorRGBA(0.42f, 0.34f, 0.24f, 1f));
        Material wallShade = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        wallShade.setColor("Color", new ColorRGBA(0.14f, 0.17f, 0.21f, 1f));
        Material floorShade = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        floorShade.setColor("Color", new ColorRGBA(0.08f, 0.09f, 0.11f, 1f));

        attachBox(room, "CapCeil", 4f, 0.1f, 4f, 0f, 3f, 0f, ceilingGlow);
        attachBox(room, "CapFloor", 4f, 0.1f, 4f, 0f, -3f, 0f, floorShade);
        attachBox(room, "CapNorth", 4f, 3f, 0.1f, 0f, 0f, -4f, wallShade);
        attachBox(room, "CapSouth", 4f, 3f, 0.1f, 0f, 0f, 4f, wallShade);
        attachBox(room, "CapEast", 0.1f, 3f, 4f, 4f, 0f, 0f, wallShade);
        attachBox(room, "CapWest", 0.1f, 3f, 4f, -4f, 0f, 0f, wallShade);
        return room;
    }

    /**
     * Convenience helper that creates a box geometry with tangents and attaches it to a parent node.
     *
     * @param parent
     *            parent scene node
     * @param name
     *            geometry name
     * @param hx
     *            half extent along X
     * @param hy
     *            half extent along Y
     * @param hz
     *            half extent along Z
     * @param x
     *            local X position
     * @param y
     *            local Y position
     * @param z
     *            local Z position
     * @param material
     *            material to apply
     * @return attached geometry
     */
    private static Geometry attachBox(Node parent, String name, float hx, float hy, float hz, float x,
            float y, float z, Material material) {
        Box mesh = new Box(hx, hy, hz);
        MikktspaceTangentGenerator.generate(mesh);
        Geometry geo = new Geometry(name, mesh);
        geo.setMaterial(material);
        geo.setLocalTranslation(x, y, z);
        parent.attachChild(geo);
        return geo;
    }
}
