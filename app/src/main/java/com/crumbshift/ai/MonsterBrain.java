package com.crumbshift.ai;

import com.crumbshift.world.FactoryMap;
import com.jme3.math.Vector3f;
import java.util.List;

/**
 * Deterministic AI controller for the factory stalking monster. Tracks patrol routes, visual spotting, sound
 * investigation, locker stealth, and pursuit navigation using grid pathfinding.
 */
public final class MonsterBrain {

    /**
     * Behavioral states of the stalking monster.
     */
    public enum Mode {
        PATROL, INVESTIGATE, CHASE, SEARCH
    }

    private static final float PATROL_SPEED = 2.65f;
    private static final float INVESTIGATE_SPEED = 3.75f;
    private static final float CHASE_SPEED = 4.45f;
    private static final float VISION_RANGE_FLASHLIGHT_ON = 16.5f;
    private static final float VISION_RANGE_FLASHLIGHT_OFF = 7.5f;
    private static final float CATCH_DISTANCE = 1.35f;
    private static final float SEARCH_DURATION = 5.0f;
    private static final float LOCKER_SEEN_RANGE = 8.5f;

    private final FactoryMap map;
    private final Vector3f position = new Vector3f();
    private final Vector3f targetWorld = new Vector3f();
    private final Vector3f stepWorld = new Vector3f();
    private final Vector3f facingDirection = new Vector3f(0f, 0f, 1f);

    private Mode mode = Mode.PATROL;
    private int patrolIndex = 0;
    private float searchTimer = 0f;
    private boolean sawPlayerEnterLocker = false;
    private boolean caughtPlayer = false;
    private boolean justSpottedPlayer = false;

    /**
     * Creates a new monster AI anchored to the given factory map.
     *
     * @param map
     *            factory layout used for navigation and line-of-sight checks
     */
    public MonsterBrain(FactoryMap map) {
        this.map = map;
        reset();
    }

    /**
     * Resets the monster back to its spawn cell and initial patrol state.
     */
    public void reset() {
        Vector3f spawn = map.getMonsterStartWorld();
        position.set(spawn);
        mode = Mode.PATROL;
        patrolIndex = 0;
        searchTimer = 0f;
        sawPlayerEnterLocker = false;
        caughtPlayer = false;
        justSpottedPlayer = false;
        facingDirection.set(0f, 0f, 1f);
        assignCurrentPatrolTarget();
    }

    /**
     * Alerts the monster to a noise event (sprint, breaker pull, or snapped spirit trap).
     *
     * @param noiseX
     *            world X coordinate of the noise source
     * @param noiseZ
     *            world Z coordinate of the noise source
     * @param hearingRadius
     *            maximum distance at which the monster can hear this sound
     */
    public void hearNoise(float noiseX, float noiseZ, float hearingRadius) {
        float dist = (float) Math.hypot(noiseX - position.x, noiseZ - position.z);
        if (dist > hearingRadius) {
            return;
        }
        // Only divert if not already actively chasing a visible player.
        if (mode != Mode.CHASE) {
            mode = Mode.INVESTIGATE;
            targetWorld.set(noiseX, 0f, noiseZ);
            searchTimer = SEARCH_DURATION;
        }
    }

    /**
     * Notifies the AI that the player just climbed into a locker at the given position. If the monster
     * currently has close unobstructed sight, it remembers the hiding spot.
     *
     * @param playerX
     *            world X coordinate where the player entered the locker
     * @param playerZ
     *            world Z coordinate where the player entered the locker
     */
    public void notifyPlayerEnteredLocker(float playerX, float playerZ) {
        float dist = (float) Math.hypot(playerX - position.x, playerZ - position.z);
        boolean visible = dist <= LOCKER_SEEN_RANGE
                && map.hasLineOfSight(position.x, position.z, playerX, playerZ);
        if (visible) {
            sawPlayerEnterLocker = true;
            mode = Mode.INVESTIGATE;
            targetWorld.set(playerX, 0f, playerZ);
            searchTimer = SEARCH_DURATION;
        } else {
            sawPlayerEnterLocker = false;
        }
    }

