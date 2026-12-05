package com.crumbshift.ai;

import com.crumbshift.audio.AudioManagerState;
import com.crumbshift.world.FactoryMap;
import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.asset.TextureKey;
import com.jme3.light.PointLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;
import com.jme3.texture.Texture;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;

/**
 * Renders and animates the detailed industrial furnace-horror stalker ("The Mill Stalker") driven by
 * {@link MonsterBrain}, featuring a rusted iron ribcage over a pulsing molten core, crooked shoulder
 * smokestacks, caged welder-mask head, jagged jaw, and articulated shear-claws.
 */
public final class MonsterState extends BaseAppState {

    private final MonsterBrain brain;
    private final Node monsterRoot = new Node("MonsterRoot");
    private final Quaternion targetRotation = new Quaternion();
    private final Quaternion limbRotation = new Quaternion();

    private Node leftArmPivot;
    private Node rightArmPivot;
    private Node leftLegPivot;
    private Node rightLegPivot;
    private Node headNode;
    private Material furnaceCoreMat;
    private PointLight menaceLight;

    private float stridePhase = 0f;
    private float stepAudioTimer = 0f;
    private float ambientGrowlTimer = 6.0f;

    /**
     * Creates a monster presentation and AI state for the given factory map.
     *
     * @param map
     *            factory layout used by the monster brain
     */
    public MonsterState(FactoryMap map) {
        this.brain = new MonsterBrain(map);
    }

    @Override
    protected void initialize(Application app) {
        SimpleApplication simpleApp = (SimpleApplication) app;
        AssetManager assetManager = app.getAssetManager();

        buildMonsterModel(assetManager);

        menaceLight = new PointLight();
        menaceLight.setRadius(8.0f);
        menaceLight.setColor(new ColorRGBA(1.6f, 0.42f, 0.12f, 1f));
        simpleApp.getRootNode().addLight(menaceLight);

        monsterRoot.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
        simpleApp.getRootNode().attachChild(monsterRoot);
        syncVisuals(0f);
    }

    @Override
    protected void cleanup(Application app) {
        SimpleApplication simpleApp = (SimpleApplication) app;
        if (menaceLight != null) {
            simpleApp.getRootNode().removeLight(menaceLight);
            menaceLight = null;
        }
        monsterRoot.removeFromParent();
        monsterRoot.detachAllChildren();
    }

    @Override
    protected void onEnable() {
        // Driven explicitly by GameplayModeState so pausing halts simulation cleanly.
    }

    @Override
    protected void onDisable() {
        // Keep monster visible when paused behind the menu overlay.
    }

    /**
     * Resets the monster AI and visual transform for a fresh run.
     */
    public void resetMonster() {
        brain.reset();
        stridePhase = 0f;
        stepAudioTimer = 0.25f;
        ambientGrowlTimer = 6.0f;
        syncVisuals(0f);
    }

    /**
     * Advances monster AI, procedural limb animation, and spatialized footsteps/growls.
     *
     * @param tpf
     *            elapsed seconds
     * @param playerPos
     *            player world coordinates
     * @param playerHidden
     *            true when player is hidden inside a locker
     * @param flashlightOn
     *            true when player flashlight is active
     */
    public void stepSimulation(float tpf, Vector3f playerPos, boolean playerHidden, boolean flashlightOn) {
        brain.update(tpf, playerPos.x, playerPos.z, playerHidden, flashlightOn);
        syncVisuals(tpf);

        AudioManagerState audio = getState(AudioManagerState.class);
        if (audio == null) {
            return;
        }

        // Play an immediate growl when spotting the player.
        if (brain.didJustSpotPlayer()) {
            audio.playMonsterGrowlAt(brain.getPosition());
            ambientGrowlTimer = 5.0f;
        } else {
            ambientGrowlTimer -= tpf;
            if (ambientGrowlTimer <= 0f) {
                ambientGrowlTimer = (brain.getMode() == MonsterBrain.Mode.CHASE) ? 3.8f : 8.5f;
                audio.playMonsterGrowlAt(brain.getPosition());
            }
        }

        // Emit heavy spatial footsteps synced to the stalker's stride cadence.
        stepAudioTimer -= tpf;
        if (stepAudioTimer <= 0f) {
            stepAudioTimer = (brain.getMode() == MonsterBrain.Mode.CHASE) ? 0.42f : 0.68f;
            audio.playMonsterStepAt(brain.getPosition());
        }
    }

