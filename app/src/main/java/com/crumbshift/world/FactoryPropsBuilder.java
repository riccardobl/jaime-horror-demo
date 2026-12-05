package com.crumbshift.world;

import com.jme3.asset.AssetManager;
import com.jme3.bullet.BulletAppState;
import com.jme3.bullet.collision.shapes.BoxCollisionShape;
import com.jme3.bullet.collision.shapes.CompoundCollisionShape;
import com.jme3.bullet.collision.shapes.CylinderCollisionShape;
import com.jme3.bullet.control.RigidBodyControl;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.scene.shape.Sphere;
import com.jme3.util.mikktspace.MikktspaceTangentGenerator;
import java.util.List;

/**
 * Package-private builder that enriches the factory with industrial shelves, overhead pipes, safety hazard
 * trim, detailed 3D chocolate-chip biscuits, and movable physics-driven barrels, crates, and canisters.
 */
final class FactoryPropsBuilder {

    /**
     * Runtime handle for a movable dynamic physics prop in the factory.
     */
    static final class DynamicProp {
        private final String id;
        private final Node visualNode;
        private final RigidBodyControl body;
        private final Vector3f initialPos;
        private final Quaternion initialRot;
        private final float pushRadius;

        DynamicProp(String id, Node visualNode, RigidBodyControl body, Vector3f initialPos,
                Quaternion initialRot, float pushRadius) {
            this.id = id;
            this.visualNode = visualNode;
            this.body = body;
            this.initialPos = initialPos.clone();
            this.initialRot = initialRot.clone();
            this.pushRadius = pushRadius;
        }

        /**
         * Returns the prop identifier.
         *
         * @return prop id
         */
        String getId() {
            return id;
        }

        /**
         * Returns the physics rigid body of this movable prop.
         *
         * @return rigid body control
         */
        RigidBodyControl getBody() {
            return body;
        }

        /**
         * Returns the effective collision push radius in meters.
         *
         * @return radius in meters
         */
        float getPushRadius() {
            return pushRadius;
        }

        /**
         * Restores the prop to its initial spawn transform and clears velocities.
         */
        void reset() {
            body.setLinearVelocity(Vector3f.ZERO);
            body.setAngularVelocity(Vector3f.ZERO);
            body.setPhysicsLocation(initialPos);
            body.setPhysicsRotation(initialRot);
            body.activate();
        }

        /**
         * Detaches the prop visual and removes its rigid body from physics.
         *
         * @param bulletState
         *            active bullet physics state, if still attached
         */
        void cleanup(BulletAppState bulletState) {
            if (bulletState != null && bulletState.getPhysicsSpace() != null) {
                bulletState.getPhysicsSpace().remove(body);
            }
            visualNode.removeControl(body);
            visualNode.removeFromParent();
        }
    }

    private FactoryPropsBuilder() {
    }

