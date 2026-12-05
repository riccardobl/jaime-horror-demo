package com.crumbshift.gameplay;

/**
 * Tracks core survival rules: biscuit hunger drain, eating biscuits, breaker progress, exit unlock, and
 * session outcome transitions.
 */
public final class SurvivalRules {

    /**
     * Possible outcomes of a Jaime's Horror game session.
     */
    public enum Outcome {
        PLAYING, ESCAPED, CAUGHT, STARVED
    }

    /**
     * Maximum hunger percentage (100%).
     */
    public static final float MAX_HUNGER = 100.0f;

    /**
     * Hunger restored by eating one biscuit.
     */
    public static final float BISCUIT_RESTORE = 35.0f;

    /**
     * Hunger drain per second while walking or idle.
     */
    public static final float BASE_HUNGER_DRAIN = 1.4f;

    /**
     * Hunger drain per second while sprinting.
     */
    public static final float SPRINT_HUNGER_DRAIN = 3.4f;

    private final int totalBreakers;
    private float hunger = MAX_HUNGER;
    private int breakersPulled = 0;
    private int biscuitsEaten = 0;
    private float elapsedSeconds = 0f;
    private Outcome outcome = Outcome.PLAYING;

    /**
     * Creates a new survival rules tracker.
     *
     * @param totalBreakers
     *            number of power breakers required to unlock the exit gate
     */
    public SurvivalRules(int totalBreakers) {
        this.totalBreakers = Math.max(1, totalBreakers);
    }

    /**
     * Resets all survival statistics for a fresh run.
     */
    public void reset() {
        hunger = MAX_HUNGER;
        breakersPulled = 0;
        biscuitsEaten = 0;
        elapsedSeconds = 0f;
        outcome = Outcome.PLAYING;
    }

    /**
     * Advances elapsed time and drains hunger based on sprint activity.
     *
     * @param tpf
     *            elapsed seconds
     * @param sprinting
     *            true when the player is actively sprinting
     */
    public void update(float tpf, boolean sprinting) {
        if (outcome != Outcome.PLAYING) {
            return;
        }
        elapsedSeconds += tpf;
        float drainRate = sprinting ? SPRINT_HUNGER_DRAIN : BASE_HUNGER_DRAIN;
        hunger = Math.max(0f, hunger - drainRate * tpf);
        if (hunger <= 0f) {
            outcome = Outcome.STARVED;
        }
    }

    /**
     * Consumes a biscuit, restoring hunger up to {@link #MAX_HUNGER}.
     */
    public void eatBiscuit() {
        if (outcome != Outcome.PLAYING) {
            return;
        }
        biscuitsEaten++;
        hunger = Math.min(MAX_HUNGER, hunger + BISCUIT_RESTORE);
    }

    /**
     * Records a newly activated power breaker.
     *
     * @return true if this breaker unlocked the exit gate
     */
    public boolean pullBreaker() {
        if (outcome != Outcome.PLAYING) {
            return false;
        }
        boolean wasUnlocked = isExitUnlocked();
        breakersPulled = Math.min(totalBreakers, breakersPulled + 1);
        return !wasUnlocked && isExitUnlocked();
    }

    /**
     * Marks the player as caught by the monster.
     */
    public void markCaught() {
        if (outcome == Outcome.PLAYING) {
            outcome = Outcome.CAUGHT;
        }
    }

    /**
     * Attempts to escape through the factory exit gate.
     *
     * @return true if the exit was unlocked and the player escaped
     */
    public boolean tryEscape() {
        if (outcome == Outcome.PLAYING && isExitUnlocked()) {
            outcome = Outcome.ESCAPED;
            return true;
        }
        return false;
    }

    /**
     * Returns whether all required breakers have been pulled.
     *
     * @return true when the exit gate is unlocked
     */
    public boolean isExitUnlocked() {
        return breakersPulled >= totalBreakers;
    }

    /**
     * Returns current hunger value in the range [0, 100].
     *
     * @return hunger percentage
     */
    public float getHunger() {
        return hunger;
    }

    /**
     * Returns the number of breakers activated so far.
     *
     * @return pulled breaker count
     */
    public int getBreakersPulled() {
        return breakersPulled;
    }

    /**
     * Returns the total number of breakers required to unlock the exit.
     *
     * @return required breaker count
     */
    public int getTotalBreakers() {
        return totalBreakers;
    }

    /**
     * Returns the total number of biscuits eaten during this run.
     *
     * @return biscuits eaten
     */
    public int getBiscuitsEaten() {
        return biscuitsEaten;
    }

    /**
     * Returns elapsed play time in seconds.
     *
     * @return elapsed seconds
     */
    public float getElapsedSeconds() {
        return elapsedSeconds;
    }

    /**
     * Returns the current session outcome.
     *
     * @return outcome enum value
     */
    public Outcome getOutcome() {
        return outcome;
    }
}
