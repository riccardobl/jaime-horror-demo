package com.crumbshift.world;

import com.jme3.math.Vector3f;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;

/**
 * Tile-based layout of the dark biscuit factory, including walkable rooms, interactive placements, grid
 * line-of-sight queries, and BFS pathfinding.
 */
public final class FactoryMap {

    /**
     * Width and depth of a single factory grid cell in world meters.
     */
    public static final float CELL_SIZE = 4.0f;

    /**
     * Ceiling height of factory rooms and corridors in world meters.
     */
    public static final float CEILING_HEIGHT = 4.8f;

    /**
     * Placement descriptor for an interactive object anchored to a grid cell.
     */
    public static final class Placement {
        private final String id;
        private final int gridX;
        private final int gridZ;
        private final float facingYaw;

        /**
         * Creates an immutable placement record.
         *
         * @param id
         *            unique identifier for the object
         * @param gridX
         *            grid column index along world X
         * @param gridZ
         *            grid row index along world Z
         * @param facingYaw
         *            orientation around world Y in radians
         */
        public Placement(String id, int gridX, int gridZ, float facingYaw) {
            this.id = id;
            this.gridX = gridX;
            this.gridZ = gridZ;
            this.facingYaw = facingYaw;
        }

        /**
         * Returns the unique identifier of this placement.
         *
         * @return placement identifier
         */
        public String getId() {
            return id;
        }

        /**
         * Returns the grid X column index.
         *
         * @return column index
         */
        public int getGridX() {
            return gridX;
        }

        /**
         * Returns the grid Z row index.
         *
         * @return row index
         */
        public int getGridZ() {
            return gridZ;
        }

        /**
         * Returns the yaw angle around the vertical Y axis in radians.
         *
         * @return yaw angle in radians
         */
        public float getFacingYaw() {
            return facingYaw;
        }
    }

    /**
     * Legend for the default 15x15 dark biscuit factory layout: '#' solid concrete wall, '.' walkable
     * corridor/floor, 'P' player start, 'M' monster start, 'G' exit gate alcove, 'L' locker cell, 'C'
     * summoning circle, 'K' power breaker, 'B' biscuit crate, 'E' emergency light corridor.
     */
    private static final String[] DEFAULT_LAYOUT = { "###############", "#K..L..#..B..K#", "#.##.#.#.#.##.#",
            "#B.#.C...#.#.B#", "#.##.###.#.##.#", "#..L..B..L..B.#", "###.##.#.##.###", "#B..#..M..#..C#",
            "###.#.###.#.###", "#L.B..B...B..L#", "#.##.##.##.##.#", "#L.#..C..#.#.B#", "#.##.#.#.#.##.#",
            "#K.B..P.L..B.G#", "###############" };

    private static final int[] DIR_X = { 1, -1, 0, 0 };
    private static final int[] DIR_Z = { 0, 0, 1, -1 };

    private final int width;
    private final int depth;
    private final boolean[][] walls;
    private final int playerStartX;
    private final int playerStartZ;
    private final int monsterStartX;
    private final int monsterStartZ;
    private final Placement exitGate;
    private final List<Placement> lockers;
    private final List<Placement> summoningCircles;
    private final List<Placement> breakers;
    private final List<Placement> biscuits;
    private final List<int[]> patrolWaypoints;

    /**
     * Creates the default factory map used by Jaime's Horror.
     *
     * @return configured factory map instance
     */
    public static FactoryMap createDefault() {
        return new FactoryMap(DEFAULT_LAYOUT);
    }

