package com.crumbshift.spirit;

import com.crumbshift.audio.AudioManagerState;
import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.light.PointLight;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Quad;
import com.jme3.scene.shape.Sphere;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Renders the summoned Fickle Spirit, its directional monster-tracking wisp, ethereal particles, and the
 * mischievous spectral floor traps it drops behind.
 */
public final class GhostState extends BaseAppState {

    private static final class TrapVisual {
        private final Node node;
        private final PointLight light;

        TrapVisual(Node node, PointLight light) {
            this.node = node;
            this.light = light;
        }
    }

    private final GhostCompanionLogic logic;
    private final Node spiritRoot = new Node("SpiritRoot");
    private final Node trapsRoot = new Node("SpectralTrapsRoot");
    private final Node pointerPivot = new Node("MonsterPointerPivot");
    private final Map<Integer, TrapVisual> trapVisuals = new HashMap<>();
    private final Quaternion pointerRotation = new Quaternion();

    private SimpleApplication simpleApp;
    private Material trapMaterial;
    private PointLight ghostLight;
    private float floatClock = 0f;

    /**
     * Creates a ghost companion state with a factory map and fresh random seed.
     *
     * @param map
     *            factory layout used to pick safe rescue cells and keep traps on walkable floor
     */
    public GhostState(com.crumbshift.world.FactoryMap map) {
        this.logic = new GhostCompanionLogic(map, System.nanoTime());
    }

    @Override
    protected void initialize(Application app) {
        this.simpleApp = (SimpleApplication) app;
        AssetManager assetManager = app.getAssetManager();

        buildGhostModel(assetManager);

        trapMaterial = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        trapMaterial.setTexture("ColorMap", assetManager.loadTexture("Textures/trap_sigil.png"));
        trapMaterial.setColor("Color", new ColorRGBA(1.5f, 0.55f, 0.9f, 0.95f));
        trapMaterial.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        trapMaterial.getAdditionalRenderState().setDepthWrite(false);

        ghostLight = new PointLight();
        ghostLight.setRadius(10.5f);
        ghostLight.setColor(ColorRGBA.BlackNoAlpha);
        simpleApp.getRootNode().addLight(ghostLight);

        spiritRoot.setCullHint(Spatial.CullHint.Always);
        simpleApp.getRootNode().attachChild(spiritRoot);
        simpleApp.getRootNode().attachChild(trapsRoot);
    }

    @Override
    protected void cleanup(Application app) {
        clearAllTrapVisuals();
        if (ghostLight != null) {
            simpleApp.getRootNode().removeLight(ghostLight);
            ghostLight = null;
        }
        spiritRoot.removeFromParent();
        trapsRoot.removeFromParent();
        spiritRoot.detachAllChildren();
    }

    @Override
    protected void onEnable() {
        // Driven explicitly by GameplayModeState.
    }

    @Override
    protected void onDisable() {
        // Keep visuals frozen during pause.
    }

    /**
     * Resets the spirit and removes all spectral traps for a fresh game session.
     */
    public void resetSpirit() {
        logic.reset();
        clearAllTrapVisuals();
        spiritRoot.setCullHint(Spatial.CullHint.Always);
        if (ghostLight != null) {
            ghostLight.setColor(ColorRGBA.BlackNoAlpha);
        }
    }

    /**
     * Attempts to summon the Fickle Spirit at the given circle position.
     *
     * @param circlePos
     *            summoning circle world coordinates
     * @return true if the spirit was summoned
     */
    public boolean summonAt(Vector3f circlePos) {
        boolean summoned = logic.summon(circlePos.x, circlePos.z);
        if (summoned) {
            spiritRoot.setCullHint(Spatial.CullHint.Inherit);
            AudioManagerState audio = getState(AudioManagerState.class);
            if (audio != null) {
                audio.playSpiritSummon();
            }
        }
        return summoned;
    }