    /**
     * Forwards a noise alert to the monster's AI brain.
     *
     * @param noiseX
     *            noise world X
     * @param noiseZ
     *            noise world Z
     * @param hearingRadius
     *            radius in meters
     */
    public void hearNoise(float noiseX, float noiseZ, float hearingRadius) {
        brain.hearNoise(noiseX, noiseZ, hearingRadius);
    }

    /**
     * Notifies the monster AI that the player just climbed into a locker.
     *
     * @param playerX
     *            player world X
     * @param playerZ
     *            player world Z
     */
    public void notifyPlayerEnteredLocker(float playerX, float playerZ) {
        brain.notifyPlayerEnteredLocker(playerX, playerZ);
    }

    /**
     * Returns the monster's current world position.
     *
     * @return monster world position
     */
    public Vector3f getMonsterPosition() {
        return brain.getPosition();
    }

    /**
     * Moves the monster directly to a specific world position and facing direction (for showcase/testing).
     *
     * @param x
     *            world X coordinate
     * @param z
     *            world Z coordinate
     * @param dirX
     *            facing direction X
     * @param dirZ
     *            facing direction Z
     */
    public void teleportForInspection(float x, float z, float dirX, float dirZ) {
        brain.getPosition().set(x, 0f, z);
        brain.getFacingDirection().set(dirX, 0f, dirZ).normalizeLocal();
        syncVisuals(0f);
    }

    /**
     * Returns the active AI mode of the monster.
     *
     * @return monster behavioral mode
     */
    public MonsterBrain.Mode getMode() {
        return brain.getMode();
    }

    /**
     * Returns whether the monster caught the player.
     *
     * @return true if caught
     */
    public boolean hasCaughtPlayer() {
        return brain.hasCaughtPlayer();
    }

    /**
     * Builds the detailed furnace-boiler horror stalker model with PBR rusted steel, exposed glowing furnace
     * ribcage, shoulder exhaust stacks, caged head, and iron shear claws.
     *
     * @param assetManager
     *            application asset manager
     */
    private void buildMonsterModel(AssetManager assetManager) {
        Material rustedArmor = createTexturedMetal(assetManager, new ColorRGBA(0.55f, 0.48f, 0.45f, 1f),
                0.78f, 0.56f);
        Material darkIron = createTexturedMetal(assetManager, new ColorRGBA(0.22f, 0.21f, 0.23f, 1f), 0.65f,
                0.68f);
        Material bladeMat = createTexturedMetal(assetManager, new ColorRGBA(0.72f, 0.68f, 0.64f, 1f), 0.88f,
                0.34f);

        furnaceCoreMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        furnaceCoreMat.setColor("BaseColor", new ColorRGBA(0.95f, 0.35f, 0.08f, 1f));
        furnaceCoreMat.setColor("Emissive", new ColorRGBA(3.8f, 0.95f, 0.14f, 1f));
        furnaceCoreMat.setFloat("Roughness", 0.3f);

        Material eyeMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        eyeMat.setColor("BaseColor", new ColorRGBA(1.0f, 0.65f, 0.18f, 1f));
        eyeMat.setColor("Emissive", new ColorRGBA(6.5f, 2.3f, 0.3f, 1f));
        eyeMat.setFloat("Roughness", 0.2f);

        // Pelvis & waist hydraulic cylinder.
        attachPart(monsterRoot, "Pelvis", new Box(0.34f, 0.16f, 0.22f), 0f, 1.06f, 0f, darkIron);
        attachPart(monsterRoot, "WaistCore", new Cylinder(6, 12, 0.16f, 0.20f, 0.42f, true, false), 0f, 1.32f,
                0.03f, new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X), darkIron);

        // Hunched furnace torso housing with glowing molten core visible behind curved rib bars.
        Node torsoNode = new Node("MonsterTorso");
        torsoNode.setLocalTranslation(0f, 1.72f, 0.08f);
        torsoNode.setLocalRotation(new Quaternion().fromAngleAxis(0.22f, Vector3f.UNIT_X));
        attachPart(torsoNode, "BackBoiler", new Box(0.40f, 0.46f, 0.20f), 0f, 0f, -0.14f, rustedArmor);
        attachPart(torsoNode, "MoltenCore", new Sphere(12, 12, 0.24f), 0f, -0.02f, 0.05f, furnaceCoreMat);