    /**
     * Parses a rectangular ASCII grid into a walkable factory map.
     *
     * @param rows
     *            non-empty array of equal-length map strings
     */
    public FactoryMap(String[] rows) {
        this.depth = rows.length;
        this.width = rows[0].length();
        this.walls = new boolean[width][depth];

        int pStartX = 1;
        int pStartZ = 1;
        int mStartX = width - 2;
        int mStartZ = depth - 2;
        Placement gate = new Placement("exit-gate", width - 2, depth - 2, 0f);
        List<Placement> lockerList = new ArrayList<>();
        List<Placement> circleList = new ArrayList<>();
        List<Placement> breakerList = new ArrayList<>();
        List<Placement> biscuitList = new ArrayList<>();
        List<int[]> waypoints = new ArrayList<>();

        // First pass: mark walls and identify spawn markers.
        for (int z = 0; z < depth; z++) {
            String row = rows[z];
            for (int x = 0; x < width; x++) {
                char cell = row.charAt(x);
                walls[x][z] = (cell == '#');
            }
        }

        // Second pass: place interactive elements with wall-aware facing angles.
        int lockerCount = 0;
        int circleCount = 0;
        int breakerCount = 0;
        int biscuitCount = 0;
        for (int z = 0; z < depth; z++) {
            String row = rows[z];
            for (int x = 0; x < width; x++) {
                char cell = row.charAt(x);
                if (cell == 'P') {
                    pStartX = x;
                    pStartZ = z;
                } else if (cell == 'M') {
                    mStartX = x;
                    mStartZ = z;
                } else if (cell == 'G') {
                    gate = new Placement("exit-gate", x, z, computeOpenFacingYaw(x, z));
                } else if (cell == 'L') {
                    lockerCount++;
                    lockerList.add(new Placement("locker-" + lockerCount, x, z, computeWallBackYaw(x, z)));
                } else if (cell == 'C') {
                    circleCount++;
                    circleList.add(new Placement("circle-" + circleCount, x, z, 0f));
                } else if (cell == 'K') {
                    breakerCount++;
                    breakerList.add(new Placement("breaker-" + breakerCount, x, z, computeWallBackYaw(x, z)));
                } else if (cell == 'B') {
                    biscuitCount++;
                    biscuitList.add(new Placement("biscuit-" + biscuitCount, x, z, 0f));
                }
            }
        }

        // Place a welcome biscuit one tile east of the player along the starting sightline.
        if (isWalkable(pStartX + 1, pStartZ)) {
            biscuitCount++;
            biscuitList.add(0, new Placement("biscuit-start", pStartX + 1, pStartZ, 0f));
        }

        // Build diverse patrol waypoints spanning all wings of the factory.
        int[][] candidateWaypoints = { { 1, 1 }, { 13, 1 }, { 7, 5 }, { 1, 9 }, { 13, 9 }, { 7, 7 }, { 5, 3 },
                { 9, 11 }, { 1, 13 }, { 11, 13 } };
        for (int[] candidate : candidateWaypoints) {
            if (isWalkable(candidate[0], candidate[1])) {
                waypoints.add(candidate);
            }
        }

        this.playerStartX = pStartX;
        this.playerStartZ = pStartZ;
        this.monsterStartX = mStartX;
        this.monsterStartZ = mStartZ;
        this.exitGate = gate;
        this.lockers = Collections.unmodifiableList(lockerList);
        this.summoningCircles = Collections.unmodifiableList(circleList);
        this.breakers = Collections.unmodifiableList(breakerList);
        this.biscuits = Collections.unmodifiableList(biscuitList);
        this.patrolWaypoints = Collections.unmodifiableList(waypoints);
    }

    /**
     * Returns the yaw angle pointing away from an adjacent wall so props sit flush against walls.
     *
     * @param x
     *            grid column index
     * @param z
     *            grid row index
     * @return yaw angle in radians (0 faces +Z, PI faces -Z, PI/2 faces +X, -PI/2 faces -X)
     */
    private float computeWallBackYaw(int x, int z) {
        if (isWall(x, z - 1)) {
            return 0f;
        }
        if (isWall(x, z + 1)) {
            return (float) Math.PI;
        }
        if (isWall(x - 1, z)) {
            return (float) (Math.PI * 0.5);
        }
        if (isWall(x + 1, z)) {
            return (float) (-Math.PI * 0.5);
        }
        return 0f;
    }

    /**
     * Returns the yaw angle facing toward an adjacent walkable corridor cell.
     *
     * @param x
     *            grid column index
     * @param z
     *            grid row index
     * @return yaw angle in radians
     */
    private float computeOpenFacingYaw(int x, int z) {
        if (isWalkable(x - 1, z)) {
            return (float) (-Math.PI * 0.5);
        }
        if (isWalkable(x + 1, z)) {
            return (float) (Math.PI * 0.5);
        }
        if (isWalkable(x, z - 1)) {
            return (float) Math.PI;
        }
        return 0f;
    }

