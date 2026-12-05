package com.crumbshift.audio;

import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.audio.AudioData;
import com.jme3.audio.AudioNode;
import com.jme3.math.Vector3f;
import com.jme3.scene.Node;
import java.util.Random;

/**
 * Owns looping dark horror music, industrial factory ambience, footsteps, cold breath exhales, movable-prop
 * clatter, and spatialized monster audio. Gracefully degrades if the host lacks an audio output device.
 */
public final class AudioManagerState extends BaseAppState {

    private final Node audioRoot = new Node("AudioRoot");
    private final Random pitchRandom = new Random(1337L);
    private float masterVolume;
    private boolean audioAvailable = true;

    private AudioNode horrorMusic;
    private AudioNode ambience;
    private AudioNode footstep;
    private AudioNode breathExhale;
    private AudioNode propBump;
    private AudioNode biscuitCrunch;
    private AudioNode lockerDoor;
    private AudioNode flashlightClick;
    private AudioNode breakerPull;
    private AudioNode spiritSummon;
    private AudioNode spiritWhisper;
    private AudioNode trapDrop;
    private AudioNode trapSnap;
    private AudioNode monsterStep;
    private AudioNode monsterGrowl;
    private AudioNode gateUnlock;
    private AudioNode caughtSting;

    /**
     * Creates an audio manager with the given initial master volume.
     *
     * @param initialVolume
     *            master volume in [0, 1]
     */
    public AudioManagerState(float initialVolume) {
        this.masterVolume = initialVolume;
    }

    @Override
    protected void initialize(Application app) {
        SimpleApplication simpleApp = (SimpleApplication) app;
        AssetManager assetManager = app.getAssetManager();
        simpleApp.getRootNode().attachChild(audioRoot);

        if (app.getAudioRenderer() == null) {
            audioAvailable = false;
            return;
        }

        try {
            horrorMusic = loadNonPositional(assetManager, "Sounds/horror_music.wav", true, 0.36f);
            ambience = loadNonPositional(assetManager, "Sounds/factory_ambience.wav", true, 0.28f);
            footstep = loadNonPositional(assetManager, "Sounds/footstep.wav", false, 0.40f);
            breathExhale = loadNonPositional(assetManager, "Sounds/breath_exhale.wav", false, 0.26f);
            propBump = loadNonPositional(assetManager, "Sounds/prop_bump.wav", false, 0.65f);
            biscuitCrunch = loadNonPositional(assetManager, "Sounds/biscuit_crunch.wav", false, 0.78f);
            lockerDoor = loadNonPositional(assetManager, "Sounds/locker_door.wav", false, 0.68f);
            flashlightClick = loadNonPositional(assetManager, "Sounds/flashlight_click.wav", false, 0.55f);
            breakerPull = loadNonPositional(assetManager, "Sounds/breaker_pull.wav", false, 0.82f);
            spiritSummon = loadNonPositional(assetManager, "Sounds/spirit_summon.wav", false, 0.75f);
            spiritWhisper = loadNonPositional(assetManager, "Sounds/spirit_whisper.wav", false, 0.58f);
            trapDrop = loadNonPositional(assetManager, "Sounds/trap_drop.wav", false, 0.68f);
            trapSnap = loadNonPositional(assetManager, "Sounds/trap_snap.wav", false, 0.92f);
            gateUnlock = loadNonPositional(assetManager, "Sounds/gate_unlock.wav", false, 0.88f);
            caughtSting = loadNonPositional(assetManager, "Sounds/caught_sting.wav", false, 0.95f);

            monsterStep = loadPositional(assetManager, "Sounds/monster_step.wav", 0.95f, 2.8f, 28f);
            monsterGrowl = loadPositional(assetManager, "Sounds/monster_growl.wav", 1.0f, 3.2f, 32f);
            applyMasterVolume();
            startHorrorMusic();
        } catch (RuntimeException ex) {
            audioAvailable = false;
        }
    }

    @Override
    protected void cleanup(Application app) {
        stopAmbience();
        stopHorrorMusic();
        audioRoot.removeFromParent();
        audioRoot.detachAllChildren();
    }

    @Override
    protected void onEnable() {
        // Playback transitions are controlled explicitly by gameplay/menu states.
    }

    @Override
    protected void onDisable() {
        stopAmbience();
    }

    /**
     * Creates and attaches a buffered non-positional sound effect.
     *
     * @param assetManager
     *            asset manager loading the WAV
     * @param path
     *            relative asset path under Sounds/
     * @param looping
     *            true for looping ambience or music
     * @param baseGain
     *            base gain before master volume scaling
     * @return configured audio node
     */
    private AudioNode loadNonPositional(AssetManager assetManager, String path, boolean looping,
            float baseGain) {
        AudioNode node = new AudioNode(assetManager, path, AudioData.DataType.Buffer);
        node.setPositional(false);
        node.setLooping(looping);
        node.setUserData("baseGain", baseGain);
        node.setVolume(baseGain * masterVolume);
        audioRoot.attachChild(node);
        return node;
    }

    /**
     * Creates and attaches a mono positional 3D sound source.
     *
     * @param assetManager
     *            asset manager loading the WAV
     * @param path
     *            relative asset path under Sounds/
     * @param baseGain
     *            base gain before master volume scaling
     * @param refDistance
     *            distance at which attenuation begins
     * @param maxDistance
     *            maximum audible radius
     * @return configured spatial audio node
     */
    private AudioNode loadPositional(AssetManager assetManager, String path, float baseGain,
            float refDistance, float maxDistance) {
        AudioNode node = new AudioNode(assetManager, path, AudioData.DataType.Buffer);
        node.setPositional(true);
        node.setLooping(false);
        node.setRefDistance(refDistance);
        node.setMaxDistance(maxDistance);
        node.setUserData("baseGain", baseGain);
        node.setVolume(baseGain * masterVolume);
        audioRoot.attachChild(node);
        return node;
    }