    /**
     * Advances monster perception, state transitions, and movement for one simulation step.
     *
     * @param tpf
     *            elapsed time in seconds
     * @param playerX
     *            player world X coordinate
     * @param playerZ
     *            player world Z coordinate
     * @param playerHidden
     *            true when the player is hidden inside a locker
     * @param flashlightOn
     *            true when the player's flashlight is illuminating the corridor
     */
    public void update(float tpf, float playerX, float playerZ, boolean playerHidden, boolean flashlightOn) {
        justSpottedPlayer = false;
        if (caughtPlayer) {
            return;
        }

        if (!playerHidden) {
            sawPlayerEnterLocker = false;
        }

        float distToPlayer = (float) Math.hypot(playerX - position.x, playerZ - position.z);
        float visionRange = flashlightOn ? VISION_RANGE_FLASHLIGHT_ON : VISION_RANGE_FLASHLIGHT_OFF;
        boolean canSeePlayer = !playerHidden && distToPlayer <= visionRange
                && map.hasLineOfSight(position.x, position.z, playerX, playerZ);

        // Update state machine based on line of sight and timers.
        if (canSeePlayer) {
            if (mode != Mode.CHASE) {
                justSpottedPlayer = true;
            }
            mode = Mode.CHASE;
            targetWorld.set(playerX, 0f, playerZ);
            searchTimer = SEARCH_DURATION;
        } else if (mode == Mode.CHASE) {
            // Lost visual contact: keep rushing to last known position to investigate.
            mode = Mode.INVESTIGATE;
            searchTimer = SEARCH_DURATION;
        }

        // Check capture condition when player is exposed or was seen hiding in the locker.
        if (distToPlayer <= CATCH_DISTANCE && (!playerHidden || sawPlayerEnterLocker)) {
            caughtPlayer = true;
            return;
        }

        // Advance along grid path toward current target.
        float speed = selectSpeed();
        moveTowardTarget(tpf, speed);

        // Handle arrival at current navigation goal.
        float distToTarget = (float) Math.hypot(targetWorld.x - position.x, targetWorld.z - position.z);
        if (distToTarget < 0.7f) {
            if (mode == Mode.PATROL) {
                advancePatrolWaypoint();
            } else if (mode == Mode.INVESTIGATE) {
                mode = Mode.SEARCH;
                searchTimer = SEARCH_DURATION;
            } else if (mode == Mode.SEARCH) {
                searchTimer -= tpf;
                if (searchTimer <= 0f) {
                    sawPlayerEnterLocker = false;
                    mode = Mode.PATROL;
                    advancePatrolWaypoint();
                }
            }
        } else if (mode == Mode.SEARCH) {
            searchTimer -= tpf;
            if (searchTimer <= 0f) {
                sawPlayerEnterLocker = false;
                mode = Mode.PATROL;
                advancePatrolWaypoint();
            }
        }
    }

    /**
     * Selects movement speed corresponding to the active AI mode.
     *
     * @return speed in meters per second
     */
    private float selectSpeed() {
        if (mode == Mode.CHASE) {
            return CHASE_SPEED;
        }
        if (mode == Mode.INVESTIGATE) {
            return INVESTIGATE_SPEED;
        }
        if (mode == Mode.SEARCH) {
            return PATROL_SPEED * 0.6f;
        }
        return PATROL_SPEED;
    }

    /**
     * Moves the monster along the shortest navigable factory corridor toward {@code targetWorld}.
     *
     * @param tpf
     *            elapsed frame seconds
     * @param speed
     *            movement speed in meters per second
     */
    private void moveTowardTarget(float tpf, float speed) {
        int currentGx = map.worldToGridX(position.x);
        int currentGz = map.worldToGridZ(position.z);
        int goalGx = map.worldToGridX(targetWorld.x);
        int goalGz = map.worldToGridZ(targetWorld.z);

        // Move straight when already in the target cell; otherwise follow BFS step cell center.
        if (currentGx == goalGx && currentGz == goalGz) {
            stepWorld.set(targetWorld.x, 0f, targetWorld.z);
        } else {
            int[] nextCell = map.nextStepToward(currentGx, currentGz, goalGx, goalGz);
            map.cellToWorld(nextCell[0], nextCell[1], 0f, stepWorld);
        }

        float dx = stepWorld.x - position.x;
        float dz = stepWorld.z - position.z;
        float dist = (float) Math.hypot(dx, dz);
        if (dist < 0.001f) {
            return;
        }

        float invDist = 1f / dist;
        float dirX = dx * invDist;
        float dirZ = dz * invDist;
        facingDirection.set(dirX, 0f, dirZ);

        float move = Math.min(dist, speed * tpf);
        position.x += dirX * move;
        position.z += dirZ * move;
    }

    /**
     * Advances to the next patrol waypoint in cyclic order.
     */
    private void advancePatrolWaypoint() {
        List<int[]> waypoints = map.getPatrolWaypoints();
        if (waypoints.isEmpty()) {
            return;
        }
        patrolIndex = (patrolIndex + 1) % waypoints.size();
        assignCurrentPatrolTarget();
    }

    /**
     * Sets {@code targetWorld} to the center of the active patrol waypoint cell.
     */
    private void assignCurrentPatrolTarget() {
        List<int[]> waypoints = map.getPatrolWaypoints();
        if (waypoints.isEmpty()) {
            targetWorld.set(position);
            return;
        }
        int[] cell = waypoints.get(patrolIndex);
        map.cellToWorld(cell[0], cell[1], 0f, targetWorld);
    }

    /**
     * Returns the monster's current world position.
     *
     * @return live position vector on the floor plane
     */
    public Vector3f getPosition() {
        return position;
    }

    /**
     * Returns the monster's normalized horizontal facing vector.
     *
     * @return facing direction vector
     */
    public Vector3f getFacingDirection() {
        return facingDirection;
    }

    /**
     * Returns the current behavioral mode.
     *
     * @return active mode
     */
    public Mode getMode() {
        return mode;
    }

    /**
     * Returns whether the monster caught the player.
     *
     * @return true if the player has been caught
     */
    public boolean hasCaughtPlayer() {
        return caughtPlayer;
    }

    /**
     * Returns whether the monster transitioned into chase mode during the most recent update.
     *
     * @return true if the player was newly spotted on this tick
     */
    public boolean didJustSpotPlayer() {
        return justSpottedPlayer;
    }
}