    /**
     * Returns the number of columns along the world X axis.
     *
     * @return grid width in cells
     */
    public int getWidth() {
        return width;
    }

    /**
     * Returns the number of rows along the world Z axis.
     *
     * @return grid depth in cells
     */
    public int getDepth() {
        return depth;
    }

    /**
     * Checks whether the specified grid cell is out of bounds or occupied by a wall.
     *
     * @param x
     *            grid column index
     * @param z
     *            grid row index
     * @return true if the cell is solid or outside map bounds
     */
    public boolean isWall(int x, int z) {
        if (x < 0 || x >= width || z < 0 || z >= depth) {
            return true;
        }
        return walls[x][z];
    }

    /**
     * Checks whether the specified grid cell is inside bounds and walkable.
     *
     * @param x
     *            grid column index
     * @param z
     *            grid row index
     * @return true if the cell is open floor
     */
    public boolean isWalkable(int x, int z) {
        return !isWall(x, z);
    }

    /**
     * Converts a grid cell coordinate to its world-space center position.
     *
     * @param gridX
     *            grid column index
     * @param gridZ
     *            grid row index
     * @param y
     *            vertical world coordinate in meters
     * @param store
     *            destination vector to populate, or null to allocate a new vector
     * @return world-space position at the center of the cell
     */
    public Vector3f cellToWorld(int gridX, int gridZ, float y, Vector3f store) {
        Vector3f target = (store != null) ? store : new Vector3f();
        float worldX = (gridX + 0.5f) * CELL_SIZE;
        float worldZ = (gridZ + 0.5f) * CELL_SIZE;
        return target.set(worldX, y, worldZ);
    }

    /**
     * Converts a world-space X coordinate into its grid column index.
     *
     * @param worldX
     *            world X coordinate in meters
     * @return grid column index clamped to map bounds
     */
    public int worldToGridX(float worldX) {
        int col = (int) Math.floor(worldX / CELL_SIZE);
        return Math.max(0, Math.min(width - 1, col));
    }

    /**
     * Converts a world-space Z coordinate into its grid row index.
     *
     * @param worldZ
     *            world Z coordinate in meters
     * @return grid row index clamped to map bounds
     */
    public int worldToGridZ(float worldZ) {
        int row = (int) Math.floor(worldZ / CELL_SIZE);
        return Math.max(0, Math.min(depth - 1, row));
    }

    /**
     * Returns the player's starting position in world coordinates.
     *
     * @return starting position on the floor plane
     */
    public Vector3f getPlayerStartWorld() {
        return cellToWorld(playerStartX, playerStartZ, 0f, null);
    }

    /**
     * Returns the monster's starting position in world coordinates.
     *
     * @return starting position on the floor plane
     */
    public Vector3f getMonsterStartWorld() {
        return cellToWorld(monsterStartX, monsterStartZ, 0f, null);
    }

    /**
     * Returns the exit gate placement.
     *
     * @return exit gate placement descriptor
     */
    public Placement getExitGate() {
        return exitGate;
    }

    /**
     * Returns all locker placements on the map.
     *
     * @return unmodifiable list of locker placements
     */
    public List<Placement> getLockers() {
        return lockers;
    }

    /**
     * Returns all mystical summoning circle placements on the map.
     *
     * @return unmodifiable list of summoning circle placements
     */
    public List<Placement> getSummoningCircles() {
        return summoningCircles;
    }

    /**
     * Returns all power breaker placements on the map.
     *
     * @return unmodifiable list of breaker placements
     */
    public List<Placement> getBreakers() {
        return breakers;
    }

    /**
     * Returns all biscuit placements on the map.
     *
     * @return unmodifiable list of biscuit placements
     */
    public List<Placement> getBiscuits() {
        return biscuits;
    }

    /**
     * Returns the patrol waypoint cells for the monster.
     *
     * @return unmodifiable list of {@code [gridX, gridZ]} waypoint pairs
     */
    public List<int[]> getPatrolWaypoints() {
        return patrolWaypoints;
    }

