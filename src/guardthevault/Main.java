package guardthevault;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

public class Main {

    private static JFrame window;
    private static JPanel menu;
    private static JButton start;
    private static JComboBox<String> sweepChoice;

    private static boolean menuStartReady;
    private static boolean menuStickReady;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::createWindow);
    }

    private static void createWindow() {
        boolean connected = ArduinoInput.INSTANCE.connect();

        window = new JFrame("Guard the Vault");
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.setMinimumSize(new Dimension(700, 520));

        menu = new JPanel(new GridBagLayout());
        menu.setBackground(new Color(16, 19, 25));
        menu.setPreferredSize(new Dimension(900, 650));

        GridBagConstraints layout = new GridBagConstraints();
        layout.gridx = 0;
        layout.fill = GridBagConstraints.HORIZONTAL;
        layout.insets = new Insets(9, 20, 9, 20);

        JLabel title = new JLabel("GUARD THE VAULT", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 42));
        title.setForeground(new Color(240, 185, 65));
        addRow(title, layout, 0);

        JLabel subtitle = new JLabel(
                "Hide from security. Crack the vault. Climb the rankings.",
                SwingConstants.CENTER);
        subtitle.setForeground(Color.LIGHT_GRAY);
        addRow(subtitle, layout, 1);

        sweepChoice = new JComboBox<>(new String[] {
            "Steady sweep", "Pause and sweep"
        });
        sweepChoice.setFont(new Font("SansSerif", Font.PLAIN, 17));
        addRow(sweepChoice, layout, 2);

        JLabel hint = new JLabel(
                "Joystick left/right: change sweep    |    START: play",
                SwingConstants.CENTER);
        hint.setForeground(Color.WHITE);
        addRow(hint, layout, 3);

        start = createButton("START");
        JButton instructions = createButton("INSTRUCTIONS");
        JButton rankings = createButton("TOP PLAYERS");
        JButton exit = createButton("EXIT");

        addRow(start, layout, 4);
        addRow(instructions, layout, 5);
        addRow(rankings, layout, 6);
        addRow(exit, layout, 7);

        start.addActionListener(e -> startGame());
        rankings.addActionListener(e -> Leaderboard.show(window));
        exit.addActionListener(e -> window.dispose());

        instructions.addActionListener(e -> JOptionPane.showMessageDialog(
                window,
                "Menu: move the joystick left or right to change sweep type.\n"
                + "Press START to begin.\n\n"
                + "Move: joystick or arrow keys.\n"
                + "Pause or resume: START or Enter.\n"
                + "Hide: stop fully inside a green zone.\n"
                + "Crack the vault: stand beside it and hold ACTION or Space.\n"
                + "Level complete: START or Enter for the next level.\n"
                + "Final score: START or Enter to finish.\n"
                + "Escape: leave the game and return to the menu.\n\n"
                + "Level 1: 3 strikes, 60 seconds.\n"
                + "Level 2: 2 strikes, 50 seconds.\n"
                + "Level 3: 1 strike, 40 seconds.\n"
                + "Crates block your movement but do not stop the sweep.",
                "HOW TO PLAY",
                JOptionPane.INFORMATION_MESSAGE));

        Timer menuTimer = new Timer(30, e -> pollMenuController());

        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                menuTimer.stop();
                window.setContentPane(new JPanel());
                ArduinoInput.INSTANCE.close();
            }
        });

        showMenu();
        window.pack();
        window.setLocationRelativeTo(null);
        window.setExtendedState(JFrame.MAXIMIZED_BOTH);
        window.setVisible(true);
        menuTimer.start();

        if (!connected) {
            JOptionPane.showMessageDialog(
                    window,
                    "Could not open the controller port.\n"
                    + "Close the XCTU console or Serial Monitor, then rerun.\n"
                    + "Keyboard controls are still available.");
        }
    }

    private static void pollMenuController() {
        if (window.getContentPane() != menu || !window.isActive()) {
            menuStartReady = false;
            menuStickReady = false;
            return;
        }

        ArduinoInput.Reading r = ArduinoInput.INSTANCE.read();

        if (r == null) {
            menuStartReady = false;
            menuStickReady = false;
            return;
        }

        // One change per deflection. A centered stick arms the next change.
        int offset = r.x - 503;
        if (Math.abs(offset) < 140) {
            menuStickReady = true;
        } else if (menuStickReady && Math.abs(offset) >= 200) {
            menuStickReady = false;
            int count = sweepChoice.getItemCount();
            int direction = offset > 0 ? -1 : 1;
            int next = Math.floorMod(
                    sweepChoice.getSelectedIndex() + direction, count);
            sweepChoice.setSelectedIndex(next);
        }

        // Returning to the menu while holding Start must not launch a game.
        if (!r.start) {
            menuStartReady = true;
        } else if (menuStartReady) {
            menuStartReady = false;
            startGame();
        }
    }

    private static void addRow(Component component,
                               GridBagConstraints layout, int row) {
        layout.gridy = row;
        menu.add(component, layout);
    }

    private static void startGame() {
        if (window.getContentPane() != menu) {
            return;
        }

        SweepStrategy strategy = sweepChoice.getSelectedIndex() == 0
                ? new SteadySweep()
                : new PauseAndSweep();

        GamePanel game = new GamePanel(strategy, Main::showMenu);
        window.getRootPane().setDefaultButton(null);
        window.setContentPane(game);
        window.revalidate();
        window.repaint();
        SwingUtilities.invokeLater(game::requestFocusInWindow);
    }

    private static void showMenu() {
        menuStartReady = false;
        menuStickReady = false;

        window.setContentPane(menu);
        window.getRootPane().setDefaultButton(start);
        window.revalidate();
        window.repaint();
        SwingUtilities.invokeLater(start::requestFocusInWindow);
    }

    private static JButton createButton(String text) {
        JButton button = new JButton(text);
        button.setFont(new Font("SansSerif", Font.BOLD, 19));
        button.setPreferredSize(new Dimension(440, 44));
        button.setFocusPainted(false);
        return button;
    }
}