        // Five heavy iron furnace rib bars curving across the glowing chest core.
        for (int r = 0; r < 5; r++) {
            float ry = -0.26f + r * 0.13f;
            attachPart(torsoNode, "Rib_" + r, new Box(0.44f, 0.032f, 0.05f), 0f, ry, 0.24f, darkIron);
            attachPart(torsoNode, "RibSideL_" + r, new Box(0.04f, 0.032f, 0.22f), -0.42f, ry, 0.05f,
                    darkIron);
            attachPart(torsoNode, "RibSideR_" + r, new Box(0.04f, 0.032f, 0.22f), 0.42f, ry, 0.05f, darkIron);
        }

        // Jagged dorsal spine fins & twin crooked boiler smokestacks on its hunched back.
        for (int s = 0; s < 4; s++) {
            attachPart(torsoNode, "SpinePlate_" + s, new Box(0.06f, 0.09f, 0.12f), 0f, -0.22f + s * 0.18f,
                    -0.34f, darkIron);
        }
        Quaternion pipeTiltL = new Quaternion().fromAngles(-0.35f, 0f, 0.24f);
        Quaternion pipeTiltR = new Quaternion().fromAngles(-0.35f, 0f, -0.24f);
        attachPart(torsoNode, "StackL", new Cylinder(6, 10, 0.07f, 0.055f, 0.72f, true, false), -0.28f, 0.56f,
                -0.22f, pipeTiltL, rustedArmor);
        attachPart(torsoNode, "StackR", new Cylinder(6, 10, 0.07f, 0.055f, 0.72f, true, false), 0.28f, 0.56f,
                -0.22f, pipeTiltR, rustedArmor);

        // Heavy bolted shoulder yoke.
        attachPart(torsoNode, "ShoulderYoke", new Box(0.66f, 0.15f, 0.28f), 0f, 0.48f, 0.02f, rustedArmor);
        attachPart(torsoNode, "PauldronL", new Sphere(10, 10, 0.22f), -0.62f, 0.44f, 0.04f, darkIron);
        attachPart(torsoNode, "PauldronR", new Sphere(10, 10, 0.22f), 0.62f, 0.44f, 0.04f, darkIron);
        monsterRoot.attachChild(torsoNode);

        // Industrial caged welder-mask head with recessed glowing amber eyes & jagged jaw grate.
        headNode = new Node("MonsterHead");
        headNode.setLocalTranslation(0f, 2.46f, 0.26f);
        attachPart(headNode, "HelmetDome", new Sphere(14, 14, 0.25f), 0f, 0.04f, 0f, rustedArmor);
        attachPart(headNode, "VisorHood", new Box(0.26f, 0.06f, 0.22f), 0f, 0.16f, 0.14f, darkIron);
        attachPart(headNode, "JawFrame", new Box(0.19f, 0.12f, 0.18f), 0f, -0.17f, 0.08f, darkIron);
        // Jagged iron teeth bars across the jaw.
        for (int t = -2; t <= 2; t++) {
            attachPart(headNode, "Tooth_" + t, new Box(0.018f, 0.07f, 0.02f), t * 0.065f, -0.15f, 0.22f,
                    bladeMat);
        }
        // Vertical mask cage bars framing the blazing eyes.
        for (int b = -1; b <= 1; b++) {
            attachPart(headNode, "MaskBar_" + b, new Box(0.016f, 0.18f, 0.02f), b * 0.11f, 0.01f, 0.25f,
                    darkIron);
        }
        // Asymmetric jagged iron horns.
        attachPart(headNode, "HornL", new Cylinder(4, 8, 0.05f, 0.01f, 0.34f, true, false), -0.19f, 0.26f,
                -0.02f, new Quaternion().fromAngles(-0.9f, 0f, 0.42f), darkIron);
        attachPart(headNode, "HornR", new Cylinder(4, 8, 0.05f, 0.01f, 0.28f, true, false), 0.19f, 0.24f,
                -0.02f, new Quaternion().fromAngles(-0.85f, 0f, -0.35f), darkIron);

        attachPart(headNode, "LeftEye", new Sphere(8, 8, 0.055f), -0.085f, 0.04f, 0.22f, eyeMat);
        attachPart(headNode, "RightEye", new Sphere(8, 8, 0.055f), 0.085f, 0.04f, 0.22f, eyeMat);
        monsterRoot.attachChild(headNode);

