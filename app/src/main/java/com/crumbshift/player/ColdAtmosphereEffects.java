package com.crumbshift.player;

import com.crumbshift.audio.AudioManagerState;
import com.jme3.asset.AssetManager;
import com.jme3.effect.ParticleEmitter;
import com.jme3.effect.ParticleMesh;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.shape.Quad;

/**
 * Package-private manager for freezing-factory player immersion effects: rhythmic cold-breath vapor puffs
 * drifting in front of the camera and temporary alternating left/right boot footprints that fade out over
 * time.
 */
final class ColdAtmosphereEffects {

    private static final int FOOTPRINT_POOL_SIZE = 28;
    private static final float FOOTPRINT_LIFETIME = 14.0f;
    private static final float FOOTPRINT_MAX_ALPHA = 0.78f;

    private static final class FootprintSlot {
        private final Node holder;
        private final Material material;
        private final ColorRGBA tint = new ColorRGBA(0.82f, 0.90f, 0.96f, 0f);
        private float remainingLife = 0f;

        FootprintSlot(Node holder, Material material) {
            this.holder = holder;
            this.material = material;
            this.holder.setCullHint(Spatial.CullHint.Always);
        }
    }

    private final Node effectsRoot = new Node("PlayerColdEffects");
    private final FootprintSlot[] footprints = new FootprintSlot[FOOTPRINT_POOL_SIZE];
    private final Vector3f breathPosition = new Vector3f();
    private final Vector3f breathVelocity = new Vector3f();
    private final Quaternion footprintRotation = new Quaternion();

    private ParticleEmitter coldBreathEmitter;
    private int nextFootprintIndex = 0;
    private boolean rightFootNext = false;
    private float breathTimer = 1.2f;

    /**
     * Builds the cold breath particle emitter and pre-allocated footprint decal pool.
     *
     * @param assetManager
     *            asset manager loading frost mist and boot footprint textures
     * @param sceneRoot
     *            application root node
     */
    void initialize(AssetManager assetManager, Node sceneRoot) {
        // Cold breath vapor emitter using soft frosty mist sprite.
        Material breathMat = new Material(assetManager, "Common/MatDefs/Misc/Particle.j3md");
        breathMat.setTexture("Texture", assetManager.loadTexture("Textures/frost_mist.png"));
        coldBreathEmitter = new ParticleEmitter("ColdBreathVapor", ParticleMesh.Type.Triangle, 36);
        coldBreathEmitter.setMaterial(breathMat);
        coldBreathEmitter.setImagesX(1);
        coldBreathEmitter.setImagesY(1);
        coldBreathEmitter.setParticlesPerSec(0f);
        coldBreathEmitter.setStartColor(new ColorRGBA(0.84f, 0.93f, 1.0f, 0.17f));
        coldBreathEmitter.setEndColor(new ColorRGBA(0.76f, 0.88f, 0.98f, 0.0f));
        coldBreathEmitter.setStartSize(0.055f);
        coldBreathEmitter.setEndSize(0.20f);
        coldBreathEmitter.setLowLife(0.85f);
        coldBreathEmitter.setHighLife(1.35f);
        coldBreathEmitter.setGravity(0f, -0.18f, 0f);
        coldBreathEmitter.getParticleInfluencer().setVelocityVariation(0.26f);
        coldBreathEmitter.setQueueBucket(RenderQueue.Bucket.Translucent);
        effectsRoot.attachChild(coldBreathEmitter);

        // Pre-allocated pool of fading dusty/frosty boot footprint decals.
        Material basePrintMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        basePrintMat.setTexture("ColorMap", assetManager.loadTexture("Textures/boot_footprint.png"));
        basePrintMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Alpha);
        basePrintMat.getAdditionalRenderState().setDepthWrite(false);

        Quad printQuad = new Quad(0.24f, 0.44f);
        for (int i = 0; i < FOOTPRINT_POOL_SIZE; i++) {
            Material mat = basePrintMat.clone();
            mat.setColor("Color", new ColorRGBA(0.82f, 0.90f, 0.96f, 0f));
            Geometry geo = new Geometry("FootprintGeo_" + i, printQuad);
            geo.setMaterial(mat);
            geo.setQueueBucket(RenderQueue.Bucket.Transparent);
            geo.setLocalRotation(new Quaternion().fromAngleAxis(-FastMath.HALF_PI, Vector3f.UNIT_X));
            geo.setLocalTranslation(-0.12f, 0f, 0.22f);

            Node holder = new Node("Footprint_" + i);
            holder.attachChild(geo);
            effectsRoot.attachChild(holder);
            footprints[i] = new FootprintSlot(holder, mat);
        }