    /**
     * Steps the spirit logic, updates 3D visuals and trap sigils, and returns frame events.
     *
     * @param tpf
     *            elapsed seconds
     * @param playerPos
     *            player world coordinates
     * @param playerForward
     *            player horizontal forward unit vector
     * @param playerHidden
     *            true when player is hidden inside a locker
     * @param monsterPos
     *            monster world coordinates
     * @return tick events from the underlying simulation
     */
    public GhostCompanionLogic.TickEvents stepSimulation(float tpf, Vector3f playerPos,
            Vector3f playerForward, boolean playerHidden, Vector3f monsterPos) {
        floatClock += tpf;
        GhostCompanionLogic.TickEvents events = logic.update(tpf, playerPos.x, playerPos.z, playerForward.x,
                playerForward.z, playerHidden, monsterPos.x, monsterPos.z);

        AudioManagerState audio = getState(AudioManagerState.class);

        if (events.isDroppedTrap() && events.getNewTrap() != null) {
            createTrapVisual(events.getNewTrap());
            if (audio != null) {
                if (events.isEvilLaughVanished()) {
                    audio.playEvilLaugh();
                } else {
                    audio.playTrapDrop();
                }
            }
        }
        if (events.isRescuedPlayer() && audio != null) {
            audio.playSpiritRescue();
        }
        if (events.isSnappedTrap() && events.getTriggeredTrap() != null) {
            removeTrapVisual(events.getTriggeredTrap().getId());
            if (audio != null) {
                audio.playTrapSnap();
            }
        }
        if (events.isWhisperUpdated() && audio != null) {
            audio.playSpiritWhisper();
        }
        if (events.isVanished()) {
            spiritRoot.setCullHint(Spatial.CullHint.Always);
            if (ghostLight != null) {
                ghostLight.setColor(ColorRGBA.BlackNoAlpha);
            }
        }

        // Prune any visual whose trap expired from the cap.
        pruneStaleTrapVisuals();

        // Animate active spirit circling gracefully around the area and pointing toward the monster.
        if (logic.isActive()) {
            Vector3f gPos = logic.getGhostPosition();
            float hoverY = gPos.y + FastMath.sin(floatClock * 2.4f) * 0.14f;
            spiritRoot.setLocalTranslation(gPos.x, hoverY, gPos.z);

            Vector3f toMonster = logic.getDirectionToMonster();
            float arrowYaw = FastMath.atan2(toMonster.x, toMonster.z);
            pointerRotation.fromAngleAxis(arrowYaw, Vector3f.UNIT_Y);
            pointerPivot.setLocalRotation(pointerRotation);

            if (ghostLight != null) {
                float fade = Math.min(1f, logic.getRemainingDuration() / 4.0f);
                ghostLight.setPosition(new Vector3f(gPos.x, hoverY + 0.2f, gPos.z));
                ghostLight.setColor(new ColorRGBA(0.32f * fade, 1.1f * fade, 1.25f * fade, 1f));
            }
        }

        // Gently spin armed floor traps for creepy visibility.
        for (TrapVisual tv : trapVisuals.values()) {
            tv.node.rotate(0f, tpf * 0.9f, 0f);
        }

        return events;
    }

    /**
     * Returns whether the ghost is currently active.
     *
     * @return true when summoned and active
     */
    public boolean isActive() {
        return logic.isActive();
    }

    /**
     * Returns remaining active duration in seconds.
     *
     * @return remaining seconds
     */
    public float getRemainingDuration() {
        return logic.getRemainingDuration();
    }

    /**
     * Returns the human-readable direction hint pointing toward the monster.
     *
     * @return direction hint string
     */
    public String getRelativeMonsterHint() {
        return logic.getRelativeMonsterHint();
    }

    /**
     * Returns the total number of times the spirit has been summoned this run.
     *
     * @return summon count
     */
    public int getSummonCount() {
        return logic.getSummonCount();
    }

    /**
     * Constructs the glowing translucent spirit apparition and its monster-pointing wisp needle.
     *
     * @param assetManager
     *            application asset manager
     */
    private void buildGhostModel(AssetManager assetManager) {
        Material cloakMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        cloakMat.setColor("Color", new ColorRGBA(0.45f, 0.95f, 1.0f, 0.58f));
        cloakMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        cloakMat.getAdditionalRenderState().setDepthWrite(false);

        Material eyeMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        eyeMat.setColor("Color", new ColorRGBA(1.8f, 1.4f, 2.2f, 1f));

        // Floating translucent spectral cloak cone + hooded head.
        Geometry cloak = new Geometry("GhostCloak", new Cylinder(4, 16, 0.42f, 0.06f, 1.15f, true, false));
        cloak.setMaterial(cloakMat);
        cloak.setQueueBucket(RenderQueue.Bucket.Transparent);
        cloak.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        cloak.setLocalTranslation(0f, -0.15f, 0f);
        spiritRoot.attachChild(cloak);

        Geometry head = new Geometry("GhostHead", new Sphere(14, 14, 0.25f));
        head.setMaterial(cloakMat);
        head.setQueueBucket(RenderQueue.Bucket.Transparent);
        head.setLocalTranslation(0f, 0.52f, 0f);
        spiritRoot.attachChild(head);

        // Two eerie luminous violet-white eyes.
        Geometry leftEye = new Geometry("GhostEyeL", new Sphere(8, 8, 0.045f));
        leftEye.setMaterial(eyeMat);
        leftEye.setLocalTranslation(-0.08f, 0.54f, 0.21f);
        spiritRoot.attachChild(leftEye);

        Geometry rightEye = new Geometry("GhostEyeR", new Sphere(8, 8, 0.045f));
        rightEye.setMaterial(eyeMat);
        rightEye.setLocalTranslation(0.08f, 0.54f, 0.21f);
        spiritRoot.attachChild(rightEye);

        // Directional spirit-pointer orb & cone pointing directly toward the monster!
        Material pointerMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        pointerMat.setColor("Color", new ColorRGBA(0.35f, 2.6f, 2.8f, 0.95f));
        pointerMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);

