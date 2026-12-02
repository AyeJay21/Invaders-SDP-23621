package screen;

import java.awt.Color;
import java.awt.event.KeyEvent;

import engine.Cooldown;
import engine.Core;
import engine.InputManager;
import engine.soundEngine.MenuSounds;
import engine.soundEngine.Sound;
import engine.soundEngine.SoundManager;

/**
 * Implements the settings screen.
 */
public class SettingsScreen extends Screen {
    /** Milliseconds between selection steps. */
    private static final int SELECTION_TIME = 200;
    /** Duration (ms) a temporary status hint stays visible. */
    private static final int STATUS_MESSAGE_DURATION = 1500;
    /** Spacing between key-binding rows. */
    private static final int SPACING = 26;
    /** Total selectable items: 0=BGM, 1=SFX, 2=Left, 3=Right, 4=Shoot, 5=Reset. */
    private static final int MENU_ITEM_COUNT = 6;
    /** Cooldown for menu selection and volume changes. */
    private final Cooldown selectionCooldown;
    /** Sound manager instance. */
    private final SoundManager soundManager = SoundManager.getInstance();
    /** Rebindable actions listed in order. */
    private final InputManager.Action[] actions = InputManager.Action.values();
    /** Current selected menu item (0..5). */
    private int currentMenuItem = 0;
    /** Vertical distance between the BGM and SFX sliders. */
    private static final int SLIDER_ROW_SPACING = 80;
    /** Slider currently being dragged, or -1 when none is active. */
    private int draggingSlider = -1;
    /** Whether the left mouse button was pressed on the previous frame. */
    private boolean mouseWasPressed;
    /** Action currently waiting for a new key press, or null when idle. */
    private InputManager.Action listeningAction = null;
    /** Temporary feedback text shown in the footer. */
    private String statusMessage = null;
    /** Expiration timestamp for {@link #statusMessage}. */
    private long statusMessageUntil = 0;

    /**
     * Constructor, establishes the properties of the screen.
     *
     * @param width  Screen width.
     * @param height Screen height.
     * @param fps    Frames per second, frame rate at which the game is run.
     */
    public SettingsScreen(final int width, final int height, final int fps) {
        super(width, height, fps);
        this.returnCode = 1;
        this.selectionCooldown = Core.getCooldown(SELECTION_TIME);
        this.selectionCooldown.reset();

        this.mouseWasPressed = this.inputManager.isLeftMousePressed();
    }

    /** Returns the current volume as a percentage. */
    private int getVolumePercent(final Sound.Category category) {
        return Math.round(this.soundManager.getVolume(category) * 100f);
    }

    /** Adjusts the selected category by the given percentage points. */
    private void adjustSelectedVolume(final int delta) {
        Sound.Category category = this.currentMenuItem == 0
                ? Sound.Category.BGM
                : Sound.Category.SFX;

        int percent = Math.max(0,
                Math.min(100, getVolumePercent(category) + delta));

        this.soundManager.setVolume(category, percent / 100f);
    }

    /** Displays a short status message in the bottom hint bar. */
    private void setStatusMessage(final String message) {
        this.statusMessage = message;
        this.statusMessageUntil = System.currentTimeMillis() + STATUS_MESSAGE_DURATION;
    }

    /** Enters key-capture mode for the specified action. */
    private void startListening(final InputManager.Action action) {
        this.listeningAction = action;
        this.inputManager.clearLastKeyPressed();
        MenuSounds.playMove();
    }

    /**
     * Starts the action.
     *
     * @return Next screen code.
     */
    public final int run() {
        super.run();
        return this.returnCode;
    }

