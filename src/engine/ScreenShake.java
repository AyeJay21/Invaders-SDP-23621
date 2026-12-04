package engine;

import java.util.Random;

/**
 * AUTHORED BY: VFX TEAM (Effection)
 *
 * Short screen shake when the player destroys an enemy.
 * The shake starts at full power and fades to 0 over the duration.
 * A new trigger restarts the shake. It does not add power,
 * so many kills in a row give a light shake that does not grow.
 */
public class ScreenShake {

    /** Default max offset in pixels. */
    private static final int DEFAULT_POWER = 5;
    /** Default shake time in milliseconds. */
    private static final int DEFAULT_DURATION = 200;

    /** Max offset in pixels. */
    private final int power;
    /** Shake time in milliseconds. */
    private final int duration;
    /** Max offset of the shake in progress (set by the last trigger). */
    private int currentPower;
    /** Duration of the shake in progress (set by the last trigger). */
    private int currentDuration;
    /** Random source for the offset. */
    private final Random random;

    /** Time when the shake started. */
    private long startTime;
    /** True while the shake is on. */
    private boolean active;
    /** Current X offset. */
    private int offsetX;
    /** Current Y offset. */
    private int offsetY;

    /** Creates the shake with default values (5 px, 200 ms). */
    public ScreenShake() {
        this(DEFAULT_POWER, DEFAULT_DURATION, new Random());
    }

    /**
     * Creates the shake with custom values.
     *
     * @param power    Max offset in pixels (min 0).
     * @param duration Shake time in milliseconds (min 1).
     * @param random   Random source.
     *
     */

    public ScreenShake(final int power, final int duration,
                       final Random random) {
        this.power = Math.max(0, power);
        this.duration = Math.max(1, duration);
        this.random = random == null ? new Random() : random;
        this.active = false;
        this.currentPower = this.power;
        this.currentDuration = this.duration;
    }

    /** Starts (or restarts) the shake with the default values. */
    public void trigger() {
        trigger(this.power, this.duration);
    }

    /**
     * Starts the shake with custom values. A weaker shake (ex: enemy kill)
     * never cuts a stronger one (ex: player hit) that is still running.
     *
     * @param power    Max offset in pixels.
     * @param duration Shake time in milliseconds.
     */
    public void trigger(final int power, final int duration) {
        int newPower = Math.max(0, power);
        int newDuration = Math.max(1, duration);
        if (this.active) {
            long elapsed = System.currentTimeMillis() - this.startTime;
            float remaining = this.currentPower
                    * (1f - (float) elapsed / this.currentDuration);
            if (remaining > newPower)
                return;
        }
        this.currentPower = newPower;
        this.currentDuration = newDuration;
        this.startTime = System.currentTimeMillis();
        this.active = true;
    }

    /** Calculates the offset for this frame. Call once per frame. */
    public void update() {
        this.offsetX = 0;
        this.offsetY = 0;
        if (!this.active)
            return;

        long elapsed = System.currentTimeMillis() - this.startTime;
        if (elapsed >= this.currentDuration) {
            this.active = false;
            return;
        }

        float strength = 1f - (float) elapsed / this.currentDuration;
        this.offsetX = Math.round((this.random.nextFloat() * 2f - 1f)
                * this.currentPower * strength);
        this.offsetY = Math.round((this.random.nextFloat() * 2f - 1f)
                * this.currentPower * strength);
    }

    /** @return Current X offset in pixels. */
    public int getOffsetX() {
        return this.offsetX;
    }

    /** @return Current Y offset in pixels. */
    public int getOffsetY() {
        return this.offsetY;
    }

    /** @return True while the shake is on. */
    public boolean isActive() {
        return this.active;
    }
}