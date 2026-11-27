import student_reg.logIn_frame;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

/**
 * UI smoke test against the repository's real Swing login form.
 * Uses reflection only to access the original form's private username field.
 */
public class D5InvalidLoginUiTest {
    private static final String EXPECTED_MESSAGE =
            "Unsuccessful login. Please recheck input.";

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("target"));
        AtomicReference<logIn_frame> frameRef = new AtomicReference<>();
        AtomicReference<JTextField> usernameRef = new AtomicReference<>();
        AtomicReference<JPasswordField> passwordRef = new AtomicReference<>();
        AtomicReference<JButton> enterRef = new AtomicReference<>();

        SwingUtilities.invokeAndWait(() -> {
            try {
                logIn_frame frame = new logIn_frame();
                frame.setLocation(100, 100);
                frame.setVisible(true);

                // The repository declares these generated Swing fields private.
                Field usernameField = logIn_frame.class.getDeclaredField("user");
                usernameField.setAccessible(true);
                usernameRef.set((JTextField) usernameField.get(frame));

                passwordRef.set(findPasswordField(frame));
                enterRef.set(findButton(frame, "Enter"));
                frameRef.set(frame);
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });

        logIn_frame frame = frameRef.get();
        JTextField usernameField = usernameRef.get();
        JPasswordField passwordField = passwordRef.get();
        JButton enterButton = enterRef.get();
        if (frame == null || usernameField == null || passwordField == null || enterButton == null) {
            throw new AssertionError("Could not locate required controls in the real login form.");
        }

        SwingUtilities.invokeAndWait(() -> {
            usernameField.setText("D5TEST001");
            passwordField.setText("WrongPass123!");
        });

        Robot robot = new Robot();
        robot.setAutoDelay(120);
        robot.waitForIdle();
        Point p = enterButton.getLocationOnScreen();
        robot.mouseMove(p.x + enterButton.getWidth() / 2,
                        p.y + enterButton.getHeight() / 2);
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);

        boolean expectedDialog = waitForExpectedDialog(12000);
        Thread.sleep(500);

        // Capture the actual virtual desktop even if the assertion fails.
        Rectangle screen = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
        BufferedImage capture = robot.createScreenCapture(screen);
        ImageIO.write(capture, "png", new File("target/d5-invalid-login.png"));

        String result = expectedDialog
                ? "PASS: application displayed the expected invalid-login rejection dialog."
                : "FAIL: expected rejection dialog was not detected. Inspect screenshot and logs.";
        Files.writeString(Path.of("target/d5-invalid-login-result.txt"), result + System.lineSeparator());
        System.out.println(result);

        // Dismiss the modal dialog, then close the real application window.
        robot.keyPress(KeyEvent.VK_ENTER);
        robot.keyRelease(KeyEvent.VK_ENTER);
        Thread.sleep(250);
        SwingUtilities.invokeAndWait(frame::dispose);

        if (!expectedDialog) {
            throw new AssertionError("Expected rejection dialog was not displayed.");
        }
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
        if (component instanceof JLabel label && EXPECTED_MESSAGE.equals(label.getText())) {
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
            if (component instanceof JButton button && text.equals(button.getText())) return button;
            if (component instanceof Container child) {
                JButton found = findButton(child, text);
                if (found != null) return found;
            }
        }
        return null;
    }
}