    /**
     * Updates the master volume and rescales every managed audio node.
     *
     * @param volume
     *            master volume scalar in [0, 1]
     */
    public void setMasterVolume(float volume) {
        this.masterVolume = Math.max(0f, Math.min(1f, volume));
        applyMasterVolume();
    }

    /**
     * Reapplies {@code masterVolume} to all loaded sound nodes.
     */
    private void applyMasterVolume() {
        if (!audioAvailable) {
            return;
        }
        AudioNode[] nodes = { horrorMusic, ambience, footstep, breathExhale, propBump, biscuitCrunch,
                lockerDoor, flashlightClick, breakerPull, spiritSummon, spiritWhisper, trapDrop, trapSnap,
                monsterStep, monsterGrowl, gateUnlock, caughtSting };
        for (AudioNode node : nodes) {
            if (node != null) {
                Float baseGain = node.getUserData("baseGain");
                float gain = (baseGain != null) ? baseGain : 1f;
                node.setVolume(gain * masterVolume);
            }
        }
    }

    /**
     * Starts looping dark horror music.
     */
    public void startHorrorMusic() {
        if (audioAvailable && horrorMusic != null) {
            try {
                horrorMusic.play();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Stops looping dark horror music.
     */
    public void stopHorrorMusic() {
        if (audioAvailable && horrorMusic != null) {
            try {
                horrorMusic.stop();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Starts looping factory ambience and horror soundtrack when entering gameplay.
     */
    public void startAmbience() {
        startHorrorMusic();
        if (audioAvailable && ambience != null) {
            try {
                ambience.play();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Stops looping factory ambience when returning to menus or exiting.
     */
    public void stopAmbience() {
        if (audioAvailable && ambience != null) {
            try {
                ambience.stop();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Plays a single non-positional sound instance safely.
     *
     * @param node
     *            target sound node
     */
    private void playOneShot(AudioNode node) {
        if (audioAvailable && node != null && masterVolume > 0.001f) {
            try {
                node.playInstance();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Plays a player footstep sound with slight organic pitch variation.
     */
    public void playFootstep() {
        if (audioAvailable && footstep != null && masterVolume > 0.001f) {
            footstep.setPitch(0.90f + pitchRandom.nextFloat() * 0.22f);
            playOneShot(footstep);
        }
    }

    /**
     * Plays a soft frosty breath exhale sound.
     */
    public void playBreathExhale() {
        if (audioAvailable && breathExhale != null && masterVolume > 0.001f) {
            breathExhale.setPitch(0.92f + pitchRandom.nextFloat() * 0.16f);
            playOneShot(breathExhale);
        }
    }

    /**
     * Plays a metallic/wooden clatter when bumping a movable physics prop.
     */
    public void playPropBump() {
        if (audioAvailable && propBump != null && masterVolume > 0.001f) {
            propBump.setPitch(0.85f + pitchRandom.nextFloat() * 0.30f);
            playOneShot(propBump);
        }
    }

    /**
     * Plays a biscuit eating crunch.
     */
    public void playBiscuitCrunch() {
        playOneShot(biscuitCrunch);
    }

    /**
     * Plays the steel locker door creak and latch clunk.
     */
    public void playLockerDoor() {
        playOneShot(lockerDoor);
    }

    /**
     * Plays the flashlight toggle click.
     */
    public void playFlashlightClick() {
        playOneShot(flashlightClick);
    }

    /**
     * Plays the heavy breaker switch pull sound.
     */
    public void playBreakerPull() {
        playOneShot(breakerPull);
    }

    /**
     * Plays the ethereal spirit summoning shimmer.
     */
    public void playSpiritSummon() {
        playOneShot(spiritSummon);
    }

    /**
     * Plays the soft directional whisper chime.
     */
    public void playSpiritWhisper() {
        playOneShot(spiritWhisper);
    }

    /**
     * Plays the mischievous sound when the ghost drops a spectral trap.
     */
    public void playTrapDrop() {
        playOneShot(trapDrop);
    }

    /**
     * Plays the sharp snare snap and alert chime when a trap is triggered.
     */
    public void playTrapSnap() {
        playOneShot(trapSnap);
    }

    /**
     * Plays the exit gate unlock chime.
     */
    public void playGateUnlock() {
        playOneShot(gateUnlock);
    }

    /**
     * Plays the horror sting when the monster catches the player.
     */
    public void playCaughtSting() {
        playOneShot(caughtSting);
    }

    /**
     * Plays a spatialized heavy monster footstep at the given world position.
     *
     * @param worldPos
     *            monster world coordinates
     */
    public void playMonsterStepAt(Vector3f worldPos) {
        if (audioAvailable && monsterStep != null && masterVolume > 0.001f) {
            try {
                monsterStep.setLocalTranslation(worldPos.x, 0.5f, worldPos.z);
                monsterStep.setPitch(0.86f + pitchRandom.nextFloat() * 0.18f);
                monsterStep.playInstance();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }

    /**
     * Plays a spatialized monster growl at the given world position.
     *
     * @param worldPos
     *            monster world coordinates
     */
    public void playMonsterGrowlAt(Vector3f worldPos) {
        if (audioAvailable && monsterGrowl != null && masterVolume > 0.001f) {
            try {
                monsterGrowl.setLocalTranslation(worldPos.x, 1.6f, worldPos.z);
                monsterGrowl.setPitch(0.88f + pitchRandom.nextFloat() * 0.20f);
                monsterGrowl.playInstance();
            } catch (RuntimeException ignored) {
                audioAvailable = false;
            }
        }
    }
}