    /**
     * Tests unobstructed 2D line of sight between two world positions by stepping along the segment.
     *
     * @param fromX
     *            origin world X coordinate
     * @param fromZ
     *            origin world Z coordinate
     * @param toX
     *            target world X coordinate
     * @param toZ
     *            target world Z coordinate
     * @return true if no wall cell intersects the segment between origin and target
     */
    public boolean hasLineOfSight(float fromX, float fromZ, float toX, float toZ) {
        float dx = toX - fromX;
        float dz = toZ - fromZ;
        float distance = (float) Math.hypot(dx, dz);
        if (distance < 0.05f) {
            return true;
        }

        // Sample every 0.35m along the segment so corners cannot be seen through.
        int steps = Math.max(2, (int) Math.ceil(distance / 0.35f));
        for (int i = 1; i < steps; i++) {
            float fraction = (float) i / (float) steps;
            float sampleX = fromX + dx * fraction;
            float sampleZ = fromZ + dz * fraction;
            int gx = (int) Math.floor(sampleX / CELL_SIZE);
            int gz = (int) Math.floor(sampleZ / CELL_SIZE);
            if (isWall(gx, gz)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Computes the next grid cell along a shortest 4-connected BFS path from start to goal.
     *
     * @param startX
     *            starting grid column
     * @param startZ
     *            starting grid row
     * @param goalX
     *            target grid column
     * @param goalZ
     *            target grid row
     * @return {@code [nextX, nextZ]} step toward the goal, or {@code [startX, startZ]} if unreachable or
     *         arrived
     */
    public int[] nextStepToward(int startX, int startZ, int goalX, int goalZ) {
        if ((startX == goalX && startZ == goalZ) || isWall(goalX, goalZ)) {
            return new int[] { startX, startZ };
        }

        boolean[][] visited = new boolean[width][depth];
        int[][] parentX = new int[width][depth];
        int[][] parentZ = new int[width][depth];
        Queue<int[]> frontier = new ArrayDeque<>();

        visited[startX][startZ] = true;
        parentX[startX][startZ] = -1;
        parentZ[startX][startZ] = -1;
        frontier.add(new int[] { startX, startZ });

        // Expand outward from the start cell until the goal cell is reached.
        boolean found = false;
        while (!frontier.isEmpty()) {
            int[] current = frontier.poll();
            int cx = current[0];
            int cz = current[1];
            if (cx == goalX && cz == goalZ) {
                found = true;
                break;
            }
            for (int d = 0; d < 4; d++) {
                int nx = cx + DIR_X[d];
                int nz = cz + DIR_Z[d];
                if (isWalkable(nx, nz) && !visited[nx][nz]) {
                    visited[nx][nz] = true;
                    parentX[nx][nz] = cx;
                    parentZ[nx][nz] = cz;
                    frontier.add(new int[] { nx, nz });
                }
            }
        }

        if (!found) {
            return new int[] { startX, startZ };
        }

        // Backtrack from goal to find the immediate child of the starting cell.
        int traceX = goalX;
        int traceZ = goalZ;
        while (parentX[traceX][traceZ] != startX || parentZ[traceX][traceZ] != startZ) {
            int px = parentX[traceX][traceZ];
            int pz = parentZ[traceX][traceZ];
            if (px < 0 || pz < 0) {
                return new int[] { startX, startZ };
            }
            traceX = px;
            traceZ = pz;
        }
        return new int[] { traceX, traceZ };
    }

    /**
     * Finds the walkable factory cell center farthest from the specified danger position, used when the
     * summoned spirit rescues the player from a nearby monster.
     *
     * @param dangerX
     *            monster world X coordinate
     * @param dangerZ
     *            monster world Z coordinate
     * @return world coordinates on the floor plane at a safe walkable cell center
     */
    public Vector3f findSafestWalkableCell(float dangerX, float dangerZ) {
        int bestX = playerStartX;
        int bestZ = playerStartZ;
        float bestDistSq = -1f;
        Vector3f probe = new Vector3f();
        for (int z = 1; z < depth - 1; z++) {
            for (int x = 1; x < width - 1; x++) {
                if (!isWalkable(x, z)) {
                    continue;
                }
                cellToWorld(x, z, 0f, probe);
                float dx = probe.x - dangerX;
                float dz = probe.z - dangerZ;
                float distSq = dx * dx + dz * dz;
                if (distSq > bestDistSq) {
                    bestDistSq = distSq;
                    bestX = x;
                    bestZ = z;
                }
            }
        }
        return cellToWorld(bestX, bestZ, 0f, null);
    }
}
