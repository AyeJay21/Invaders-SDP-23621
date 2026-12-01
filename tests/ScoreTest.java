import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import engine.Score;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link Score}: it stores one high score entry and decides
 * how two entries are ordered on the score screen.
 *
 * <p>These tests show the assertions used most in the project:
 * {@code assertEquals} for single values and {@code assertArrayEquals} for
 * a list whose order matters.</p>
 */
@DisplayName("Score")
class ScoreTest {

    @Test
    @DisplayName("The constructor keeps the name and the points")
    void keepsNameAndPoints() {
        // Arrange
        String name = "ABC";
        int points = 1250;

        // Act
        Score score = new Score(name, points);

        // Assert: expected value first, actual value second.
        assertEquals("ABC", score.getName(), "the name must be stored as given");
        assertEquals(1250, score.getScore(), "the points must be stored as given");
    }

    @Test
    @DisplayName("A score of zero is valid")
    void zeroIsAValidScore() {
        // Arrange
        Score score = new Score("ZZZ", 0);

        // Act
        int points = score.getScore();

        // Assert
        assertEquals(0, points, "a run with no points must not be rejected");
    }

    @Test
    @DisplayName("compareTo() sorts the higher score first")
    void higherScoreComesFirst() {
        // Arrange
        Score better = new Score("AAA", 900);
        Score worse = new Score("BBB", 100);

        // Act
        int betterAgainstWorse = better.compareTo(worse);
        int worseAgainstBetter = worse.compareTo(better);

        // Assert: negative means "comes first".
        assertTrue(betterAgainstWorse < 0, "900 points must sort before 100");
        assertTrue(worseAgainstBetter > 0, "100 points must sort after 900");
    }

    @Test
    @DisplayName("compareTo() reports equal points as equal")
    void equalScoresCompareEqual() {
        // Arrange
        Score left = new Score("AAA", 500);
        Score right = new Score("BBB", 500);

        // Act
        int comparison = left.compareTo(right);

        // Assert
        assertEquals(0, comparison, "equal points must compare as equal");
    }

    @Test
    @DisplayName("Sorting a score list puts the best run on top")
    void sortedListStartsWithTheBestRun() {
        // Arrange
        Score[] scores = {
                new Score("LOW", 100),
                new Score("TOP", 900),
                new Score("MID", 500),
        };

        // Act
        java.util.Arrays.sort(scores);
        String[] names = new String[scores.length];
        for (int i = 0; i < scores.length; i++) {
            names[i] = scores[i].getName();
        }

        // Assert: same contents in the same order.
        assertArrayEquals(new String[] { "TOP", "MID", "LOW" }, names,
                "the score screen must show the best run first");
    }
}