    /**
     * Updates keyboard input, slider dragging, key rebinding and screen drawing.
     */
    @Override
    protected final void update() {
        super.update();

        boolean mousePressed = this.inputManager.isLeftMousePressed();

        if (this.inputDelay.checkFinished()) {
            if (this.listeningAction != null) {
                updateListeningForKey();
            } else if (this.inputManager.isKeyDown(KeyEvent.VK_ESCAPE)) {
                this.draggingSlider = -1;
                this.isRunning = false;
            } else {
                updateMouseControls(mousePressed);

                // Keyboard navigation is paused while a slider is being dragged.
                if (this.draggingSlider == -1
                        && this.selectionCooldown.checkFinished()) {

                    if (this.inputManager.isKeyDown(KeyEvent.VK_UP)
                            || this.inputManager.isKeyDown(KeyEvent.VK_W)) {
                        this.currentMenuItem = (this.currentMenuItem - 1 + MENU_ITEM_COUNT) % MENU_ITEM_COUNT;
                        MenuSounds.playMove();
                        this.selectionCooldown.reset();
                    } else if (this.inputManager.isKeyDown(KeyEvent.VK_DOWN)
                            || this.inputManager.isKeyDown(KeyEvent.VK_S)) {
                        this.currentMenuItem = (this.currentMenuItem + 1) % MENU_ITEM_COUNT;
                        MenuSounds.playMove();
                        this.selectionCooldown.reset();
                    } else if (this.currentMenuItem <= 1) {
                        if (this.inputManager.isKeyDown(KeyEvent.VK_LEFT)) {
                            adjustSelectedVolume(-10);
                            this.selectionCooldown.reset();
                        } else if (this.inputManager.isKeyDown(KeyEvent.VK_RIGHT)) {
                            adjustSelectedVolume(10);
                            this.selectionCooldown.reset();
                        }
                    } else if (this.inputManager.isKeyDown(KeyEvent.VK_SPACE)
                            || this.inputManager.isKeyDown(KeyEvent.VK_ENTER)) {
                        activateSelectedBindingItem();
                        this.selectionCooldown.reset();
                    }
                }
            }
        }

        this.mouseWasPressed = mousePressed;
        draw();
    }

    /** Captures the next key press while rebinding an action. */
    private void updateListeningForKey() {
        int pressedCode = this.inputManager.consumeLastKeyPressed();
        if (pressedCode == -1)
            return;

        if (pressedCode == KeyEvent.VK_ESCAPE) {
            this.listeningAction = null;
            this.selectionCooldown.reset();
            setStatusMessage("Rebind cancelled");
            return;
        }

        if (this.inputManager.setKeyBinding(this.listeningAction, pressedCode)) {
            String label = this.listeningAction.getLabel();
            String keyName = KeyEvent.getKeyText(pressedCode);
            this.listeningAction = null;
            this.selectionCooldown.reset();
            MenuSounds.playMove();
            setStatusMessage(label + " bound to " + keyName);
        } else {
            setStatusMessage("Reserved key! Choose another");
        }
    }

    /** Triggers rebind or reset for menu items 2..5. */
    private void activateSelectedBindingItem() {
        if (this.currentMenuItem >= 2 && this.currentMenuItem < 2 + this.actions.length) {
            startListening(this.actions[this.currentMenuItem - 2]);
        } else if (this.currentMenuItem == 2 + this.actions.length) {
            this.inputManager.resetDefaultBindings();
            MenuSounds.playMove();
            setStatusMessage("Default keys restored");
        }
    }

    /**
     * Adjusts volume while dragging and handles mouse hover/click on sliders
     * and key-binding rows.
     *
     * @param mousePressed Whether the left mouse button is currently held down.
     */
    private void updateMouseControls(final boolean mousePressed) {
        int mouseX = this.inputManager.getMouseX();
        int mouseY = this.inputManager.getMouseY();
        boolean moved = this.inputManager.isMouseMoved();
        boolean newClick = mousePressed && !this.mouseWasPressed;

        // Start dragging only when a new press occurs on a slider.
        if (newClick) {
            for (int index = 0; index < 2; index++) {
                boolean onTrack =
                        mouseX >= sliderLeft() - 6
                                && mouseX <= sliderLeft() + sliderWidth() + 6
                                && Math.abs(mouseY - sliderY(index)) <= 14;

                if (onTrack) {
                    this.draggingSlider = index;
                    this.currentMenuItem = index;
                    return;
                }
            }

            // Check clicks on key-binding rows (rows 1..4 -> items 2..5).
            for (int row = 1; row <= 4; row++) {
                int baselineY = bindingY(row);
                if (mouseY >= baselineY - 18 && mouseY <= baselineY + 8) {
                    this.currentMenuItem = row + 1;
                    activateSelectedBindingItem();
                    this.selectionCooldown.reset();
                    return;
                }
            }
        }

        // Keep adjusting the original slider until the button is released.
        if (this.draggingSlider != -1) {
            int percent = Math.round(
                    (mouseX - sliderLeft()) * 100f / sliderWidth());

            percent = Math.max(0, Math.min(100, percent));

            Sound.Category category = this.draggingSlider == 0
                    ? Sound.Category.BGM
                    : Sound.Category.SFX;

            this.soundManager.setVolume(category, percent / 100f);

            if (!mousePressed)
                this.draggingSlider = -1;
        } else if (moved && !mousePressed) {
            for (int index = 0; index < 2; index++) {
                boolean insideControl =
                        mouseX >= sliderLeft() - 6
                                && mouseX <= sliderLeft() + sliderWidth() + 6
                                && mouseY >= sliderY(index) - 36
                                && mouseY <= sliderY(index) + 14;

                if (insideControl) {
                    this.currentMenuItem = index;
                    return;
                }
            }

            for (int row = 1; row <= 4; row++) {
                int baselineY = bindingY(row);
                if (mouseY >= baselineY - 18 && mouseY <= baselineY + 8) {
                    this.currentMenuItem = row + 1;
                    return;
                }
            }
        }
    }

