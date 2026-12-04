package engine;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Glitch effect for low player health.
 * While enabled: shows light scanlines all the time, and short random
 * "bursts" that shift horizontal slices of the screen, add red/cyan
 * lines and noise blocks.
 * AUTHORED BY: VFX TEAM (Effection)
 * Any further inquiries please contact us.
 * Team Effection - Visual Effects.
 */
public class GlitchEffect {

    /** Minimum time between bursts (ms). */
    private static final int MIN_GAP = 400;
    /** Maximum time between bursts (ms). */
    private static final int MAX_GAP = 1500;
    /** Minimum burst length (ms). */
    private static final int MIN_BURST = 80;
    /** Maximum burst length (ms). */
    private static final int MAX_BURST = 220;
    /** Maximum number of shifted slices per frame. */
    private static final int MAX_SLICES = 5;
    /** Maximum horizontal shift of a slice (px). */
    private static final int MAX_SHIFT = 14;
    /** Maximum height of a slice (px). */
    private static final int MAX_SLICE_HEIGHT = 18;
    /** Number of noise blocks per burst frame. */
    private static final int NOISE_BLOCKS = 12;
    /** Space between scanlines (px). */
    private static final int SCANLINE_GAP = 3;

    /** Scanline opacity at full intensity (0-255). */
    private static final int SCANLINE_ALPHA = 70;
    /** Red split color. */
    private static final Color RED = new Color(255, 0, 60, 110);
    /** Cyan split color. */
    private static final Color CYAN = new Color(0, 255, 255, 110);
    /** Noise color. */
    private static final Color NOISE = new Color(255, 255, 255, 120);

    /** Random source. */
    private final Random random;
    /** True while player health is low. */
    private boolean enabled;
    /** Strength of the effect: 0 = none, 1 = maximum. */
    private float intensity = 1f;
    /** Time when next burst starts. */
    private long nextBurstTime;
    /** Time when current burst ends. */
    private long burstEndTime;

    /** Creates the effect. */
    public GlitchEffect() {
        this(new Random());
    }

    /**
     * Creates the effect with a given random source (for tests).
     *
     * @param random Random source.
     */
    public GlitchEffect(final Random random) {
        this.random = random == null ? new Random() : random;
        this.enabled = false;
    }

    /**
     * Turns the effect on or off. First burst starts at once when
     * the effect turns on.
     *
     * @param enabled True for low health.
     */
    public void setEnabled(final boolean enabled) {
        if (enabled && !this.enabled) {
            this.nextBurstTime = System.currentTimeMillis();
            this.burstEndTime = 0;
        }
        this.enabled = enabled;
    }

    /** @return True if the effect is on. */
    public boolean isEnabled() {
        return this.enabled;
    }

    /**
     * Sets how strong the glitch is. A low value gives rare, weak bursts.
     * A high value gives frequent, strong bursts.
     *
     * @param intensity From 0 (none) to 1 (maximum). Other values are cut.
     */
    public void setIntensity(final float intensity) {
        this.intensity = Math.max(0f, Math.min(1f, intensity));
    }

    /** @return Current intensity, from 0 to 1. */
    public float getIntensity() {
        return this.intensity;
    }

    /**
     * @param now Current time (ms).
     * @return True if a burst is visible now.
     */
    public boolean isBursting(final long now) {
        return this.enabled && now < this.burstEndTime;
    }

    /**
     * Starts a new burst when its time comes.
     *
     * @param now Current time (ms).
     */
    private void updateBurst(final long now) {
        if (now >= this.nextBurstTime) {
            // Low intensity: shorter bursts, up to 3 times longer pauses.
            float burstFactor = 0.5f + 0.5f * this.intensity;
            float gapFactor = 1f + 2f * (1f - this.intensity);
            this.burstEndTime = now
                    + Math.round(range(MIN_BURST, MAX_BURST) * burstFactor);
            this.nextBurstTime = this.burstEndTime
                    + Math.round(range(MIN_GAP, MAX_GAP) * gapFactor);
        }
    }

    /**
     * Draws the glitch on the back buffer.
     *
     * @param image Back buffer image.
     * @param g     Graphics of the back buffer.
     */
    public void draw(final BufferedImage image, final Graphics g) {
        if (!this.enabled || this.intensity <= 0f
                || image == null || g == null) {
            return;
        }
        long now = System.currentTimeMillis();
        updateBurst(now);

        int width = image.getWidth();
        int height = image.getHeight();

        drawScanlines(g, width, height);

        if (now < this.burstEndTime) {
            shiftSlices(image, g, width, height);
            drawNoise(g, width, height);
        }
    }

    /** Draws dark scanlines over the screen. */
    private void drawScanlines(final Graphics g, final int width,
                               final int height) {
        g.setColor(new Color(0, 0, 0,
                Math.round(SCANLINE_ALPHA * this.intensity)));
        for (int y = 0; y < height; y += SCANLINE_GAP) {
            g.drawLine(0, y, width, y);
        }
    }

    /** Moves random horizontal slices left or right. */
    private void shiftSlices(final BufferedImage image, final Graphics g,
                             final int width, final int height) {
        int maxSlices = Math.max(1, Math.round(MAX_SLICES * this.intensity));
        int maxShift = Math.max(1, Math.round(MAX_SHIFT * this.intensity));
        int count = 1 + this.random.nextInt(maxSlices);
        for (int i = 0; i < count; i++) {
            int sliceHeight = 2 + this.random.nextInt(MAX_SLICE_HEIGHT);
            int y = this.random.nextInt(Math.max(1, height - sliceHeight));
            int dx = this.random.nextInt(maxShift * 2 + 1) - maxShift;
            if (dx == 0) {
                continue;
            }

            // Copy slice first, so we do not read pixels we already moved.
            BufferedImage slice = new BufferedImage(width, sliceHeight,
                    BufferedImage.TYPE_INT_RGB);
            Graphics sg = slice.getGraphics();
            sg.drawImage(image, 0, 0, width, sliceHeight,
                    0, y, width, y + sliceHeight, null);
            sg.dispose();

            g.drawImage(slice, dx, y, null);
            // Wrap the part that goes off screen to the other side.
            g.drawImage(slice, dx > 0 ? dx - width : dx + width, y, null);

            // Color split line on slice edge.
            g.setColor(this.random.nextBoolean() ? RED : CYAN);
            g.fillRect(0, y, width, 1);
            g.fillRect(0, y + sliceHeight - 1, width, 1);
        }
    }

    /** Draws small random noise blocks. */
    private void drawNoise(final Graphics g, final int width,
                           final int height) {
        int blocks = Math.round(NOISE_BLOCKS * this.intensity);
        for (int i = 0; i < blocks; i++) {
            int w = 2 + this.random.nextInt(20);
            int h = 1 + this.random.nextInt(3);
            int x = this.random.nextInt(Math.max(1, width - w));
            int y = this.random.nextInt(Math.max(1, height - h));
            int pick = this.random.nextInt(3);
            g.setColor(pick == 0 ? RED : pick == 1 ? CYAN : NOISE);
            g.fillRect(x, y, w, h);
        }
    }

    /** @return Random int from min to max (inclusive). */
    private int range(final int min, final int max) {
        return min + this.random.nextInt(max - min + 1);
    }
}