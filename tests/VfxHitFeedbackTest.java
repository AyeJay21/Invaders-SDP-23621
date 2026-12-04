import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.util.Random;
import engine.GlitchEffect;
import engine.ScreenShake;

/** Standalone test (no JUnit): glitch intensity and hit screen shake. */
public final class VfxHitFeedbackTest {
    private static int checks;

    private static void check(boolean value, String message) {
        checks++;
        if (!value) throw new AssertionError(message);
    }

    /** Number of pixels changed after many frames of the glitch. */
    private static int changedPixels(float intensity, long seed) {
        BufferedImage image = new BufferedImage(448, 520,
                BufferedImage.TYPE_INT_RGB);
        Graphics g = image.getGraphics();
        g.setColor(new Color(120, 120, 120));
        g.fillRect(0, 0, 448, 520);
        // Left half is different, so shifted slices change the picture.
        g.setColor(new Color(30, 90, 200));
        g.fillRect(0, 0, 224, 520);
        BufferedImage ref = new BufferedImage(448, 520,
                BufferedImage.TYPE_INT_RGB);
        Graphics rg = ref.getGraphics();
        rg.drawImage(image, 0, 0, null);

        GlitchEffect glitch = new GlitchEffect(new Random(seed));
        glitch.setIntensity(intensity);
        glitch.setEnabled(true);
        for (int i = 0; i < 20; i++)
            glitch.draw(image, g);
        int diff = 0;
        for (int x = 0; x < 448; x++)
            for (int y = 0; y < 520; y++)
                if (image.getRGB(x, y) != ref.getRGB(x, y)) diff++;
        return diff;
    }

    public static void main(String[] args) throws Exception {
        // --- Glitch intensity ---
        GlitchEffect glitch = new GlitchEffect(new Random(1));
        glitch.setIntensity(5f);
        check(glitch.getIntensity() == 1f, "intensity is cut to 1");
        glitch.setIntensity(-2f);
        check(glitch.getIntensity() == 0f, "intensity is cut to 0");

        int off = changedPixels(0f, 7);
        int mid = changedPixels(0.5f, 7);
        int full = changedPixels(1f, 7);
        System.out.println("changed pixels  0.0=" + off + "  0.5=" + mid
                + "  1.0=" + full);
        check(off == 0, "intensity 0 draws nothing");
        check(mid > 0, "intensity 0.5 draws something");
        check(full > mid, "intensity 1 is stronger than 0.5");

        // Disabled effect never touches the image.
        BufferedImage img = new BufferedImage(64, 64,
                BufferedImage.TYPE_INT_RGB);
        GlitchEffect disabled = new GlitchEffect(new Random(2));
        disabled.setIntensity(1f);
        disabled.draw(img, img.getGraphics());
        check(img.getRGB(10, 10) == 0xFF000000, "disabled glitch draws nothing");

        // --- Screen shake ---
        ScreenShake shake = new ScreenShake(5, 200, new Random(3));
        check(!shake.isActive(), "shake starts off");
        shake.trigger(12, 450);
        check(shake.isActive(), "hit shake is active");
        int max = 0;
        for (int i = 0; i < 5; i++) {
            shake.update();
            max = Math.max(max, Math.max(Math.abs(shake.getOffsetX()),
                    Math.abs(shake.getOffsetY())));
            check(Math.abs(shake.getOffsetX()) <= 12
                    && Math.abs(shake.getOffsetY()) <= 12,
                    "hit shake offset is within 12 px");
        }
        System.out.println("max offset of hit shake: " + max + " px");
        check(max > 5, "hit shake is stronger than the default 5 px");

        // A kill shake must not cut the stronger hit shake.
        shake.trigger();
        Thread.sleep(250); // default shake would be over, hit shake not yet
        shake.update();
        check(shake.isActive(), "kill shake did not cut the hit shake");
        Thread.sleep(250);
        shake.update();
        check(!shake.isActive(), "shake ends after its duration");
        check(shake.getOffsetX() == 0 && shake.getOffsetY() == 0,
                "no offset after the shake");

        // A kill shake alone still uses the default values.
        ScreenShake kill = new ScreenShake(5, 200, new Random(4));
        kill.trigger();
        Thread.sleep(250);
        kill.update();
        check(!kill.isActive(), "default shake lasts 200 ms");

        System.out.println("OK, " + checks + " checks passed.");
    }
}