        // Articulated elongated arms ending in triple rusted shear claws.
        leftArmPivot = buildClawedArm("LeftArm", -0.64f, 2.12f, 0.14f, rustedArmor, darkIron, bladeMat);
        rightArmPivot = buildClawedArm("RightArm", 0.64f, 2.12f, 0.14f, rustedArmor, darkIron, bladeMat);
        monsterRoot.attachChild(leftArmPivot);
        monsterRoot.attachChild(rightArmPivot);

        // Tall hydraulic stalking legs.
        leftLegPivot = buildStalkerLeg("LeftLeg", -0.24f, 1.04f, 0f, rustedArmor, darkIron);
        rightLegPivot = buildStalkerLeg("RightLeg", 0.24f, 1.04f, 0f, rustedArmor, darkIron);
        monsterRoot.attachChild(leftLegPivot);
        monsterRoot.attachChild(rightLegPivot);
    }

    /**
     * Builds an elongated multi-segment arm tipped with three rusted iron shear claws.
     *
     * @param name
     *            pivot node name
     * @param px
     *            pivot world X offset
     * @param py
     *            pivot world Y offset
     * @param pz
     *            pivot world Z offset
     * @param armorMat
     *            rusted armor material
     * @param jointMat
     *            dark iron material
     * @param bladeMat
     *            metallic claw material
     * @return configured arm pivot node
     */
    private static Node buildClawedArm(String name, float px, float py, float pz, Material armorMat,
            Material jointMat, Material bladeMat) {
        Node pivot = new Node(name);
        pivot.setLocalTranslation(px, py, pz);
        attachPart(pivot, name + "Upper", new Box(0.10f, 0.34f, 0.10f), 0f, -0.32f, 0f, armorMat);
        attachPart(pivot, name + "Elbow", new Sphere(8, 8, 0.12f), 0f, -0.66f, 0.02f, jointMat);
        attachPart(pivot, name + "Forearm", new Box(0.085f, 0.36f, 0.09f), 0f, -0.98f, 0.12f,
                new Quaternion().fromAngleAxis(-0.32f, Vector3f.UNIT_X), jointMat);
        // Three long industrial shear blades for claws.
        for (int c = -1; c <= 1; c++) {
            attachPart(pivot, name + "Claw_" + c, new Box(0.018f, 0.22f, 0.04f), c * 0.06f, -1.38f, 0.24f,
                    new Quaternion().fromAngleAxis(-0.48f, Vector3f.UNIT_X), bladeMat);
        }
        return pivot;
    }

    /**
     * Builds a tall braced iron leg with knee joint and heavy boot.
     *
     * @param name
     *            pivot node name
     * @param px
     *            pivot X offset
     * @param py
     *            pivot Y offset
     * @param pz
     *            pivot Z offset
     * @param armorMat
     *            rusted armor material
     * @param jointMat
     *            dark iron material
     * @return configured leg pivot node
     */
    private static Node buildStalkerLeg(String name, float px, float py, float pz, Material armorMat,
            Material jointMat) {
        Node pivot = new Node(name);
        pivot.setLocalTranslation(px, py, pz);
        attachPart(pivot, name + "Thigh", new Box(0.12f, 0.28f, 0.12f), 0f, -0.26f, 0f, armorMat);
        attachPart(pivot, name + "Knee", new Sphere(8, 8, 0.13f), 0f, -0.52f, 0.04f, jointMat);
        attachPart(pivot, name + "Shin", new Box(0.09f, 0.28f, 0.10f), 0f, -0.78f, -0.02f, jointMat);
        attachPart(pivot, name + "Foot", new Box(0.13f, 0.07f, 0.22f), 0f, -1.00f, 0.08f, armorMat);
        return pivot;
    }

    /**
     * Loads a tinted PBR rusted-steel material for the stalker's armor plates.
     *
     * @param assetManager
     *            asset manager
     * @param tint
     *            base color tint
     * @param metallic
     *            metallic scalar
     * @param roughness
     *            roughness scalar
     * @return configured PBR metal material
     */
    private static Material createTexturedMetal(AssetManager assetManager, ColorRGBA tint, float metallic,
            float roughness) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        mat.setColor("BaseColor", tint);
        mat.setFloat("Metallic", metallic);
        mat.setFloat("Roughness", roughness);
        TextureKey albedoKey = new TextureKey("Textures/rusted_steel_albedo.png", true);
        albedoKey.setGenerateMips(true);
        Texture albedo = assetManager.loadTexture(albedoKey);
        albedo.setWrap(Texture.WrapMode.Repeat);
        mat.setTexture("BaseColorMap", albedo);

        TextureKey normKey = new TextureKey("Textures/rusted_steel_normal.png", true);
        normKey.setGenerateMips(true);
        Texture norm = assetManager.loadTexture(normKey);
        norm.setWrap(Texture.WrapMode.Repeat);
        mat.setTexture("NormalMap", norm);
        return mat;
    }

    /**
     * Attaches a tangent-generated mesh geometry to a parent node.
     *
     * @param parent
     *            parent node
     * @param name
     *            geometry name
     * @param mesh
     *            primitive mesh
     * @param x
     *            local X
     * @param y
     *            local Y
     * @param z
     *            local Z
     * @param mat
     *            material
     */
    private static void attachPart(Node parent, String name, com.jme3.scene.Mesh mesh, float x, float y,
            float z, Material mat) {
        attachPart(parent, name, mesh, x, y, z, null, mat);
    }

    /**
     * Attaches a tangent-generated rotated mesh geometry to a parent node.
     *
     * @param parent
     *            parent node
     * @param name
     *            geometry name
     * @param mesh
     *            primitive mesh
     * @param x
     *            local X
     * @param y
     *            local Y
     * @param z
     *            local Z
     * @param rot
     *            optional local rotation
     * @param mat
     *            material
     */
    private static void attachPart(Node parent, String name, com.jme3.scene.Mesh mesh, float x, float y,
            float z, Quaternion rot, Material mat) {
        MikktspaceTangentGenerator.generate(mesh);
        Geometry geo = new Geometry(name, mesh);
        geo.setMaterial(mat);
        geo.setLocalTranslation(x, y, z);
        if (rot != null) {
            geo.setLocalRotation(rot);
        }
        parent.attachChild(geo);
    }

    /**
     * Updates the monster's world transform, pulsing furnace core, head twitch, and limb stride.
     *
     * @param tpf
     *            elapsed seconds
     */
    private void syncVisuals(float tpf) {
        Vector3f pos = brain.getPosition();
        Vector3f dir = brain.getFacingDirection();

        float rate = (brain.getMode() == MonsterBrain.Mode.CHASE) ? 9.5f : 5.2f;
        stridePhase += tpf * rate;
        float bobY = Math.abs(FastMath.sin(stridePhase)) * 0.08f;

        monsterRoot.setLocalTranslation(pos.x, bobY, pos.z);
        float yaw = FastMath.atan2(dir.x, dir.z);
        targetRotation.fromAngleAxis(yaw, Vector3f.UNIT_Y);
        monsterRoot.setLocalRotation(targetRotation);

        // Pulse the internal chest furnace glow menacingly.
        float glowPulse = 0.78f + 0.35f * FastMath.sin(stridePhase * 0.85f);
        if (furnaceCoreMat != null) {
            furnaceCoreMat.setColor("Emissive",
                    new ColorRGBA(3.8f * glowPulse, 0.95f * glowPulse, 0.14f * glowPulse, 1f));
        }

        float swing = FastMath.sin(stridePhase)
                * ((brain.getMode() == MonsterBrain.Mode.CHASE) ? 0.65f : 0.42f);
        if (leftLegPivot != null && rightLegPivot != null) {
            limbRotation.fromAngleAxis(swing, Vector3f.UNIT_X);
            leftLegPivot.setLocalRotation(limbRotation);
            limbRotation.fromAngleAxis(-swing, Vector3f.UNIT_X);
            rightLegPivot.setLocalRotation(limbRotation);
        }
        if (leftArmPivot != null && rightArmPivot != null) {
            float armReach = (brain.getMode() == MonsterBrain.Mode.CHASE) ? -0.82f : -0.32f;
            limbRotation.fromAngleAxis(armReach - swing * 0.7f, Vector3f.UNIT_X);
            leftArmPivot.setLocalRotation(limbRotation);
            limbRotation.fromAngleAxis(armReach + swing * 0.7f, Vector3f.UNIT_X);
            rightArmPivot.setLocalRotation(limbRotation);
        }
        if (headNode != null) {
            float twitch = FastMath.sin(stridePhase * 1.7f) * 0.14f;
            limbRotation.fromAngles(0.08f, twitch, twitch * 0.5f);
            headNode.setLocalRotation(limbRotation);
        }
        if (menaceLight != null) {
            menaceLight.setPosition(new Vector3f(pos.x, 1.95f, pos.z));
            menaceLight.setColor(new ColorRGBA(1.6f * glowPulse, 0.42f * glowPulse, 0.12f * glowPulse, 1f));
        }
    }
}
