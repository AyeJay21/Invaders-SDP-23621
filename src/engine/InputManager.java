package engine;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.EnumMap;
import java.util.Map;

import engine.soundEngine.SoundManager;

/**
 * Manages keyboard and mouse input for the provided screen.
 *
 * @author <a href="mailto:RobertoIA1987@gmail.com">Roberto Izquierdo Amo</a>
 *
 */
public final class InputManager implements KeyListener, MouseMotionListener, MouseListener {

    /** Rebindable gameplay actions. */
    public enum Action {
        MOVE_LEFT("Move Left", "moveLeft", KeyEvent.VK_A),
        MOVE_RIGHT("Move Right", "moveRight", KeyEvent.VK_D),
        SHOOT("Shoot", "shoot", KeyEvent.VK_SPACE);

        private final String label;
        private final String configKey;
        private final int defaultKeyCode;

        Action(final String label, final String configKey, final int defaultKeyCode) {
            this.label = label;
            this.configKey = configKey;
            this.defaultKeyCode = defaultKeyCode;
        }

        public String getLabel() {
            return this.label;
        }

        public String getConfigKey() {
            return this.configKey;
        }

        public int getDefaultKeyCode() {
            return this.defaultKeyCode;
        }
    }

    /** Number of recognised keys. */
    public static final int NUM_KEYS = 256;
    /** Array with the keys marked as pressed or not. */
    private static boolean[] keys;
    /** Singleton instance of the class. */
    private static InputManager instance;
    /** Current key bindings per gameplay action. */
    private final Map<Action, Integer> keyBindings;
    /** Whether persisted bindings have been loaded from disk. */
    private boolean bindingsLoaded;
    /** Most recent key code pressed, used by the rebind listener. */
    private volatile int lastKeyPressed = -1;
    /** Current mouse X position. */
    private volatile int mouseX;
    /** Current mouse Y position. */
    private volatile int mouseY;
    /** Whether the mouse has moved since the last check. */
    private boolean isMoved = false;
    /** Whether a mouse button is currently held down. */
    private boolean isClick;
    /** Whether the left mouse button is held down. */
    private volatile boolean leftMousePressed;

    /**
     * Private constructor.
     */
    private InputManager() {
        keys = new boolean[NUM_KEYS];
        this.keyBindings = new EnumMap<Action, Integer>(Action.class);
        applyDefaults();
    }

    /**
     * Returns shared instance of InputManager.
     *
     * @return Shared instance of InputManager.
     */
    public static InputManager getInstance() {
        if (instance == null)
            instance = new InputManager();
        return instance;
    }

    /** Loads persisted key bindings once from FileManager. */
    private void ensureBindingsLoaded() {
        if (this.bindingsLoaded)
            return;
        this.bindingsLoaded = true;
        try {
            Map<Action, Integer> saved = FileManager.getInstance().loadKeyBindings();
            for (Map.Entry<Action, Integer> entry : saved.entrySet()) {
                int code = entry.getValue();
                if (isValidBindableKey(code))
                    this.keyBindings.put(entry.getKey(), code);
            }
        } catch (Exception e) {
            // Keep default bindings if FileManager is unavailable during tests.
        }
    }

    /** Sets all actions back to their default key codes without saving. */
    private void applyDefaults() {
        for (Action action : Action.values())
            this.keyBindings.put(action, action.getDefaultKeyCode());
    }

    /** Resets all key bindings to defaults and persists them to disk. */
    public void resetDefaultBindings() {
        this.bindingsLoaded = true;
        applyDefaults();
        saveBindings();
    }

    /** Persists current key bindings via FileManager. */
    private void saveBindings() {
        try {
            FileManager.getInstance().saveKeyBindings(this.keyBindings);
        } catch (Exception e) {
            // Ignore persistence failure if running outside packaged environment.
        }
    }

