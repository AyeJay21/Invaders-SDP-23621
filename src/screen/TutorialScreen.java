package screen;

import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

import engine.DrawManager.SpriteType;
import engine.InputManager;
import engine.soundEngine.MenuSounds;
import engine.soundEngine.Sound;
import engine.soundEngine.SoundManager;
import entity.Bullet;
import entity.BulletPool;
import entity.EnemyShip;
import entity.Entity;
import entity.Ship;

/** A safe practice wave before Stage 1. Practice does not affect game scores. */
public final class TutorialScreen extends Screen {
    private enum Step { MOVE, SHOOT, DEFEAT, COMPLETE }

    private Step step = Step.MOVE;
    private Ship ship;
    private EnemyShip enemy;
    private final Set<Bullet> bullets = new HashSet<Bullet>();
    private boolean enterWasDown;
    private boolean skipWasDown;

    public TutorialScreen(final int width, final int height, final int fps) {
        super(width, height, fps);
    }

    @Override
    public void initialize() {
        super.initialize();
        SoundManager.getInstance().playBgm(Sound.BGM_GAME);
        ship = new Ship(width / 2 - 13, height - 65);
        step = Step.MOVE;
        enemy = null;
        returnCode = 1;
        enterWasDown = inputManager.isKeyDown(KeyEvent.VK_ENTER);
        skipWasDown = inputManager.isKeyDown(getSkipKeyCode());
        inputDelay.reset();
    }

    @Override
    public int run() {
        try {
            super.run();
            return returnCode;
        } finally {
            BulletPool.recycle(bullets);
            bullets.clear();
        }
    }

    /** Uses TAB to skip if S has been rebound to a gameplay action. */
    private int getSkipKeyCode() {
        boolean sBoundToAction =
                inputManager.getKeyBinding(InputManager.Action.MOVE_LEFT) == KeyEvent.VK_S
                        || inputManager.getKeyBinding(InputManager.Action.MOVE_RIGHT) == KeyEvent.VK_S
                        || inputManager.getKeyBinding(InputManager.Action.SHOOT) == KeyEvent.VK_S;
        return sBoundToAction ? KeyEvent.VK_TAB : KeyEvent.VK_S;
    }

    @Override
    protected void update() {
        super.update();
        int skipKey = getSkipKeyCode();
        boolean enterDown = inputManager.isKeyDown(KeyEvent.VK_ENTER);
        boolean skipDown = inputManager.isKeyDown(skipKey);

        if (inputManager.isKeyDown(KeyEvent.VK_ESCAPE)) {
            SoundManager.getInstance().stopBgm();
            returnCode = 1;
            isRunning = false;
            return;
        }
        // A fresh press can skip any step, including the initial input delay.
        if (skipDown && !skipWasDown) {
            MenuSounds.playSelect();
            returnCode = 2;
            isRunning = false;
            return;
        }
        skipWasDown = skipDown;

        if (inputDelay.checkFinished()) {
            if (step == Step.COMPLETE) {
                // Require a fresh press so a held key cannot skip the message.
                if (enterDown && !enterWasDown) {
                    MenuSounds.playSelect();
                    returnCode = 2;
                    isRunning = false;
                }
            } else {
                updatePractice();
            }
        }
        enterWasDown = enterDown;
        draw();
    }

    private void updatePractice() {
        int oldX = ship.getPositionX();
        boolean left = inputManager.isActionDown(InputManager.Action.MOVE_LEFT);
        boolean right = inputManager.isActionDown(InputManager.Action.MOVE_RIGHT);

        if (left && !right && oldX - ship.getSpeed() >= 1) {
            ship.moveLeft();
        } else if (right && !left
                && oldX + ship.getWidth() + ship.getSpeed() < width) {
            ship.moveRight();
        }

        if (step == Step.MOVE && ship.getPositionX() != oldX) {
            step = Step.SHOOT;
            // One stationary, non-shooting enemy forms the practice wave.
            enemy = new EnemyShip(width / 2 - 12, height / 2,
                    SpriteType.EnemyShipA1);
        }

        if (step != Step.MOVE
                && inputManager.isActionDown(InputManager.Action.SHOOT)
                && ship.shoot(bullets)) {
            step = Step.DEFEAT;
        }

        ship.update();
        if (enemy != null) {
            enemy.update();
        }

        Set<Bullet> expired = new HashSet<Bullet>();
        Iterator<Bullet> iterator = bullets.iterator();
        while (iterator.hasNext()) {
            Bullet bullet = iterator.next();
            bullet.update();
            boolean hit = enemy != null && overlaps(bullet, enemy);
            if (hit) {
                SoundManager.getInstance().playSfx(Sound.ENEMY_EXPLOSION);
                SoundManager.getInstance().playSfx(Sound.VICTORY);
                enemy = null;
                step = Step.COMPLETE;
            }
            if (hit || bullet.getPositionY() + bullet.getHeight() < 0) {
                iterator.remove();
                expired.add(bullet);
            }
        }
        BulletPool.recycle(expired);

        if (step == Step.COMPLETE) {
            BulletPool.recycle(bullets);
            bullets.clear();
        }
    }

    private static boolean overlaps(final Entity first, final Entity second) {
        return first.getPositionX() < second.getPositionX() + second.getWidth()
                && first.getPositionX() + first.getWidth() > second.getPositionX()
                && first.getPositionY() < second.getPositionY() + second.getHeight()
                && first.getPositionY() + first.getHeight() > second.getPositionY();
    }

    private void draw() {
        drawManager.initDrawing(this);
        drawManager.drawScreenTitle(this, "TUTORIAL");

        String leftKey = inputManager.getKeyBindingName(InputManager.Action.MOVE_LEFT);
        String rightKey = inputManager.getKeyBindingName(InputManager.Action.MOVE_RIGHT);
        String shootKey = inputManager.getKeyBindingName(InputManager.Action.SHOOT);

        String instruction;
        switch (step) {
            case MOVE:
                instruction = "1/3  Move: " + leftKey + " / " + rightKey;
                break;
            case SHOOT:
                instruction = "2/3  Press " + shootKey + " to fire";
                break;
            case DEFEAT:
                instruction = "3/3  Defeat the practice enemy";
                break;
            default:
                instruction = "Tutorial complete!";
                break;
        }
        drawManager.drawCenteredRegularString(this, instruction, 105);

        if (step == Step.COMPLETE) {
            drawManager.drawCenteredRegularString(this,
                    "Stronger enemies and bosses", 150);
            drawManager.drawCenteredRegularString(this,
                    "await in later stages.", 175);
            drawManager.drawCenteredRegularString(this,
                    "Press ENTER to start Stage 1", 220);
        } else {
            drawManager.drawCenteredRegularString(this,
                    "Clear the wave to finish.", 140);
            drawManager.drawCenteredRegularString(this,
                    "Practice enemy will not attack.", 165);
        }

        drawManager.drawEntity(ship, ship.getPositionX(), ship.getPositionY());
        if (enemy != null) {
            drawManager.drawEntity(enemy, enemy.getPositionX(), enemy.getPositionY());
        }
        for (Bullet bullet : bullets) {
            drawManager.drawEntity(bullet, bullet.getPositionX(), bullet.getPositionY());
        }

        String skipLabel = KeyEvent.getKeyText(getSkipKeyCode());
        drawManager.drawKeyHints(this, skipLabel + ": skip to Stage 1 | ESC: menu");
        drawManager.completeDrawing(this);
    }
}