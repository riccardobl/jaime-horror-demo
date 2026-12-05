package com.crumbshift;

import com.crumbshift.ai.MonsterBrain;
import com.crumbshift.gameplay.SurvivalRules;
import com.crumbshift.spirit.GhostCompanionLogic;
import com.crumbshift.world.FactoryMap;
import com.jme3.math.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Deterministic unit tests for Jaime's Horror core map navigation, monster stealth AI, fickle ghost
 * companion, and survival rules.
 */
final class CrumbShiftSimulationTest {

    @Test
    void factoryMapConnectivityAndLineOfSight() {
        FactoryMap map = FactoryMap.createDefault();
        Vector3f start = map.getPlayerStartWorld();
        Vector3f monster = map.getMonsterStartWorld();
        assertTrue(map.isWalkable(map.worldToGridX(start.x), map.worldToGridZ(start.z)));
        assertTrue(map.isWalkable(map.worldToGridX(monster.x), map.worldToGridZ(monster.z)));
        assertTrue(map.getLockers().size() >= 6, "Factory should provide multiple hiding lockers");
        assertTrue(map.getSummoningCircles().size() >= 3, "Factory should provide summoning circles");
        assertEquals(3, map.getBreakers().size(), "Factory should have 3 power breakers");
        assertTrue(map.getBiscuits().size() >= 10, "Factory should scatter biscuits for survival");

        // Verify BFS finds a valid neighbor step from monster spawn toward player spawn.
        int startGx = map.worldToGridX(monster.x);
        int startGz = map.worldToGridZ(monster.z);
        int goalGx = map.worldToGridX(start.x);
        int goalGz = map.worldToGridZ(start.z);
        int[] step = map.nextStepToward(startGx, startGz, goalGx, goalGz);
        assertTrue(map.isWalkable(step[0], step[1]));
        assertFalse(step[0] == startGx && step[1] == startGz);

        // Walls must block line of sight across solid blocks.
        Vector3f cellA = map.cellToWorld(1, 1, 0f, null);
        Vector3f cellB = map.cellToWorld(3, 3, 0f, null);
        assertFalse(map.hasLineOfSight(cellA.x, cellA.z, cellB.x, cellB.z));
    }

    @Test
    void monsterHuntsExposedPlayerAndIgnoresUnseenLockerHiding() {
        FactoryMap map = FactoryMap.createDefault();
        MonsterBrain brain = new MonsterBrain(map);
        assertEquals(MonsterBrain.Mode.PATROL, brain.getMode());

        // Exposed player within direct sight in the same open horizontal corridor triggers CHASE.
        Vector3f mPos = brain.getPosition();
        brain.update(0.1f, mPos.x + 2.5f, mPos.z, false, true);
        assertEquals(MonsterBrain.Mode.CHASE, brain.getMode());

        // Reset and verify hiding in a locker out of sight prevents capture even if monster passes close.
        brain.reset();
        brain.notifyPlayerEnteredLocker(100f, 100f);
        brain.update(0.1f, mPos.x, mPos.z + 0.5f, true, false);
        assertFalse(brain.hasCaughtPlayer(), "Monster must not catch player hidden unseen in locker");

        // Sound investigation diverts patrolling monster toward noise source.
        brain.reset();
        brain.hearNoise(mPos.x, mPos.z + 6.0f, 15.0f);
        assertEquals(MonsterBrain.Mode.INVESTIGATE, brain.getMode());
    }