    /**
     * Returns true if the key cannot be bound to a gameplay action.
     *
     * @param keyCode Key code to check.
     * @return true if reserved for system actions (Escape, Mute, Pause).
     */
    public static boolean isReservedKey(final int keyCode) {
        return keyCode == KeyEvent.VK_ESCAPE
                || keyCode == KeyEvent.VK_M
                || keyCode == KeyEvent.VK_P;
    }

    /** Checks whether a key code is in range and not reserved. */
    public static boolean isValidBindableKey(final int keyCode) {
        return keyCode > 0 && keyCode < NUM_KEYS && !isReservedKey(keyCode);
    }

    /**
     * Returns the key code currently assigned to an action.
     *
     * @param action Gameplay action.
     * @return Bound KeyEvent code.
     */
    public int getKeyBinding(final Action action) {
        ensureBindingsLoaded();
        Integer code = this.keyBindings.get(action);
        return code != null ? code : action.getDefaultKeyCode();
    }

    /**
     * Returns a human-readable key name for the given action.
     *
     * @param action Gameplay action.
     * @return Key label (e.g. "A", "Space", "Left").
     */
    public String getKeyBindingName(final Action action) {
        return KeyEvent.getKeyText(getKeyBinding(action));
    }

    /**
     * Assigns a new key to an action. If another action already uses that key,
     * the two actions swap their bindings so no action is left unbound.
     *
     * @param action  Target gameplay action.
     * @param keyCode New KeyEvent code.
     * @return true if the binding succeeded, false if the key is reserved/invalid.
     */
    public boolean setKeyBinding(final Action action, final int keyCode) {
        ensureBindingsLoaded();
        if (!isValidBindableKey(keyCode))
            return false;

        int previousKey = getKeyBinding(action);
        for (Action other : Action.values()) {
            if (other != action && getKeyBinding(other) == keyCode) {
                this.keyBindings.put(other, previousKey);
                break;
            }
        }

        this.keyBindings.put(action, keyCode);
        saveBindings();
        return true;
    }

    /**
     * Returns true if the key bound to the given action is currently pressed.
     * Left/Right arrow keys remain active as secondary movement keys unless
     * explicitly bound to another action.
     *
     * @param action Gameplay action to check.
     * @return true if active.
     */
    public boolean isActionDown(final Action action) {
        int bound = getKeyBinding(action);
        if (bound >= 0 && bound < NUM_KEYS && keys[bound])
            return true;
        if (action == Action.MOVE_LEFT && !isKeyBoundToOther(KeyEvent.VK_LEFT, Action.MOVE_LEFT))
            return keys[KeyEvent.VK_LEFT];
        if (action == Action.MOVE_RIGHT && !isKeyBoundToOther(KeyEvent.VK_RIGHT, Action.MOVE_RIGHT))
            return keys[KeyEvent.VK_RIGHT];
        return false;
    }

    /** Checks whether keyCode is explicitly bound to an action other than excluded. */
    private boolean isKeyBoundToOther(final int keyCode, final Action excluded) {
        for (Action other : Action.values()) {
            if (other != excluded && getKeyBinding(other) == keyCode)
                return true;
        }
        return false;
    }

    /** Clears any pending key press before listening for a rebind. */
    public void clearLastKeyPressed() {
        this.lastKeyPressed = -1;
    }

    /**
     * Returns and consumes the most recent key pressed since
     * {@link #clearLastKeyPressed()}, or -1 if none.
     *
     * @return KeyEvent code or -1.
     */
    public int consumeLastKeyPressed() {
        int code = this.lastKeyPressed;
        this.lastKeyPressed = -1;
        return code;
    }

    /**
     * Returns true if the provided key is currently pressed.
     *
     * @param keyCode Key number to check.
     * @return Key state.
     */
    public boolean isKeyDown(final int keyCode) {
        if (keyCode < 0 || keyCode >= NUM_KEYS)
            return false;
        return keys[keyCode];
    }