        Geometry arrowCone = new Geometry("MonsterPointerCone",
                new Cylinder(4, 12, 0.14f, 0.01f, 0.46f, true, false));
        arrowCone.setMaterial(pointerMat);
        arrowCone.setQueueBucket(RenderQueue.Bucket.Transparent);
        arrowCone.setLocalTranslation(0f, 0.25f, 0.95f);
        pointerPivot.attachChild(arrowCone);

        Geometry pointerOrb = new Geometry("MonsterPointerOrb", new Sphere(10, 10, 0.10f));
        pointerOrb.setMaterial(pointerMat);
        pointerOrb.setLocalTranslation(0f, 0.25f, 0.65f);
        pointerPivot.attachChild(pointerOrb);
        spiritRoot.attachChild(pointerPivot);

        // Ethereal trailing mist particles.
        Material partMat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
        partMat.setTexture("Texture", assetManager.loadTexture("Textures/particle_glow.png"));
        ParticleEmitter aura = new ParticleEmitter("GhostAura", ParticleMesh.Type.Triangle, 24);
        aura.setMaterial(partMat);
        aura.setImagesX(1);
        aura.setImagesY(1);
        aura.setStartColor(new ColorRGBA(0.4f, 0.95f, 1.0f, 0.65f));
        aura.setEndColor(new ColorRGBA(0.65f, 0.35f, 0.95f, 0.0f));
        aura.setStartSize(0.22f);
        aura.setEndSize(0.04f);
        aura.setLowLife(0.7f);
        aura.setHighLife(1.4f);
        aura.setGravity(0f, -0.2f, 0f);
        aura.getParticleInfluencer().setInitialVelocity(new Vector3f(0f, 0.35f, 0f));
        aura.getParticleInfluencer().setVelocityVariation(0.6f);
        aura.setQueueBucket(RenderQueue.Bucket.Translucent);
        spiritRoot.attachChild(aura);
    }

    /**
     * Spawns a crackling crimson-violet spectral snare sigil on the floor.
     *
     * @param trap
     *            newly dropped trap descriptor
     */
    private void createTrapVisual(GhostCompanionLogic.SpectralTrap trap) {
        Node holder = new Node("Trap_" + trap.getId());
        holder.setLocalTranslation(trap.getX(), 0.04f, trap.getZ());

        Quad quad = new Quad(2.1f, 2.1f);
        Geometry sigil = new Geometry("TrapSigil_" + trap.getId(), quad);
        sigil.setMaterial(trapMaterial);
        sigil.setQueueBucket(RenderQueue.Bucket.Transparent);
        sigil.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
        sigil.setLocalTranslation(-1.05f, 0f, 1.05f);
        holder.attachChild(sigil);

        PointLight light = new PointLight();
        light.setPosition(new Vector3f(trap.getX(), 0.55f, trap.getZ()));
        light.setRadius(5.5f);
        light.setColor(new ColorRGBA(1.4f, 0.25f, 0.65f, 1f));
        simpleApp.getRootNode().addLight(light);

        trapsRoot.attachChild(holder);
        trapVisuals.put(trap.getId(), new TrapVisual(holder, light));
    }

    /**
     * Removes a single trap's floor sigil and point light.
     *
     * @param trapId
     *            trap identifier
     */
    private void removeTrapVisual(int trapId) {
        TrapVisual visual = trapVisuals.remove(trapId);
        if (visual != null) {
            visual.node.removeFromParent();
            simpleApp.getRootNode().removeLight(visual.light);
        }
    }

    /**
     * Removes any rendered trap visuals that are no longer tracked by {@link GhostCompanionLogic}.
     */
    private void pruneStaleTrapVisuals() {
        Iterator<Map.Entry<Integer, TrapVisual>> it = trapVisuals.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, TrapVisual> entry = it.next();
            int id = entry.getKey();
            boolean stillTracked = false;
            for (GhostCompanionLogic.SpectralTrap trap : logic.getTraps()) {
                if (trap.getId() == id && !trap.isTriggered()) {
                    stillTracked = true;
                    break;
                }
            }
            if (!stillTracked) {
                entry.getValue().node.removeFromParent();
                simpleApp.getRootNode().removeLight(entry.getValue().light);
                it.remove();
            }
        }
    }

    /**
     * Removes all trap visuals and lights from the scene graph.
     */
    private void clearAllTrapVisuals() {
        for (TrapVisual visual : trapVisuals.values()) {
            visual.node.removeFromParent();
            if (simpleApp != null) {
                simpleApp.getRootNode().removeLight(visual.light);
            }
        }
        trapVisuals.clear();
        trapsRoot.detachAllChildren();
    }
}
