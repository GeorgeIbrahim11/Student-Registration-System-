import student_reg.logIn_frame;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

/**
 * UI smoke test for the repository's actual Swing login form.
 * It enters a known user ID with an incorrect password, clicks Enter,
 * verifies the application's rejection dialog, and captures the screen.
 */
public class D5InvalidLoginUiTest {
    private static final String EXPECTED_MESSAGE =
            "Unsuccessful login. Please recheck input.";

    public static void main(String[] args) throws Exception {
        AtomicReference<logIn_frame> frameRef = new AtomicReference<>();
        AtomicReference<JPasswordField> passwordRef = new AtomicReference<>();
        AtomicReference<JButton> enterRef = new AtomicReference<>();

        SwingUtilities.invokeAndWait(() -> {
            logIn_frame frame = new logIn_frame();
            frame.setLocation(100, 100);
            frame.setVisible(true);
            frameRef.set(frame);
            passwordRef.set(findPasswordField(frame));
            enterRef.set(findButton(frame, "Enter"));
        });

        logIn_frame frame = frameRef.get();
        JPasswordField passwordField = passwordRef.get();
        JButton enterButton = enterRef.get();
        if (passwordField == null || enterButton == null) {
            throw new AssertionError("Could not locate password field or Enter button in login UI.");
        }

        // Set test data in the real application controls.
        SwingUtilities.invokeAndWait(() -> {
            logIn_frame.user.setText("D5TEST001");
            passwordField.setText("WrongPass123!");
        });

        Robot robot = new Robot();
        robot.setAutoDelay(120);
        Point p = enterButton.getLocationOnScreen();
        robot.mouseMove(p.x + enterButton.getWidth() / 2,
                        p.y + enterButton.getHeight() / 2);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);

        if (!waitForExpectedDialog(10000)) {
            throw new AssertionError(
                    "Expected rejection dialog was not displayed. Check database/service connection.");
        }

        // Capture the actual app window and its rejection dialog from the virtual desktop.
        Thread.sleep(400);
        Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        BufferedImage capture = robot.createScreenCapture(screen);
        File output = new File("target/d5-invalid-login.png");
        output.getParentFile().mkdirs();
        ImageIO.write(capture, "png", output);

        System.out.println("PASS: invalid password was rejected by the real Swing login screen.");
        System.out.println("Evidence screenshot: " + output.getAbsolutePath());

        // Dismiss the modal message and close the app so the CI job exits cleanly.
        robot.keyPress(KeyEvent.VK_ENTER);
        robot.keyRelease(KeyEvent.VK_ENTER);
        Thread.sleep(250);
        SwingUtilities.invokeAndWait(frame::dispose);
    }

    private static boolean waitForExpectedDialog(long timeoutMs) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            AtomicReference<Boolean> found = new AtomicReference<>(false);
            SwingUtilities.invokeAndWait(() -> {
                for (Window window : Window.getWindows()) {
                    if (window.isShowing() && containsExpectedMessage(window)) {
                        found.set(true);
                        break;
                    }
                }
            });
            if (found.get()) return true;
            Thread.sleep(100);
        }
        return false;
    }

    private static boolean containsExpectedMessage(Component component) {
        if (component instanceof JLabel label
                && EXPECTED_MESSAGE.equals(label.getText())) {
            return true;
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                if (containsExpectedMessage(child)) return true;
            }
        }
        return false;
    }

    private static JPasswordField findPasswordField(Container parent) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JPasswordField field) return field;
            if (component instanceof Container child) {
                JPasswordField found = findPasswordField(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static JButton findButton(Container parent, String text) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JButton button && text.equals(button.getText())) {
                return button;
            }
            if (component instanceof Container child) {
                JButton found = findButton(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}

