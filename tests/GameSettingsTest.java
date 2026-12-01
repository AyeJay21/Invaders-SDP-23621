import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import engine.GameSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GameSettings}, the plain object that holds the
 * numbers of one level.
 *
 * <p>The focus is on boundary values and invalid input: the constructor is
 * the only place that can reject nonsense before a level starts.</p>
 */
@DisplayName("GameSettings")
class GameSettingsTest {

    @Test
    @DisplayName("The constructor keeps every value it is given")
    void keepsAllValues() {
        // Arrange
        int width = 5;
        int height = 4;

        // Act
        GameSettings settings = new GameSettings(width, height, 40, 2000,
                true, 4, 7);

        // Assert
        assertEquals(5, settings.getFormationWidth(), "formation width");
        assertEquals(4, settings.getFormationHeight(), "formation height");
        assertEquals(40, settings.getBaseSpeed(), "base speed");
        assertEquals(2000, settings.getShootingFrecuency(), "shooting interval");
        assertTrue(settings.isDiagonalMovement(), "diagonal movement");
        assertEquals(4, settings.getTwoHitEnemyCount(), "two-hit enemies");
        assertEquals(7, settings.getEnemyBulletSpeed(), "enemy bullet speed");
    }

    @Test
    @DisplayName("A level without a bullet speed uses the default")
    void shortConstructorUsesDefaultBulletSpeed() {
        // Arrange
        GameSettings settings = new GameSettings(5, 2, 60, 2000);

        // Act
        int bulletSpeed = settings.getEnemyBulletSpeed();

        // Assert
        assertEquals(GameSettings.DEFAULT_ENEMY_BULLET_SPEED, bulletSpeed,
                "the 4-argument constructor must keep the old default");
    }

    @Test
    @DisplayName("Zero two-hit enemies is allowed")
    void zeroTwoHitEnemiesIsValid() {
        // Arrange
        GameSettings settings = new GameSettings(5, 2, 60, 2000, false, 0);

        // Act
        int count = settings.getTwoHitEnemyCount();

        // Assert
        assertEquals(0, count, "a stage may have no two-hit enemies");
    }

    @Test
    @DisplayName("Boundary: one ordinary enemy left is allowed")
    void oneOrdinaryEnemyLeftIsValid() {
        // Arrange: 5 x 4 = 20 enemies, so 19 may take two hits.
        int width = 5;
        int height = 4;
        int almostAll = width * height - 1;

        // Act
        GameSettings settings = new GameSettings(width, height, 40, 2000,
                false, almostAll);

        // Assert
        assertEquals(19, settings.getTwoHitEnemyCount(),
                "the last ordinary enemy must stay allowed");
    }

    @Test
    @DisplayName("Boundary: every enemy taking two hits is rejected")
    void onlyTwoHitEnemiesIsRejected() {
        // Arrange
        int width = 5;
        int height = 4;
        int all = width * height;

        // Act + Assert: an expected exception is a passing outcome.
        assertThrows(IllegalArgumentException.class,
                () -> new GameSettings(width, height, 40, 2000, false, all),
                "a formation of only two-hit enemies could never be cleared");
    }

    @Test
    @DisplayName("Invalid input: a negative two-hit count is rejected")
    void negativeTwoHitCountIsRejected() {
        // Arrange
        int invalidCount = -1;

        // Act + Assert
        assertThrows(IllegalArgumentException.class,
                () -> new GameSettings(5, 4, 40, 2000, false, invalidCount),
                "a negative count has no meaning");
    }

    @Test
    @DisplayName("A one-enemy formation rejects its only enemy becoming two-hit")
    void singleEnemyFormationCannotBeTough() {
        // Arrange
        int width = 1;
        int height = 1;

        // Act + Assert
        assertThrows(IllegalArgumentException.class,
                () -> new GameSettings(width, height, 60, 2000, false, 1),
                "a 1 x 1 formation must keep its only enemy ordinary");
    }

    @Test
    @DisplayName("Diagonal movement defaults to false")
    void diagonalMovementDefaultsToFalse() {
        // Arrange
        GameSettings settings = new GameSettings(5, 2, 60, 2000);

        // Act
        boolean diagonal = settings.isDiagonalMovement();

        // Assert
        assertFalse(diagonal, "only the levels that ask for it move diagonally");
    }
}