    /**
     * Builds static industrial factory dressing: steel storage shelves stocked with tins and flour sacks,
     * overhead pipes, and yellow-black safety hazard floor/wall trim strips.
     *
     * @param map
     *            factory grid layout
     * @param staticParent
     *            node that will be geometry-batched
     * @param collision
     *            compound static collision shape
     * @param assetManager
     *            asset manager for secondary PBR materials
     * @param steelMat
     *            rusted steel material
     * @param crateMat
     *            wooden plank material
     * @param hazardMat
     *            weathered yellow-black hazard stripe material
     */
    static void buildFactoryDressing(FactoryMap map, Node staticParent, CompoundCollisionShape collision,
            AssetManager assetManager, Material steelMat, Material crateMat, Material hazardMat) {
        Material sackMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        sackMat.setColor("BaseColor", new ColorRGBA(0.68f, 0.63f, 0.54f, 1f));
        sackMat.setFloat("Metallic", 0.0f);
        sackMat.setFloat("Roughness", 0.94f);

        Material tinMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        tinMat.setColor("BaseColor", new ColorRGBA(0.62f, 0.66f, 0.68f, 1f));
        tinMat.setFloat("Metallic", 0.82f);
        tinMat.setFloat("Roughness", 0.36f);

        Material pipeMat = steelMat.clone();
        pipeMat.setColor("BaseColor", new ColorRGBA(0.45f, 0.42f, 0.38f, 1f));

        // 1. Place industrial steel storage shelves ("scaffali") along curated corridor alcoves.
        int[][] shelfSpots = { { 5, 13, 0 }, { 9, 13, 0 }, { 10, 13, 1 }, { 5, 11, 1 }, { 7, 11, 1 },
                { 3, 9, 0 }, { 9, 9, 0 }, { 5, 5, 0 }, { 9, 5, 1 }, { 3, 1, 0 }, { 9, 1, 0 }, { 11, 3, 1 } };
        for (int i = 0; i < shelfSpots.length; i++) {
            int gx = shelfSpots[i][0];
            int gz = shelfSpots[i][1];
            if (!map.isWalkable(gx, gz)) {
                continue;
            }
            // Find an adjacent wall to flush the shelf rack against.
            float yaw = findShelfWallYaw(map, gx, gz, shelfSpots[i][2] == 1);
            if (Float.isNaN(yaw)) {
                continue;
            }
            Vector3f center = map.cellToWorld(gx, gz, 0f, null);
            Vector3f forward = new Vector3f(FastMath.sin(yaw), 0f, FastMath.cos(yaw));
            Vector3f shelfPos = center.subtract(forward.mult(1.52f));
            buildShelfUnit(staticParent, collision, "Shelf_" + i, shelfPos, yaw, steelMat, crateMat, sackMat,
                    tinMat);
        }

        // 2. Overhead industrial piping running below the rafters along major halls.
        Cylinder pipeMesh = new Cylinder(6, 12, 0.11f, 0.11f, FactoryMap.CELL_SIZE, true, false);
        MikktspaceTangentGenerator.generate(pipeMesh);
        Quaternion alongX = new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y);
        for (int z = 1; z < map.getDepth() - 1; z += 2) {
            for (int x = 1; x < map.getWidth() - 1; x++) {
                if (map.isWalkable(x, z)) {
                    Vector3f pos = map.cellToWorld(x, z, FactoryMap.CEILING_HEIGHT - 0.55f, null);
                    Geometry pipe = new Geometry("Pipe_" + x + "_" + z, pipeMesh);
                    pipe.setMaterial(pipeMat);
                    pipe.setLocalRotation(alongX);
                    pipe.setLocalTranslation(pos.x, pos.y, pos.z - 1.55f);
                    staticParent.attachChild(pipe);
                }
            }
        }

        // 3. Weathered yellow-black industrial safety hazard baseboard trim along the loading dock & exit
        // bay.
        Box trimX = new Box(FactoryMap.CELL_SIZE * 0.5f, 0.14f, 0.04f);
        trimX.scaleTextureCoordinates(new Vector2f(3.0f, 0.35f));
        MikktspaceTangentGenerator.generate(trimX);
        for (int x = 2; x <= 12; x++) {
            if (!map.isWalkable(x, 13)) {
                continue;
            }
            Vector3f pos = map.cellToWorld(x, 13, 0.14f, null);
            if (map.isWall(x, 14)) {
                Geometry southTrim = new Geometry("HazardSouth_" + x, trimX);
                southTrim.setMaterial(hazardMat);
                southTrim.setLocalTranslation(pos.x, 0.14f, pos.z + 1.95f);
                staticParent.attachChild(southTrim);
            }
            if (map.isWall(x, 12)) {
                Geometry northTrim = new Geometry("HazardNorth_" + x, trimX);
                northTrim.setMaterial(hazardMat);
                northTrim.setLocalTranslation(pos.x, 0.14f, pos.z - 1.95f);
                staticParent.attachChild(northTrim);
            }
        }

