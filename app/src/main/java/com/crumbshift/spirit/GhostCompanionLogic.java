package com.crumbshift.spirit;

import com.jme3.math.Vector3f;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure simulation logic for the summoned fickle ghost companion. The spirit follows the player for a limited
 * duration, points toward the monster's current location so the player can move the opposite way, and
 * occasionally drops mischievous spectral snare traps.
 */
public final class GhostCompanionLogic {

    /**
     * Represents a spectral snare trap dropped by the mischievous ghost.
     */
    public static final class SpectralTrap {
        private final int id;
        private final float x;
        private final float z;
        private float armTimer;
        private boolean triggered;

        /**
         * Creates a new trap at the given floor coordinates.
         *
         * @param id
         *            unique trap sequence id
         * @param x
         *            world X coordinate
         * @param z
         *            world Z coordinate
         * @param armDelay
         *            grace period in seconds before the trap can snap
         */
        public SpectralTrap(int id, float x, float z, float armDelay) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.armTimer = armDelay;
            this.triggered = false;
        }

        /**
         * Returns the trap's unique ID.
         *
         * @return trap identifier
         */
        public int getId() {
            return id;
        }

        /**
         * Returns the trap world X coordinate.
         *
         * @return world X coordinate in meters
         */
        public float getX() {
            return x;
        }

        /**
         * Returns the trap world Z coordinate.
         *
         * @return world Z coordinate in meters
         */
        public float getZ() {
            return z;
        }

        /**
         * Returns true once the arming grace delay has expired and the trap has not yet snapped.
         *
         * @return true if armed
         */
        public boolean isArmed() {
            return armTimer <= 0f && !triggered;
        }