    /**
     * Changes the state of the key to pressed.
     *
     * @param key Key pressed.
     */
    @Override
    public void keyPressed(final KeyEvent key) {
        final int code = key.getKeyCode();
        if (code < 0 || code >= NUM_KEYS)
            return;
        // Auto-repeat fires keyPressed again while a key is held, so only the
        // first event counts as a real press.
        if (keys[code])
            return;
        keys[code] = true;
        this.lastKeyPressed = code;
        if (code == KeyEvent.VK_M)
            toggleMute();
    }

    /**
     * Mutes or unmutes all audio. Bound to the M key on every screen, because
     * this manager is the only key listener attached to the frame.
     */
    private static void toggleMute() {
        final SoundManager sound = SoundManager.getInstance();
        sound.setMuted(!sound.isMuted());
    }

    /**
     * Changes the state of the key to not pressed.
     *
     * @param key Key released.
     */
    @Override
    public void keyReleased(final KeyEvent key) {
        if (key.getKeyCode() >= 0 && key.getKeyCode() < NUM_KEYS)
            keys[key.getKeyCode()] = false;
    }

    /**
     * Does nothing.
     *
     * @param key Key typed.
     */
    @Override
    public void keyTyped(final KeyEvent key) {
    }

    /**
     * Returns the current mouse X position.
     *
     * @return Current mouse X position.
     */
    public int getMouseX() {
        return mouseX;
    }

    /**
     * Returns the current mouse Y position.
     *
     * @return Current mouse Y position.
     */
    public int getMouseY() {
        return mouseY;
    }

    /**
     * Returns whether a mouse button is currently held down.
     *
     * @return true if a mouse button is held down.
     */
    public boolean isMousePressed() {
        return isClick;
    }

    /**
     * Updates the mouse position and records mouse movement.
     *
     * @param e Mouse movement event.
     */
    @Override
    public void mouseMoved(final MouseEvent e) {
        mouseX = e.getX();
        mouseY = e.getY();
        isMoved = true;
    }

    /**
     * Returns whether the mouse has moved since the last check.
     *
     * @return true if movement was recorded.
     */
    public boolean isMouseMoved() {
        boolean moved = isMoved;
        isMoved = false;
        return moved;
    }

    /**
     * Updates the mouse position and records movement while dragging.
     *
     * @param e Mouse drag event containing the current pointer position.
     */
    @Override
    public void mouseDragged(final MouseEvent e) {
        mouseMoved(e);
    }

    /**
     * Does nothing.
     *
     * @param e Mouse event.
     */
    @Override
    public void mouseClicked(final MouseEvent e) {
    }

    /**
     * Marks the mouse button as pressed.
     *
     * @param e Mouse event containing button and position information.
     */
    @Override
    public void mousePressed(final MouseEvent e) {
        mouseX = e.getX();
        mouseY = e.getY();
        isClick = true;
        if (e.getButton() == MouseEvent.BUTTON1)
            this.leftMousePressed = true;
    }

    /**
     * Marks the mouse buttons as released.
     *
     * @param e Mouse event containing button and position information.
     */
    @Override
    public void mouseReleased(final MouseEvent e) {
        isClick = false;
        mouseX = e.getX();
        mouseY = e.getY();
        if (e.getButton() == MouseEvent.BUTTON1)
            this.leftMousePressed = false;
    }

    /**
     * Does nothing.
     *
     * @param e Mouse event.
     */
    @Override
    public void mouseEntered(final MouseEvent e) {
    }

    /**
     * Clears the mouse button state when the mouse exits the component.
     *
     * @param e Mouse event.
     */
    @Override
    public void mouseExited(final MouseEvent e) {
        isClick = false;
        this.leftMousePressed = false;
    }

    /**
     * Returns whether the left mouse button is currently held down.
     *
     * @return true if the left mouse button is held down.
     */
    public boolean isLeftMousePressed() {
        return this.leftMousePressed;
    }
}