        // Hazard threshold strip right in front of the Exit Gate.
        FactoryMap.Placement gate = map.getExitGate();
        Vector3f gateCenter = map.cellToWorld(gate.getGridX(), gate.getGridZ(), 0.015f, null);
        Box gateStrip = new Box(1.45f, 0.015f, 0.38f);
        gateStrip.scaleTextureCoordinates(new Vector2f(3.0f, 0.6f));
        MikktspaceTangentGenerator.generate(gateStrip);
        Geometry stripGeo = new Geometry("GateHazardStrip", gateStrip);
        stripGeo.setMaterial(hazardMat);
        stripGeo.setLocalTranslation(gateCenter.x - 0.5f, 0.015f, gateCenter.z);
        stripGeo.setLocalRotation(new Quaternion().fromAngleAxis(gate.getFacingYaw(), Vector3f.UNIT_Y));
        staticParent.attachChild(stripGeo);
    }

    /**
     * Spawns movable dynamic physics objects (rusted steel oil barrels, wooden supply crates, and metal
     * biscuit canisters) that tumble and slide when pushed by the player.
     *
     * @param map
     *            factory grid layout
     * @param worldRoot
     *            live scene root
     * @param bulletState
     *            physics state receiving rigid bodies
     * @param assetManager
     *            asset manager for prop materials
     * @param steelMat
     *            rusted steel PBR material
     * @param crateMat
     *            wooden crate PBR material
     * @param hazardMat
     *            hazard stripe PBR material
     * @param outProps
     *            list populated with created dynamic props
     */
    static void buildMovablePhysicsProps(FactoryMap map, Node worldRoot, BulletAppState bulletState,
            AssetManager assetManager, Material steelMat, Material crateMat, Material hazardMat,
            List<DynamicProp> outProps) {
        Material barrelMat = steelMat.clone();
        barrelMat.setColor("BaseColor", new ColorRGBA(0.68f, 0.32f, 0.22f, 1f));

        Material tinMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        tinMat.setColor("BaseColor", new ColorRGBA(0.76f, 0.78f, 0.80f, 1f));
        tinMat.setFloat("Metallic", 0.84f);
        tinMat.setFloat("Roughness", 0.32f);

        // Curated dynamic physics props right in the opening corridor and main halls (never blocking doors).
        // Format: { gridX, gridZ, offsetX, offsetZ, kind (0=barrel, 1=smallCrate, 2=biscuitTin) }
        float[][] specs = { { 6, 13, 1.35f, 1.05f, 0 }, // Rusted red oil barrel right near player start!
                { 7, 13, 0.85f, 0.95f, 1 }, // Pushable wooden supply crate near start!
                { 7, 13, -0.55f, 1.10f, 2 }, // Loose metal biscuit tin on the floor!
                { 9, 13, 0.40f, -0.80f, 0 }, // Oil barrel down loading dock
                { 4, 13, 0.50f, 0.85f, 1 }, // Crate west of start
                { 6, 11, -1.05f, 0.70f, 0 }, // Barrel near central summoning circle
                { 6, 11, 1.10f, -0.70f, 2 }, // Tin canister near summoning circle
                { 7, 9, 0.85f, 0.65f, 1 }, // Central factory hall crate
                { 5, 9, -0.80f, -0.65f, 0 }, // Central factory hall barrel
                { 7, 5, 0.70f, -0.75f, 1 }, // Upper factory crate
                { 9, 5, -0.60f, 0.70f, 0 } // Upper factory barrel
        };

        for (int i = 0; i < specs.length; i++) {
            int gx = (int) specs[i][0];
            int gz = (int) specs[i][1];
            if (!map.isWalkable(gx, gz)) {
                continue;
            }
            Vector3f base = map.cellToWorld(gx, gz, 0f, null);
            float wx = base.x + specs[i][2];
            float wz = base.z + specs[i][3];
            int kind = (int) specs[i][4];

            Node propNode = new Node("DynamicProp_" + i);
            RigidBodyControl body;
            Vector3f spawnPos;
            float pushRadius;

            if (kind == 0) {
                // Movable rusted steel oil drum with hazard band.
                float rad = 0.34f;
                float height = 0.96f;
                Cylinder cyl = new Cylinder(8, 16, rad, rad, height, true, false);
                MikktspaceTangentGenerator.generate(cyl);
                Geometry drum = new Geometry("Barrel_" + i, cyl);
                drum.setMaterial(barrelMat);
                drum.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
                propNode.attachChild(drum);

                Cylinder band = new Cylinder(4, 16, rad + 0.012f, rad + 0.012f, 0.16f, true, false);
                MikktspaceTangentGenerator.generate(band);
                Geometry bandGeo = new Geometry("BarrelBand_" + i, band);
                bandGeo.setMaterial(hazardMat);
                bandGeo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
                propNode.attachChild(bandGeo);

                spawnPos = new Vector3f(wx, height * 0.5f + 0.04f, wz);
                body = new RigidBodyControl(
                        new CylinderCollisionShape(new Vector3f(rad, height * 0.5f, rad), 1), 8.0f);
                pushRadius = 0.85f;
            } else if (kind == 1) {
                // Smaller movable wooden supply crate.
                float hs = 0.34f;
                Box box = new Box(hs, hs, hs);
                MikktspaceTangentGenerator.generate(box);
                Geometry crate = new Geometry("MovableCrate_" + i, box);
                crate.setMaterial(crateMat);
                propNode.attachChild(crate);

                spawnPos = new Vector3f(wx, hs + 0.04f, wz);
                body = new RigidBodyControl(new BoxCollisionShape(new Vector3f(hs, hs, hs)), 5.0f);
                pushRadius = 0.82f;
            } else {
                // Lightweight pushable metallic biscuit tin canister.
                float rad = 0.22f;
                float height = 0.38f;
                Cylinder cyl = new Cylinder(6, 14, rad, rad, height, true, false);
                MikktspaceTangentGenerator.generate(cyl);
                Geometry tin = new Geometry("TinCanister_" + i, cyl);
                tin.setMaterial(tinMat);
                tin.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X));
                propNode.attachChild(tin);

                spawnPos = new Vector3f(wx, height * 0.5f + 0.04f, wz);
                body = new RigidBodyControl(
                        new CylinderCollisionShape(new Vector3f(rad, height * 0.5f, rad), 1), 2.2f);
                pushRadius = 0.72f;
            }

            propNode.setLocalTranslation(spawnPos);
            propNode.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
            body.setFriction(0.76f);
            body.setDamping(0.32f, 0.42f);
            body.setRestitution(0.18f);
            propNode.addControl(body);
            worldRoot.attachChild(propNode);

            if (bulletState != null && bulletState.getPhysicsSpace() != null) {
                bulletState.getPhysicsSpace().add(body);
            }
            outProps.add(
                    new DynamicProp("prop-" + i, propNode, body, spawnPos, Quaternion.IDENTITY, pushRadius));
        }
    }

    /**
     * Builds a rich multi-part 3D chocolate-chip biscuit stack with 3D raised chocolate chunks and scattered
     * crumbs resting on an embossed circular metal tray.
     *
     * @param id
     *            unique biscuit placement ID
     * @param assetManager
     *            asset manager for dark cocoa chunk material
     * @param biscuitMat
     *            golden biscuit PBR material
     * @return visual node containing the detailed 3D biscuit stack
     */
    static Node createDetailedBiscuitNode(String id, AssetManager assetManager, Material biscuitMat) {
        Material chocolateMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
        chocolateMat.setColor("BaseColor", new ColorRGBA(0.13f, 0.07f, 0.04f, 1f));
        chocolateMat.setFloat("Metallic", 0.04f);
        chocolateMat.setFloat("Roughness", 0.38f);

        Node root = new Node("Biscuit_" + id);
        Quaternion flatUp = new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X);

        // Main lower baked biscuit body (beveled two-tier disc for hand-baked silhouette).
        Cylinder baseDisc = new Cylinder(6, 20, 0.25f, 0.23f, 0.065f, true, false);
        MikktspaceTangentGenerator.generate(baseDisc);
        Geometry lower = new Geometry("BiscuitLower_" + id, baseDisc);
        lower.setMaterial(biscuitMat);
        lower.setLocalRotation(flatUp);
        root.attachChild(lower);

        // Slightly tilted second biscuit stacked on top.
        Cylinder topDisc = new Cylinder(6, 20, 0.22f, 0.20f, 0.058f, true, false);
        MikktspaceTangentGenerator.generate(topDisc);
        Geometry upper = new Geometry("BiscuitUpper_" + id, topDisc);
        upper.setMaterial(biscuitMat);
        upper.setLocalRotation(new Quaternion().fromAngles(FastMath.HALF_PI + 0.08f, 0.3f, -0.06f));
        upper.setLocalTranslation(0.04f, 0.056f, -0.02f);
        root.attachChild(upper);

        // 3D raised dark chocolate chunks studded visibly across both biscuits.
        Box chunkMesh = new Box(0.032f, 0.022f, 0.028f);
        float[][] chipOffsets = { { -0.04f, 0.092f, 0.02f }, { 0.09f, 0.088f, -0.07f },
                { 0.02f, 0.095f, -0.11f }, { 0.13f, 0.086f, 0.04f }, { -0.08f, 0.085f, -0.08f },
                { -0.15f, 0.036f, 0.09f }, { 0.16f, 0.035f, 0.12f }, { -0.13f, 0.034f, -0.12f } };
        for (int c = 0; c < chipOffsets.length; c++) {
            Geometry chip = new Geometry("ChocChip_" + id + "_" + c, chunkMesh);
            chip.setMaterial(chocolateMat);
            chip.setLocalTranslation(chipOffsets[c][0], chipOffsets[c][1], chipOffsets[c][2]);
            chip.setLocalRotation(new Quaternion().fromAngles(0.2f * c, 0.7f * c, 0.15f * c));
            root.attachChild(chip);
        }

        // Small scattered golden crumbs on the tray beside the biscuit.
        Sphere crumbMesh = new Sphere(6, 6, 0.022f);
        float[][] crumbOffsets = { { -0.22f, -0.02f, 0.14f }, { 0.23f, -0.02f, -0.11f },
                { 0.19f, -0.02f, 0.18f } };
        for (int k = 0; k < crumbOffsets.length; k++) {
            Geometry crumb = new Geometry("Crumb_" + id + "_" + k, crumbMesh);
            crumb.setMaterial(biscuitMat);
            crumb.setLocalTranslation(crumbOffsets[k][0], crumbOffsets[k][1], crumbOffsets[k][2]);
            root.attachChild(crumb);
        }

        return root;
    }

    /**
     * Finds a backing wall adjacent to the given cell and returns the shelf facing yaw.
     *
     * @param map
     *            factory grid
     * @param gx
     *            cell column
     * @param gz
     *            cell row
     * @param preferAlternate
     *            true to prefer opposite wall side if available
     * @return facing yaw in radians, or NaN if no wall touches this cell
     */
    private static float findShelfWallYaw(FactoryMap map, int gx, int gz, boolean preferAlternate) {
        if (!preferAlternate) {
            if (map.isWall(gx, gz - 1)) {
                return 0f;
            }
            if (map.isWall(gx, gz + 1)) {
                return FastMath.PI;
            }
        } else {
            if (map.isWall(gx, gz + 1)) {
                return FastMath.PI;
            }
            if (map.isWall(gx, gz - 1)) {
                return 0f;
            }
        }
        if (map.isWall(gx - 1, gz)) {
            return FastMath.HALF_PI;
        }
        if (map.isWall(gx + 1, gz)) {
            return -FastMath.HALF_PI;
        }
        return Float.NaN;
    }

    /**
     * Builds a 3-tier industrial steel shelving rack stocked with biscuit tins and flour sacks.
     *
     * @param staticParent
     *            parent node for batching
     * @param collision
     *            static physics compound collider
     * @param name
     *            base node name
     * @param pos
     *            world position on floor
     * @param yaw
     *            facing yaw around Y
     * @param steelMat
     *            rusted steel frame material
     * @param woodMat
     *            shelf plank material
     * @param sackMat
     *            burlap flour sack material
     * @param tinMat
     *            metallic canister material
     */
    private static void buildShelfUnit(Node staticParent, CompoundCollisionShape collision, String name,
            Vector3f pos, float yaw, Material steelMat, Material woodMat, Material sackMat, Material tinMat) {
        Node rack = new Node(name);
        rack.setLocalTranslation(pos);
        rack.setLocalRotation(new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Y));

        // Four vertical steel angle posts.
        float[][] posts = { { -0.78f, -0.28f }, { 0.78f, -0.28f }, { -0.78f, 0.28f }, { 0.78f, 0.28f } };
        for (int p = 0; p < posts.length; p++) {
            attachBox(rack, name + "_Post_" + p, 0.04f, 1.12f, 0.04f, posts[p][0], 1.12f, posts[p][1],
                    steelMat);
        }

        // Three horizontal wooden-planked shelves.
        float[] shelfHeights = { 0.32f, 1.05f, 1.78f };
        for (int s = 0; s < shelfHeights.length; s++) {
            attachBox(rack, name + "_Deck_" + s, 0.80f, 0.035f, 0.30f, 0f, shelfHeights[s], 0f, woodMat);
        }

        // Stock shelves with burlap flour sacks, wooden ingredient boxes, and metallic biscuit tins.
        attachBox(rack, name + "_Sack1", 0.24f, 0.16f, 0.18f, -0.42f, 0.51f, 0f, sackMat);
        attachBox(rack, name + "_Sack2", 0.22f, 0.15f, 0.18f, -0.35f, 0.78f, -0.02f, sackMat);
        attachBox(rack, name + "_Box1", 0.24f, 0.22f, 0.20f, 0.35f, 0.57f, 0f, woodMat);

        Cylinder tinMesh = new Cylinder(6, 12, 0.12f, 0.12f, 0.24f, true, false);
        MikktspaceTangentGenerator.generate(tinMesh);
        Quaternion upright = new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_X);
        float[] tinXs = { -0.45f, -0.15f, 0.18f, 0.50f };
        for (int t = 0; t < tinXs.length; t++) {
            Geometry tin = new Geometry(name + "_Tin_" + t, tinMesh);
            tin.setMaterial(tinMat);
            tin.setLocalRotation(upright);
            tin.setLocalTranslation(tinXs[t], 1.20f, (t % 2 == 0) ? 0.04f : -0.04f);
            rack.attachChild(tin);
        }
        attachBox(rack, name + "_TopCrate", 0.30f, 0.19f, 0.22f, -0.22f, 2.00f, 0f, woodMat);
        attachBox(rack, name + "_TopSack", 0.25f, 0.15f, 0.18f, 0.36f, 1.96f, 0f, sackMat);

        staticParent.attachChild(rack);

        // Register a static physics box collider matching the rack orientation.
        boolean rotated90 = Math.abs(FastMath.sin(yaw)) > 0.7f;
        Vector3f halfExtents = rotated90 ? new Vector3f(0.32f, 1.12f, 0.82f)
                                         : new Vector3f(0.82f, 1.12f, 0.32f);
        collision.addChildShape(new BoxCollisionShape(halfExtents), new Vector3f(pos.x, 1.12f, pos.z));
    }

    /**
     * Attaches a tangent-generated box geometry to a parent node.
     *
     * @param parent
     *            parent node
     * @param name
     *            geometry name
     * @param hx
     *            half extent X
     * @param hy
     *            half extent Y
     * @param hz
     *            half extent Z
     * @param x
     *            local X
     * @param y
     *            local Y
     * @param z
     *            local Z
     * @param mat
     *            material
     */
    private static void attachBox(Node parent, String name, float hx, float hy, float hz, float x, float y,
            float z, Material mat) {
        Box box = new Box(hx, hy, hz);
        MikktspaceTangentGenerator.generate(box);
        Geometry geo = new Geometry(name, box);
        geo.setMaterial(mat);
        geo.setLocalTranslation(x, y, z);
        parent.attachChild(geo);
    }
}
