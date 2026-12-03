import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import engine.Difficulty;
import engine.GameSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the three difficulty modes in {@link Difficulty}.
 *
 * <p>A mode never writes its own levels: it scales the level settings of
 * {@code Core}. These tests check that scaling with one level as the fixed
 * input, which keeps them fast and repeatable.</p>
 */
@DisplayName("Difficulty modes")
class DifficultyModeTest {

    /** Level 1 of the game: 5 x 2 enemies, speed 60, a shot every 2000 ms. */
    private static GameSettings levelOne() {
        return new GameSettings(5, 2, 60, 2000);
    }

    @Test
    @DisplayName("There are exactly three modes, weakest first")
    void threeModesInOrder() {
        // Arrange
        Difficulty[] expected = { Difficulty.EASY, Difficulty.MEDIUM,
                Difficulty.HARD };

        // Act
        Difficulty[] actual = Difficulty.values();

        // Assert
        assertArrayEquals(expected, actual,
                "the Difficulty screen lists the modes in this order");
    }

    @Test
    @DisplayName("Easy starts with an extra life")
    void easyStartsWithFourLives() {
        // Arrange + Act
        int lives = Difficulty.EASY.getStartingLives();

        // Assert
        assertEquals(4, lives, "Easy is meant for a first run");
    }

    @Test
    @DisplayName("Medium and Hard start with the normal three lives")
    void normalModesStartWithThreeLives() {
        // Arrange + Act
        int medium = Difficulty.MEDIUM.getStartingLives();
        int hard = Difficulty.HARD.getStartingLives();

        // Assert
        assertEquals(3, medium, "Medium is the level design as it is");
        assertEquals(3, hard, "Hard gets no extra life");
    }

    @Test
    @DisplayName("Easy makes the formation smaller, Hard makes it bigger")
    void formationSizeFollowsTheMode() {
        // Arrange
        GameSettings level = levelOne();

        // Act
        GameSettings easy = Difficulty.EASY.apply(level);
        GameSettings medium = Difficulty.MEDIUM.apply(level);
        GameSettings hard = Difficulty.HARD.apply(level);

        // Assert
        assertEquals(4, easy.getFormationWidth(), "Easy loses one column");
        assertEquals(2, easy.getFormationHeight(), "Easy cannot go below 2 rows");
        assertEquals(5, medium.getFormationWidth(), "Medium keeps the columns");
        assertEquals(2, medium.getFormationHeight(), "Medium keeps the rows");
        assertEquals(6, hard.getFormationWidth(), "Hard gains one column");
        assertEquals(3, hard.getFormationHeight(), "Hard gains one row");
    }

    @Test
    @DisplayName("Easy moves the enemies slower, Hard moves them faster")
    void enemySpeedFollowsTheMode() {
        // Arrange
        GameSettings level = levelOne();

        // Act
        int easy = Difficulty.EASY.apply(level).getBaseSpeed();
        int medium = Difficulty.MEDIUM.apply(level).getBaseSpeed();
        int hard = Difficulty.HARD.apply(level).getBaseSpeed();

        // Assert
        assertEquals(45, easy, "60 * 0.75 rounded");
        assertEquals(60, medium, "Medium keeps the design speed");
        assertEquals(87, hard, "60 * 1.45 rounded");
    }

    @Test
    @DisplayName("Difficulty never changes the level's diagonal movement")
    void diagonalMovementIsKept() {
        // Arrange
        GameSettings diagonalLevel = new GameSettings(5, 4, 40, 2000, true);

        // Act + Assert
        for (Difficulty mode : Difficulty.values()) {
            assertTrue(mode.apply(diagonalLevel).isDiagonalMovement(),
                    mode + " must keep the diagonal level diagonal");
        }
    }

    @Test
    @DisplayName("Boundary: Easy never goes below three columns")
    void easyStopsAtThreeColumns() {
        // Arrange
        GameSettings narrowLevel = new GameSettings(3, 2, 60, 2000);

        // Act
        GameSettings easy = Difficulty.EASY.apply(narrowLevel);

        // Assert
        assertEquals(3, easy.getFormationWidth(),
                "the narrowest formation the game allows is 3 columns");
    }

    @Test
    @DisplayName("Boundary: Hard never goes above eight columns or six rows")
    void hardStopsAtTheWidestFormation() {
        // Arrange
        GameSettings wideLevel = new GameSettings(8, 6, 10, 200);

        // Act
        GameSettings hard = Difficulty.HARD.apply(wideLevel);

        // Assert
        assertEquals(8, hard.getFormationWidth(), "8 columns is the maximum");
        assertEquals(6, hard.getFormationHeight(), "6 rows is the maximum");
    }

    @Test
    @DisplayName("Boundary: no mode shoots faster than every 150 ms")
    void shootingIntervalHasALowerBound() {
        // Arrange: the fastest level of the game.
        GameSettings fastLevel = new GameSettings(8, 6, 10, 200);

        // Act
        int hard = Difficulty.HARD.apply(fastLevel).getShootingFrecuency();

        // Assert
        assertEquals(150, hard, "200 * 0.7 = 140 is raised to the 150 ms floor");
    }

    @Nested
    @DisplayName("Two-hit enemies")
    class TwoHitEnemies {

        @Test
        @DisplayName("Hard turns some ordinary enemies into two-hit enemies")
        void hardAddsTwoHitEnemies() {
            // Arrange
            GameSettings level = levelOne();

            // Act
            int hard = Difficulty.HARD.apply(level).getTwoHitEnemyCount();

            // Assert: 6 columns * 3 rows = 18 enemies, 15% of them is 2.7.
            assertEquals(3, hard, "round(18 * 0.15) = 3");
        }

        @Test
        @DisplayName("Easy starts without two-hit enemies")
        void easyRemovesTwoHitEnemies() {
            // Arrange
            GameSettings level = levelOne();

            // Act
            int easy = Difficulty.EASY.apply(level).getTwoHitEnemyCount();

            // Assert: a negative share is clamped to zero.
            assertEquals(0, easy, "Easy must never add two-hit enemies");
        }

        @Test
        @DisplayName("A mode never turns the whole formation into two-hit enemies")
        void atLeastOneOrdinaryEnemyAlwaysRemains() {
            // Arrange: a level that is already almost fully two-hit.
            GameSettings toughLevel = new GameSettings(5, 4, 40, 2000, false, 19);

            // Act + Assert
            for (Difficulty mode : Difficulty.values()) {
                GameSettings scaled = mode.apply(toughLevel);
                int enemies = scaled.getFormationWidth()
                        * scaled.getFormationHeight();
                assertTrue(scaled.getTwoHitEnemyCount() < enemies,
                        mode + " must leave at least one ordinary enemy");
            }
        }
    }
}