        /**
         * Returns true if the trap has already been triggered by the player.
         *
         * @return true if triggered
         */
        public boolean isTriggered() {
            return triggered;
        }
    }

    /**
     * Events emitted by a single simulation tick for visual and audio feedback.
     */
    public static final class TickEvents {
        private boolean droppedTrap;
        private SpectralTrap newTrap;
        private boolean snappedTrap;
        private SpectralTrap triggeredTrap;
        private boolean vanished;
        private boolean whisperUpdated;

        /**
         * Returns true if the ghost dropped a new trap on this tick.
         *
         * @return true when a trap was created
         */
        public boolean isDroppedTrap() {
            return droppedTrap;
        }

        /**
         * Returns the newly dropped trap, or null if none was created.
         *
         * @return new trap instance or null
         */
        public SpectralTrap getNewTrap() {
            return newTrap;
        }

        /**
         * Returns true if the player stepped into an armed trap on this tick.
         *
         * @return true when a trap snapped
         */
        public boolean isSnappedTrap() {
            return snappedTrap;
        }

        /**
         * Returns the trap that snapped on this tick, or null.
         *
         * @return triggered trap or null
         */
        public SpectralTrap getTriggeredTrap() {
            return triggeredTrap;
        }

        /**
         * Returns true if the ghost's active duration expired on this tick.
         *
         * @return true when the ghost vanished
         */
        public boolean isVanished() {
            return vanished;
        }

        /**
         * Returns true if the ghost emitted a fresh directional hint cue on this tick.
         *
         * @return true on periodic whisper cue
         */
        public boolean isWhisperUpdated() {
            return whisperUpdated;
        }
    }

    /**
     * Duration in seconds that a summoned ghost stays active before vanishing.
     */
    public static final float ACTIVE_DURATION = 28.0f;

    /**
     * Cooldown in seconds before a summoning circle can be reused.
     */
    public static final float CIRCLE_COOLDOWN = 20.0f;

    /**
     * Duration in seconds that a snapped spectral snare slows/roots the player.
     */
    public static final float TRAP_ROOT_DURATION = 3.5f;

    private static final float TRAP_ARM_DELAY = 1.4f;
    private static final float TRAP_TRIGGER_RADIUS = 1.15f;
    private static final float TRAP_CHECK_INTERVAL = 5.5f;
    private static final float TRAP_DROP_PROBABILITY = 0.45f;
    private static final float WHISPER_INTERVAL = 4.0f;
    private static final int MAX_ACTIVE_TRAPS = 5;

    private final Random random;
    private final List<SpectralTrap> traps = new ArrayList<>();
    private final Vector3f ghostPosition = new Vector3f();
    private final Vector3f directionToMonster = new Vector3f(0f, 0f, 1f);
    private final TickEvents reusableEvents = new TickEvents();

    private boolean active = false;
    private float remainingDuration = 0f;
    private float trapCheckTimer = 0f;
    private float whisperTimer = 0f;
    private int trapsDroppedThisSummon = 0;
    private int nextTrapId = 1;
    private int summonCount = 0;
    private String relativeMonsterHint = "";

    /**
     * Creates a new ghost companion simulation with a deterministic random source.
     *
     * @param seed
     *            random seed controlling mischievous trap decisions
     */
    public GhostCompanionLogic(long seed) {
        this.random = new Random(seed);
    }

    /**
     * Resets the ghost and clears all traps for a new game session.
     */
    public void reset() {
        active = false;
        remainingDuration = 0f;
        trapCheckTimer = 0f;
        whisperTimer = 0f;
        trapsDroppedThisSummon = 0;
        summonCount = 0;
        relativeMonsterHint = "";
        traps.clear();
    }

    /**
     * Summons the ghost near the given circle coordinates if no ghost is already active.
     *
     * @param spawnX
     *            summoning circle world X
     * @param spawnZ
     *            summoning circle world Z
     * @return true if the summoning succeeded
     */
    public boolean summon(float spawnX, float spawnZ) {
        if (active) {
            return false;
        }
        active = true;
        remainingDuration = ACTIVE_DURATION;
        trapCheckTimer = TRAP_CHECK_INTERVAL;
        whisperTimer = 0.25f;
        trapsDroppedThisSummon = 0;
        summonCount++;
        ghostPosition.set(spawnX, 1.4f, spawnZ);
        return true;
    }

    /**
     * Updates the ghost's follow motion, monster direction hint, mischievous trap drops, and player collision
     * against armed floor traps.
     *
     * @param tpf
     *            elapsed time in seconds
     * @param playerX
     *            player world X coordinate
     * @param playerZ
     *            player world Z coordinate
     * @param playerForwardX
     *            player horizontal look vector X
     * @param playerForwardZ
     *            player horizontal look vector Z
     * @param playerHidden
     *            true when player is hidden inside a locker
     * @param monsterX
     *            monster world X coordinate
     * @param monsterZ
     *            monster world Z coordinate
     * @return tick events describing trap drops, snaps, whispers, or vanishing
     */
    public TickEvents update(float tpf, float playerX, float playerZ, float playerForwardX,
            float playerForwardZ, boolean playerHidden, float monsterX, float monsterZ) {
        reusableEvents.droppedTrap = false;
        reusableEvents.newTrap = null;
        reusableEvents.snappedTrap = false;
        reusableEvents.triggeredTrap = null;
        reusableEvents.vanished = false;
        reusableEvents.whisperUpdated = false;

        // Always update existing floor traps even after the ghost has vanished.
        for (int i = 0; i < traps.size(); i++) {
            SpectralTrap trap = traps.get(i);
            if (trap.triggered) {
                continue;
            }
            if (trap.armTimer > 0f) {
                trap.armTimer = Math.max(0f, trap.armTimer - tpf);
            } else if (!playerHidden) {
                float dist = (float) Math.hypot(playerX - trap.x, playerZ - trap.z);
                if (dist <= TRAP_TRIGGER_RADIUS) {
                    trap.triggered = true;
                    reusableEvents.snappedTrap = true;
                    reusableEvents.triggeredTrap = trap;
                }
            }
        }

        if (!active) {
            return reusableEvents;
        }

        // Count down active spirit duration and vanish when expired.
        remainingDuration -= tpf;
        if (remainingDuration <= 0f) {
            active = false;
            remainingDuration = 0f;
            relativeMonsterHint = "";
            reusableEvents.vanished = true;
            return reusableEvents;
        }

        // Smoothly follow slightly ahead-right or trailing the player so the ghost stays visible.
        float targetX = playerX - playerForwardX * 1.4f + (-playerForwardZ) * 1.1f;
        float targetZ = playerZ - playerForwardZ * 1.4f + playerForwardX * 1.1f;
        float followFactor = Math.min(1f, tpf * 2.8f);
        ghostPosition.x += (targetX - ghostPosition.x) * followFactor;
        ghostPosition.z += (targetZ - ghostPosition.z) * followFactor;

        // Compute normalized world direction from player to monster and human-readable hint.
        float toMx = monsterX - playerX;
        float toMz = monsterZ - playerZ;
        float mDist = (float) Math.hypot(toMx, toMz);
        if (mDist > 0.01f) {
            directionToMonster.set(toMx / mDist, 0f, toMz / mDist);
        }
        relativeMonsterHint = describeRelativeDirection(playerForwardX, playerForwardZ, toMx, toMz, mDist);

        // Periodic whisper cue so the player notices updated warnings.
        whisperTimer -= tpf;
        if (whisperTimer <= 0f) {
            whisperTimer = WHISPER_INTERVAL;
            reusableEvents.whisperUpdated = true;
        }

        // Mischievous trap drop roll: the ghost is fickle and sometimes drops a snare behind the player.
        trapCheckTimer -= tpf;
        if (trapCheckTimer <= 0f) {
            trapCheckTimer = TRAP_CHECK_INTERVAL;
            boolean forceAtLeastOne = (trapsDroppedThisSummon == 0
                    && remainingDuration < ACTIVE_DURATION * 0.45f);
            if (!playerHidden && (forceAtLeastOne || random.nextFloat() < TRAP_DROP_PROBABILITY)) {
                SpectralTrap created = spawnTrapAt(ghostPosition.x, ghostPosition.z);
                trapsDroppedThisSummon++;
                reusableEvents.droppedTrap = true;
                reusableEvents.newTrap = created;
            }
        }

        return reusableEvents;
    }

    /**
     * Spawns a spectral snare trap, pruning the oldest trap if the maximum limit is reached.
     *
     * @param x
     *            world X coordinate
     * @param z
     *            world Z coordinate
     * @return created trap descriptor
     */
    private SpectralTrap spawnTrapAt(float x, float z) {
        if (traps.size() >= MAX_ACTIVE_TRAPS) {
            traps.remove(0);
        }
        SpectralTrap trap = new SpectralTrap(nextTrapId++, x, z, TRAP_ARM_DELAY);
        traps.add(trap);
        return trap;
    }

    /**
     * Converts the monster's relative vector into a clear directional callout so the player can head away.
     *
     * @param fwdX
     *            player horizontal forward X
     * @param fwdZ
     *            player horizontal forward Z
     * @param toMx
     *            vector from player to monster X
     * @param toMz
     *            vector from player to monster Z
     * @param distance
     *            distance in meters between player and monster
     * @return concise directional text with approximate distance
     */
    public static String describeRelativeDirection(float fwdX, float fwdZ, float toMx, float toMz,
            float distance) {
        float fwdLen = (float) Math.hypot(fwdX, fwdZ);
        if (fwdLen < 0.001f || distance < 0.05f) {
            return "RIGHT ON YOU!";
        }
        float nfX = fwdX / fwdLen;
        float nfZ = fwdZ / fwdLen;
        // Right vector in jME's right-handed Y-up coordinate frame: forward x up = (-nfZ, 0, nfX).
        float rightX = -nfZ;
        float rightZ = nfX;

        float dirX = toMx / distance;
        float dirZ = toMz / distance;
        float forwardDot = dirX * nfX + dirZ * nfZ;
        float rightDot = dirX * rightX + dirZ * rightZ;

        String sector;
        if (forwardDot > 0.65f) {
            sector = "AHEAD";
        } else if (forwardDot < -0.65f) {
            sector = "BEHIND YOU";
        } else if (rightDot > 0.65f) {
            sector = "TO YOUR RIGHT";
        } else if (rightDot < -0.65f) {
            sector = "TO YOUR LEFT";
        } else if (forwardDot >= 0f && rightDot >= 0f) {
            sector = "AHEAD-RIGHT";
        } else if (forwardDot >= 0f) {
            sector = "AHEAD-LEFT";
        } else if (rightDot >= 0f) {
            sector = "BEHIND-RIGHT";
        } else {
            sector = "BEHIND-LEFT";
        }
        int meters = Math.max(1, Math.round(distance));
        return sector + " (" + meters + "m)";
    }

    /**
     * Returns whether the ghost is currently summoned and active.
     *
     * @return true when active
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns remaining active duration in seconds.
     *
     * @return seconds before the ghost vanishes
     */
    public float getRemainingDuration() {
        return remainingDuration;
    }

    /**
     * Returns the ghost's current world position.
     *
     * @return ghost world position
     */
    public Vector3f getGhostPosition() {
        return ghostPosition;
    }

    /**
     * Returns the unit horizontal vector pointing from the player toward the monster.
     *
     * @return horizontal direction vector
     */
    public Vector3f getDirectionToMonster() {
        return directionToMonster;
    }

    /**
     * Returns the latest relative direction callout for the HUD.
     *
     * @return human-readable direction hint
     */
    public String getRelativeMonsterHint() {
        return relativeMonsterHint;
    }

    /**
     * Returns an unmodifiable view of currently tracked spectral traps.
     *
     * @return list of traps
     */
    public List<SpectralTrap> getTraps() {
        return Collections.unmodifiableList(traps);
    }

    /**
     * Returns the total number of times the player summoned the spirit this session.
     *
     * @return summon count
     */
    public int getSummonCount() {
        return summonCount;
    }
}