        sceneRoot.attachChild(effectsRoot);
    }

    /**
     * Resets breath timing and hides all active footprints for a fresh session.
     */
    void reset() {
        breathTimer = 1.1f;
        nextFootprintIndex = 0;
        rightFootNext = false;
        for (int i = 0; i < FOOTPRINT_POOL_SIZE; i++) {
            if (footprints[i] != null) {
                footprints[i].remainingLife = 0f;
                footprints[i].holder.setCullHint(Spatial.CullHint.Always);
            }
        }
        if (coldBreathEmitter != null) {
            coldBreathEmitter.killAllParticles();
        }
    }

    /**
     * Detaches all effect nodes on state cleanup.
     */
    void cleanup() {
        effectsRoot.removeFromParent();
        effectsRoot.detachAllChildren();
    }

    /**
     * Stamps an alternating left or right boot footprint onto the factory floor.
     *
     * @param playerPos
     *            player world position
     * @param moveDirX
     *            normalized horizontal travel X
     * @param moveDirZ
     *            normalized horizontal travel Z
     */
    void stampFootprint(Vector3f playerPos, float moveDirX, float moveDirZ) {
        FootprintSlot slot = footprints[nextFootprintIndex];
        nextFootprintIndex = (nextFootprintIndex + 1) % FOOTPRINT_POOL_SIZE;
        if (slot == null) {
            return;
        }

        // Offset laterally left or right from center stride line.
        float sideSign = rightFootNext ? 1f : -1f;
        rightFootNext = !rightFootNext;
        float rightX = -moveDirZ;
        float rightZ = moveDirX;
        float px = playerPos.x + rightX * (0.16f * sideSign);
        float pz = playerPos.z + rightZ * (0.16f * sideSign);

        float headingYaw = FastMath.atan2(moveDirX, moveDirZ);
        footprintRotation.fromAngleAxis(headingYaw, Vector3f.UNIT_Y);

        slot.holder.setLocalTranslation(px, 0.022f, pz);
        slot.holder.setLocalRotation(footprintRotation);
        slot.holder.setLocalScale(sideSign, 1f, 1f);
        slot.remainingLife = FOOTPRINT_LIFETIME;
        slot.tint.a = FOOTPRINT_MAX_ALPHA;
        slot.material.setColor("Color", slot.tint);
        slot.holder.setCullHint(Spatial.CullHint.Inherit);
    }

    /**
     * Updates cold-breath exhale cadence and fades active footprints smoothly.
     *
     * @param tpf
     *            elapsed frame seconds
     * @param cam
     *            active first-person camera
     * @param sprinting
     *            true when player is breathing heavily from sprinting
     * @param hiding
     *            true when hidden inside a locker
     * @param audio
     *            optional audio manager for subtle exhale sound
     */
    void update(float tpf, Camera cam, boolean sprinting, boolean hiding, AudioManagerState audio) {
        // Update cold-breath puff position below center sightline and trigger delicate frosty exhales.
        if (coldBreathEmitter != null) {
            Vector3f camLoc = cam.getLocation();
            Vector3f camDir = cam.getDirection();
            Vector3f camUp = cam.getUp();
            Vector3f camLeft = cam.getLeft();
            breathPosition.set(camLoc).addLocal(camDir.x * 0.72f, camDir.y * 0.72f, camDir.z * 0.72f)
                    .addLocal(camUp.x * -0.25f, camUp.y * -0.25f, camUp.z * -0.25f)
                    .addLocal(camLeft.x * -0.08f, camLeft.y * -0.08f, camLeft.z * -0.08f);
            coldBreathEmitter.setLocalTranslation(breathPosition);

            breathTimer -= tpf;
            if (breathTimer <= 0f) {
                breathTimer = sprinting ? 1.65f : (hiding ? 3.8f : 3.0f);
                breathVelocity.set(camDir.x * 0.85f, camDir.y * 0.35f + 0.10f, camDir.z * 0.85f);
                coldBreathEmitter.getParticleInfluencer().setInitialVelocity(breathVelocity);
                for (int p = 0; p < 3; p++) {
                    coldBreathEmitter.emitParticles(1);
                }
                if (audio != null) {
                    audio.playBreathExhale();
                }
            }
        }

        // Smoothly fade active boot footprints and hide expired ones.
        for (int i = 0; i < FOOTPRINT_POOL_SIZE; i++) {
            FootprintSlot slot = footprints[i];
            if (slot != null && slot.remainingLife > 0f) {
                slot.remainingLife -= tpf;
                if (slot.remainingLife <= 0f) {
                    slot.remainingLife = 0f;
                    slot.holder.setCullHint(Spatial.CullHint.Always);
                } else {
                    float frac = slot.remainingLife / FOOTPRINT_LIFETIME;
                    slot.tint.a = FOOTPRINT_MAX_ALPHA * frac;
                    slot.material.setColor("Color", slot.tint);
                }
            }
        }
    }
}