    @Test
    void ghostPointsToMonsterDropsTrapsAndVanishes() {
        FactoryMap map = FactoryMap.createDefault();
        Vector3f start = map.getPlayerStartWorld();
        GhostCompanionLogic ghost = new GhostCompanionLogic(map, 12345L);
        assertTrue(ghost.summon(start.x, start.z));
        assertTrue(ghost.isActive());
        assertFalse(ghost.summon(start.x, start.z), "Cannot summon a second ghost while active");

        // Monster directly ahead along +Z while player faces +Z must report AHEAD.
        GhostCompanionLogic.TickEvents first = ghost.update(0.5f, start.x, start.z, 0f, 1f, false, start.x,
                start.z + 18f);
        assertTrue(ghost.getRelativeMonsterHint().startsWith("AHEAD"));
        assertTrue(first.isWhisperUpdated());

        // Advance several ticks and confirm the ghost orbits at a wide distance away from the player.
        float maxObservedOrbitDist = 0f;
        GhostCompanionLogic.SpectralTrap droppedTrap = null;
        boolean evilLaughVanished = false;
        boolean vanished = false;
        for (int i = 0; i < 65; i++) {
            GhostCompanionLogic.TickEvents ev = ghost.update(0.5f, start.x, start.z, 1f, 0f, false,
                    start.x + 25f, start.z);
            if (ghost.isActive()) {
                Vector3f gPos = ghost.getGhostPosition();
                float dist = (float) Math.hypot(gPos.x - start.x, gPos.z - start.z);
                if (dist > maxObservedOrbitDist) {
                    maxObservedOrbitDist = dist;
                }
            }
            if (ev.isDroppedTrap() && droppedTrap == null) {
                droppedTrap = ev.getNewTrap();
                evilLaughVanished = ev.isEvilLaughVanished();
            }
            if (ev.isVanished()) {
                vanished = true;
                break;
            }
        }
        assertTrue(maxObservedOrbitDist > 2.2f,
                "Ghost should float in a wide orbit rather than clinging to player");
        assertNotNull(droppedTrap, "Ghost should drop a mischievous trap in front of player's feet");
        assertTrue(evilLaughVanished, "Ghost should emit an evil laugh and immediately vanish on betrayal");
        assertTrue(vanished, "Ghost should disappear after betrayal or active duration");
        assertFalse(ghost.isActive());

        // Stepping on the armed trap after grace delay snaps it.
        GhostCompanionLogic.TickEvents snapEvent = ghost.update(2.0f, droppedTrap.getX(), droppedTrap.getZ(),
                1f, 0f, false, start.x + 25f, start.z);
        if (!snapEvent.isSnappedTrap()) {
            snapEvent = ghost.update(0.5f, droppedTrap.getX(), droppedTrap.getZ(), 1f, 0f, false,
                    start.x + 25f, start.z);
        }
        assertTrue(snapEvent.isSnappedTrap(), "Stepping onto an armed spectral trap should trigger it");
    }

    @Test
    void ghostRescuesPlayerToSafeRoomWhenMonsterClosesIn() {
        FactoryMap map = FactoryMap.createDefault();
        Vector3f start = map.getPlayerStartWorld();
        GhostCompanionLogic ghost = new GhostCompanionLogic(map, 999L);
        assertTrue(ghost.summon(start.x, start.z));

        // Monster closing within emergency rescue threshold triggers spectral snatch to a distant safe cell.
        float dangerX = start.x + 3.0f;
        float dangerZ = start.z;
        GhostCompanionLogic.TickEvents ev = ghost.update(0.1f, start.x, start.z, 1f, 0f, false, dangerX,
                dangerZ);
        assertTrue(ev.isRescuedPlayer(), "Ghost should rescue exposed player when monster closes in");
        assertTrue(ev.isVanished(), "Ghost should dissipate after carrying player to safety");
        assertFalse(ghost.isActive());

        int gx = map.worldToGridX(ev.getRescueX());
        int gz = map.worldToGridZ(ev.getRescueZ());
        assertTrue(map.isWalkable(gx, gz), "Rescue destination must be a walkable factory floor cell");

        float safeDist = (float) Math.hypot(ev.getRescueX() - dangerX, ev.getRescueZ() - dangerZ);
        assertTrue(safeDist > 18.0f, "Rescue destination should carry player far away from the monster");
    }

    @Test
    void survivalRulesHungerBiscuitsBreakersAndEscape() {
        SurvivalRules rules = new SurvivalRules(3);
        rules.update(10.0f, false);
        assertTrue(rules.getHunger() < 90.0f);

        // Eating a biscuit restores hunger and increments eaten count.
        float beforeEat = rules.getHunger();
        rules.eatBiscuit();
        assertEquals(1, rules.getBiscuitsEaten());
        assertTrue(rules.getHunger() > beforeEat);

        // Exit remains locked until all 3 breakers are pulled.
        assertFalse(rules.tryEscape());
        assertFalse(rules.pullBreaker());
        assertFalse(rules.pullBreaker());
        assertTrue(rules.pullBreaker(), "Third breaker should unlock the exit gate");
        assertTrue(rules.isExitUnlocked());
        assertTrue(rules.tryEscape());
        assertEquals(SurvivalRules.Outcome.ESCAPED, rules.getOutcome());

        // Reset and verify starvation causes STARVED outcome.
        rules.reset();
        rules.update(100.0f, true);
        assertEquals(SurvivalRules.Outcome.STARVED, rules.getOutcome());
    }
}