    /**
     * Returns the horizontal starting position of the volume sliders.
     *
     * @return Left edge of the slider tracks.
     */
    private int sliderLeft() {
        return this.getWidth() / 5;
    }

    /**
     * Returns the distance between the 0% and 100% positions.
     *
     * @return Slider track width in pixels.
     */
    private int sliderWidth() {
        return Math.max(1, this.getWidth() * 3 / 5);
    }

    /**
     * Returns the vertical centre of a volume slider.
     *
     * @param index Slider index: 0 for BGM, 1 for SFX.
     * @return Vertical centre of the slider track.
     */
    private int sliderY(final int index) {
        return this.getHeight() / 3 + index * SLIDER_ROW_SPACING;
    }

    /**
     * Returns the baseline of a key-binding row below the sliders.
     *
     * @param row Key-binding row index, starting from zero.
     * @return Vertical position of the text baseline.
     */
    private int bindingY(final int row) {
        return sliderY(1) + 52 + SPACING * row;
    }

    /**
     * Draws a horizontal volume slider with its label and percentage.
     *
     * @param index    Slider index: 0 for BGM, 1 for SFX.
     * @param label    Name displayed above the slider.
     * @param category Sound category whose volume is displayed.
     */
    private void drawVolumeSlider(final int index, final String label,
                                  final Sound.Category category) {

        int left = sliderLeft();
        int width = sliderWidth();
        int centerY = sliderY(index);
        int percent = getVolumePercent(category);
        int thumbX = left + Math.round(width * percent / 100f);

        Color color = this.currentMenuItem == index
                ? Color.GREEN
                : Color.WHITE;

        this.drawManager.drawMenuRow(
                this, label + "  " + percent + "%",
                centerY - 22, this.currentMenuItem == index);

        // Unfilled track.
        this.drawManager.fillBox(
                left, centerY - 3, width + 1, 6, Color.DARK_GRAY);

        // Filled portion showing the current volume.
        this.drawManager.fillBox(
                left, centerY - 3, thumbX - left, 6, color);

        // Slider handle.
        this.drawManager.fillBox(
                thumbX - 5, centerY - 9, 11, 18, Color.WHITE);
    }

    /**
     * Draws the volume sliders, interactive key bindings and footer.
     */
    private void draw() {
        this.drawManager.initDrawing(this);
        this.drawManager.drawScreenTitle(
                this, MenuItem.SETTINGS.getTitle());

        drawVolumeSlider(0, "BGM", Sound.Category.BGM);
        drawVolumeSlider(1, "SFX", Sound.Category.SFX);

        this.drawManager.drawMenuRow(
                this, "Key Bindings", bindingY(0), false);

        for (int i = 0; i < this.actions.length; i++) {
            InputManager.Action action = this.actions[i];
            int menuIndex = 2 + i;
            boolean selected = this.currentMenuItem == menuIndex;
            String valueText = this.listeningAction == action
                    ? "[Press a key...]"
                    : this.inputManager.getKeyBindingName(action);

            this.drawManager.drawMenuRow(
                    this, "- " + action.getLabel() + ": " + valueText + " -",
                    bindingY(i + 1), selected);
        }

        this.drawManager.drawMenuRow(
                this, "- Reset to Default -",
                bindingY(4), this.currentMenuItem == 5);

        String hints;
        if (this.listeningAction != null) {
            hints = "press any key to bind, esc to cancel";
        } else if (this.statusMessage != null
                && System.currentTimeMillis() < this.statusMessageUntil) {
            hints = this.statusMessage;
        } else {
            hints = "arrows move, space rebind, esc back";
        }

        this.drawManager.drawKeyHints(this, hints);
        this.drawManager.completeDrawing(this);
    }
}