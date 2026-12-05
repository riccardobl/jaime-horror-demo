package com.crumbshift.gameplay;

import com.crumbshift.ai.MonsterState;
import com.crumbshift.audio.AudioManagerState;
import com.crumbshift.player.FirstPersonControllerState;
import com.crumbshift.spirit.GhostCompanionLogic;
import com.crumbshift.spirit.GhostState;
import com.crumbshift.ui.HudState;
import com.crumbshift.world.FactoryMap;
import com.crumbshift.world.FactoryWorldState;
import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.math.Vector3f;

/**
 * Coordinates the live Jaime's Horror gameplay loop: player interactions, biscuit survival rules, locker
 * stealth, monster stalking, fickle ghost summoning and traps, HUD synchronization, and win/loss transitions.
 */
public final class GameplayModeState extends BaseAppState
        implements FirstPersonControllerState.InteractionHandler {

    /**
     * Listener invoked when a session reaches Escaped, Caught, or Starved.
     */
    public interface SessionEndListener {

        /**
         * Called once when the active session finishes.
         *
         * @param outcome
         *            terminal outcome
         * @param elapsedSeconds
         *            total run time in seconds
         * @param biscuitsEaten
         *            biscuits consumed during the run
         * @param breakersPulled
         *            breakers activated
         * @param totalBreakers
         *            total breakers required
         * @param spiritSummons
         *            number of times the spirit was summoned
         */
        void onSessionEnded(SurvivalRules.Outcome outcome, float elapsedSeconds, int biscuitsEaten,
                int breakersPulled, int totalBreakers, int spiritSummons);
    }

    private final SurvivalRules survivalRules;
    private final SessionEndListener sessionEndListener;
    private final Vector3f scratchPlayerPos = new Vector3f();
    private final Vector3f scratchPlayerForward = new Vector3f();

    private float sprintNoiseCooldown = 0f;
    private boolean sessionRunning = false;

    /**
     * Creates the gameplay mode coordinator.
     *
     * @param map
     *            factory layout used to determine required breaker count
     * @param sessionEndListener
     *            listener notified on win or loss
     */
    public GameplayModeState(FactoryMap map, SessionEndListener sessionEndListener) {
        this.survivalRules = new SurvivalRules(map.getBreakers().size());
        this.sessionEndListener = sessionEndListener;
    }

    @Override
    protected void initialize(Application app) {
        // Collaborator states are attached by Main and looked up cleanly on demand.
    }

    @Override
    protected void cleanup(Application app) {
        sessionRunning = false;
    }

    @Override
    protected void onEnable() {
        FirstPersonControllerState player = getState(FirstPersonControllerState.class);
        HudState hud = getState(HudState.class);
        AudioManagerState audio = getState(AudioManagerState.class);
        if (player != null) {
            player.setEnabled(true);
        }
        if (hud != null) {
            hud.setEnabled(true);
        }
        if (audio != null) {
            audio.startAmbience();
        }
    }

    @Override
    protected void onDisable() {
        FirstPersonControllerState player = getState(FirstPersonControllerState.class);
        HudState hud = getState(HudState.class);
        if (player != null) {
            player.setEnabled(false);
        }
        if (hud != null) {
            hud.setEnabled(false);
        }
    }

    /**
     * Resets world props, player, monster, ghost, and survival counters for a fresh session.
     */
    public void startFreshRun() {
        survivalRules.reset();
        sprintNoiseCooldown = 0f;
        sessionRunning = true;

        FactoryWorldState world = getState(FactoryWorldState.class);
        if (world != null) {
            world.resetInteractiveProps();
        }
        FirstPersonControllerState player = getState(FirstPersonControllerState.class);
        if (player != null) {
            player.resetPlayer();
        }
        MonsterState monster = getState(MonsterState.class);
        if (monster != null) {
            monster.resetMonster();
            if (Boolean.getBoolean("crumb.previewMonster") && player != null) {
                Vector3f p = player.getPlayerPosition(null);
                monster.teleportForInspection(p.x + 7.5f, p.z, -1f, 0f);
            }
        }
        GhostState ghost = getState(GhostState.class);
        if (ghost != null) {
            ghost.resetSpirit();
        }

        setEnabled(true);
        HudState hud = getState(HudState.class);
        if (hud != null) {
            hud.showAlert("Find 3 Power Breakers to unlock the Exit Gate. Eat biscuits to survive!", 5.0f,
                    false);
        }
    }

    /**
     * Returns whether an active game session is currently in progress (including when paused).
     *
     * @return true if a session has started and not ended
     */
    public boolean isSessionRunning() {
        return sessionRunning;
    }

    /**
     * Stops the current session cleanly (used when returning to the main menu).
     */
    public void abortSession() {
        sessionRunning = false;
        setEnabled(false);
        AudioManagerState audio = getState(AudioManagerState.class);
        if (audio != null) {
            audio.stopAmbience();
        }
    }

    @Override
    public void update(float tpf) {
        if (!sessionRunning || survivalRules.getOutcome() != SurvivalRules.Outcome.PLAYING) {
            return;
        }

        FirstPersonControllerState player = getState(FirstPersonControllerState.class);
        MonsterState monster = getState(MonsterState.class);
        GhostState ghost = getState(GhostState.class);
        HudState hud = getState(HudState.class);
        if (player == null || monster == null || ghost == null) {
            return;
        }

        // Advance hunger and check for starvation.
        survivalRules.update(tpf, player.isSprinting());
        if (survivalRules.getOutcome() == SurvivalRules.Outcome.STARVED) {
            finishSession(ghost.getSummonCount());
            return;
        }

        // Gather player transform and broadcast sprint footsteps to the monster.
        player.getPlayerPosition(scratchPlayerPos);
        player.getHorizontalForward(scratchPlayerForward);

        if (player.isSprinting()) {
            sprintNoiseCooldown -= tpf;
            if (sprintNoiseCooldown <= 0f) {
                sprintNoiseCooldown = 0.65f;
                monster.hearNoise(scratchPlayerPos.x, scratchPlayerPos.z, 13.5f);
            }
        }

        // Step the stalking monster and check for capture.
        monster.stepSimulation(tpf, scratchPlayerPos, player.isHidingInLocker(), player.isFlashlightOn());
        if (monster.hasCaughtPlayer()) {
            AudioManagerState audio = getState(AudioManagerState.class);
            if (audio != null) {
                audio.playCaughtSting();
            }
            survivalRules.markCaught();
            finishSession(ghost.getSummonCount());
            return;
        }

        // Step the Fickle Spirit and react to rescues, mischievous trap betrayals, snaps, and vanishing.
        GhostCompanionLogic.TickEvents ghostEvents = ghost.stepSimulation(tpf, scratchPlayerPos,
                scratchPlayerForward, player.isHidingInLocker(), monster.getMonsterPosition());

        if (ghostEvents.isRescuedPlayer()) {
            player.rescueTeleportTo(ghostEvents.getRescueX(), ghostEvents.getRescueZ());
            if (hud != null) {
                hud.showAlert(
                        "The Spirit grabbed you from the Stalker and carried you to safety before vanishing!",
                        4.2f, false);
            }
        } else if (ghostEvents.isEvilLaughVanished()) {
            if (hud != null) {
                hud.showAlert("Hehehe! The Fickle Spirit dropped a trap right at your feet and vanished!",
                        3.8f, true);
            }
        } else if (ghostEvents.isDroppedTrap() && hud != null) {
            hud.showAlert("The Fickle Spirit giggled and dropped a Spectral Snare!", 3.2f, true);
        } else if (ghostEvents.isVanished() && hud != null) {
            hud.showAlert("The Fickle Spirit drifted back into the shadows...", 2.8f, false);
        }

        if (ghostEvents.isSnappedTrap()) {
            player.applySnare(GhostCompanionLogic.TRAP_ROOT_DURATION);
            monster.hearNoise(scratchPlayerPos.x, scratchPlayerPos.z, 34.0f);
            if (hud != null) {
                hud.showAlert("SNARED BY SPIRIT TRAP! You are slowed and the monster heard the alarm!", 3.5f,
                        true);
            }
        }

        // Refresh the in-game HUD.
        if (hud != null) {
            hud.updateHud(survivalRules.getHunger(), survivalRules.getBreakersPulled(),
                    survivalRules.getTotalBreakers(), survivalRules.getBiscuitsEaten(), ghost.isActive(),
                    ghost.getRemainingDuration(), ghost.getRelativeMonsterHint(),
                    player.getCurrentTarget().getPrompt(), player.isFlashlightOn(), player.isHidingInLocker(),
                    player.isSnared());
        }
    }

    @Override
    public void onInteract(FirstPersonControllerState.InteractionTarget target) {
        if (!sessionRunning || survivalRules.getOutcome() != SurvivalRules.Outcome.PLAYING) {
            return;
        }

        FirstPersonControllerState player = getState(FirstPersonControllerState.class);
        FactoryWorldState world = getState(FactoryWorldState.class);
        MonsterState monster = getState(MonsterState.class);
        GhostState ghost = getState(GhostState.class);
        HudState hud = getState(HudState.class);
        AudioManagerState audio = getState(AudioManagerState.class);
        if (player == null || world == null || monster == null || ghost == null) {
            return;
        }

        FirstPersonControllerState.InteractionType type = target.getType();
        if (type == FirstPersonControllerState.InteractionType.LOCKER_ENTER && target.getLocker() != null) {
            player.getPlayerPosition(scratchPlayerPos);
            monster.notifyPlayerEnteredLocker(scratchPlayerPos.x, scratchPlayerPos.z);
            player.enterLocker(target.getLocker());
            if (hud != null) {
                hud.showAlert("Hidden inside locker. Hold still until the stalker passes.", 2.4f, false);
            }
        } else if (type == FirstPersonControllerState.InteractionType.LOCKER_EXIT) {
            player.exitLocker();
        } else
            if (type == FirstPersonControllerState.InteractionType.BISCUIT && target.getBiscuit() != null) {
                if (target.getBiscuit().isAvailable()) {
                    target.getBiscuit().consume();
                    survivalRules.eatBiscuit();
                    if (audio != null) {
                        audio.playBiscuitCrunch();
                    }
                    if (hud != null) {
                        hud.showAlert("Ate a factory biscuit (+35% Hunger)", 2.0f, false);
                    }
                }
            } else if (type == FirstPersonControllerState.InteractionType.SUMMON_CIRCLE
                    && target.getCircle() != null) {
                        FactoryWorldState.CircleProp circle = target.getCircle();
                        if (!circle.isReady()) {
                            if (hud != null) {
                                hud.showAlert("This summoning circle is still recharging.", 2.0f, false);
                            }
                        } else if (ghost.isActive()) {
                            if (hud != null) {
                                hud.showAlert("A Fickle Spirit is already following you!", 2.0f, false);
                            }
                        } else if (ghost.summonAt(circle.getWorldPosition())) {
                            circle.startCooldown(GhostCompanionLogic.CIRCLE_COOLDOWN);
                            if (hud != null) {
                                hud.showAlert(
                                        "Fickle Spirit summoned! Watch its pointer - and watch for its traps!",
                                        3.5f, false);
                            }
                        }
                    } else
                if (type == FirstPersonControllerState.InteractionType.BREAKER
                        && target.getBreaker() != null) {
                            FactoryWorldState.BreakerProp breaker = target.getBreaker();
                            if (!breaker.isPulled()) {
                                breaker.pull();
                                boolean unlocked = survivalRules.pullBreaker();
                                if (audio != null) {
                                    audio.playBreakerPull();
                                }
                                // Pulling a heavy breaker emits an industrial clank that can draw the
                                // stalker.
                                Vector3f bPos = breaker.getWorldPosition();
                                monster.hearNoise(bPos.x, bPos.z, 22.0f);
                                if (unlocked) {
                                    world.setExitGateUnlocked(true);
                                    if (audio != null) {
                                        audio.playGateUnlock();
                                    }
                                    if (hud != null) {
                                        hud.showAlert(
                                                "ALL 3 BREAKERS ACTIVE! The Exit Gate is OPEN - escape now!",
                                                4.5f, false);
                                    }
                                } else if (hud != null) {
                                    hud.showAlert("Breaker activated (" + survivalRules.getBreakersPulled()
                                            + "/" + survivalRules.getTotalBreakers()
                                            + ")! The clank echoed nearby...", 3.0f, false);
                                }
                            }
                        } else
                    if (type == FirstPersonControllerState.InteractionType.EXIT_GATE) {
                        if (survivalRules.tryEscape()) {
                            finishSession(ghost.getSummonCount());
                        } else if (hud != null) {
                            hud.showAlert("Exit Gate is locked! Pull all 3 Power Breakers first.", 2.5f,
                                    true);
                        }
                    }
    }

    /**
     * Completes the session, silences ambience, and reports stats to the menu coordinator.
     *
     * @param spiritSummons
     *            total spirits summoned during this run
     */
    private void finishSession(int spiritSummons) {
        sessionRunning = false;
        setEnabled(false);
        AudioManagerState audio = getState(AudioManagerState.class);
        if (audio != null) {
            audio.stopAmbience();
        }
        if (sessionEndListener != null) {
            sessionEndListener.onSessionEnded(survivalRules.getOutcome(), survivalRules.getElapsedSeconds(),
                    survivalRules.getBiscuitsEaten(), survivalRules.getBreakersPulled(),
                    survivalRules.getTotalBreakers(), spiritSummons);
        }
    }
}
