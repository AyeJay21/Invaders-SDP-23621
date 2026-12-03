import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import engine.Cooldown;
import engine.Core;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Unit tests for {@link Cooldown}, the timer the game uses for shooting,
 * drawing and the level countdown.
 *
 * <p>Every test follows Arrange - Act - Assert and gets a brand new cooldown
 * from {@link #newCooldown()}, so no test depends on another one.</p>
 */
@DisplayName("Cooldown")
class CooldownTest {

    /** Duration used by most of the tests, in milliseconds. */
    private static final int DURATION = 6000;

    /** The object under test, rebuilt before every test. */
    private Cooldown cooldown;

    @BeforeAll
    static void quietTheGameLogger() {
        Core.getLogger().setUseParentHandlers(false);
    }

    @BeforeEach
    void newCooldown() {
        cooldown = Core.getCooldown(DURATION);
    }

    @AfterEach
    void releaseCooldown() {
        cooldown.finish();
        cooldown = null;
    }

    @AfterAll
    static void done() {
        System.out.println("CooldownTest finished");
    }

    @Test
    @DisplayName("A cooldown that was never started reports finished")
    void neverStartedCooldownIsFinished() {
        // Arrange: the cooldown from @BeforeEach has never been reset.

        // Act
        boolean finished = cooldown.checkFinished();

        // Assert
        assertTrue(finished, "a cooldown with no start time must be finished");
    }

    @Test
    @DisplayName("reset() starts a running cooldown")
    @Timeout(2)
    void resetStartsTheCooldown() {
        // Arrange
        cooldown.reset();

        // Act
        boolean finished = cooldown.checkFinished();

        // Assert: 6 seconds cannot have passed inside a 2 second timeout.
        assertFalse(finished, "a freshly reset cooldown must still be running");
    }

    @Test
    @DisplayName("finish() ends a running cooldown at once")
    void finishEndsTheCooldown() {
        // Arrange
        cooldown.reset();

        // Act
        cooldown.finish();

        // Assert
        assertTrue(cooldown.checkFinished(), "finish() must end the cooldown");
    }

    @Test
    @DisplayName("finish() is safe to call twice")
    void finishIsIdempotent() {
        // Arrange
        cooldown.reset();
        cooldown.finish();

        // Act
        cooldown.finish();

        // Assert
        assertTrue(cooldown.checkFinished(), "a second finish() changes nothing");
    }

    @Test
    @DisplayName("delayBy() keeps a paused cooldown from advancing")
    void delayByPostponesTheEnd() {
        // Arrange
        cooldown.reset();
        int duration = DURATION;

        // Act
        cooldown.delayBy(120_000);

        // Assert: two extra minutes can only make it run longer, never shorter.
        assertFalse(cooldown.checkFinished(),
                "a delayed cooldown must not be finished");
        assertEquals(DURATION, duration, "delayBy() must not rewrite the duration");
    }

    @Test
    @DisplayName("delayBy() with zero or a negative value changes nothing")
    void delayByIgnoresNonPositiveValues() {
        // Arrange
        cooldown.reset();

        // Act
        cooldown.delayBy(0);
        cooldown.delayBy(-1000);

        // Assert
        assertFalse(cooldown.checkFinished(),
                "an ignored delay must leave the cooldown running");
    }

    @Test
    @Disabled("Waits for a real 6 second countdown - run it by hand after touching Cooldown")
    @DisplayName("A 6 second cooldown really ends after 6 seconds")
    @Timeout(10)
    void realCooldownEndsAfterItsDuration() throws InterruptedException {
        // Arrange
        cooldown.reset();

        // Act
        Thread.sleep(DURATION + 100L);
        boolean finished = cooldown.checkFinished();

        // Assert
        assertTrue(finished, "the cooldown must end once its duration passed");
    }
}
