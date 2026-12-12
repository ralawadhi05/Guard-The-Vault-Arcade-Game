package guardthevault;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Rectangle2D;
import java.util.HashSet;
import java.util.Set;
import javax.swing.*;

public class GamePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private enum State {
        PLAYING, PAUSED, LEVEL_COMPLETE, FINISHED, LEAVING
    }

    private static final int WIDTH = 900;
    private static final int HEIGHT = 650;
    private static final double SPEED = 210;
    private static final double CRACK_SECONDS = 2.0;

    private static final Color GOLD = new Color(240, 185, 65);
    private static final Color GREEN = new Color(75, 225, 145);
    private static final Color BACKGROUND = new Color(12, 15, 21);

    private final SweepStrategy strategy;
    private final Runnable returnToMenu;
    private final Set<String> keys = new HashSet<>();
    private final Timer timer;

    private final Rectangle2D.Double player =
            new Rectangle2D.Double(60, 540, 24, 24);
    private final Rectangle vault = new Rectangle(780, 85, 76, 88);

    private Rectangle[] obstacles;
    private Rectangle[] hidingZones;

    private State state = State.PLAYING;
    private long lastTick;
    private int level = 1;
    private int strikes;
    private int totalScore;
    private int lastLevelPoints;

    private double elapsed;
    private double sweepTime;
    private double sweepX;
    private double crackProgress;
    private double strikeFlash;

    private boolean hidden;
    private boolean wasExposed;
    private boolean startReady;
    private boolean enterDown;

    private String result = "";

    public GamePanel(SweepStrategy strategy, Runnable returnToMenu) {
        this.strategy = strategy;
        this.returnToMenu = returnToMenu;

        setPreferredSize(new Dimension(WIDTH, HEIGHT));
        setBackground(BACKGROUND);
        setFocusable(true);

        timer = new Timer(16, e -> tick());

        bindHeld("LEFT");
        bindHeld("RIGHT");
        bindHeld("UP");
        bindHeld("DOWN");
        bindHeld("SPACE");

        bind("pressed ENTER", "enterDown", () -> {
            if (!enterDown) {
                enterDown = true;
                handleStart();
            }
        });
        bind("released ENTER", "enterUp", () -> enterDown = false);

        bind("pressed ESCAPE", "escape", () -> {
            if (state == State.FINISHED) {
                finishAndReturn();
            } else if (state != State.LEAVING) {
                leaveGame();
            }
        });

        addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                keys.clear();
                enterDown = false;
            }
        });

        loadLevel();
    }

    private void bindHeld(String key) {
        bind("pressed " + key, key + "_ON", () -> keys.add(key));
        bind("released " + key, key + "_OFF", () -> keys.remove(key));
    }

    private void bind(String stroke, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(stroke), name);

        getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent event) {
                action.run();
            }
        });
    }

    @Override
    public void addNotify() {
        super.addNotify();
        // Require a release after the Start press that opened the game.
        startReady = false;
        lastTick = System.nanoTime();
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        keys.clear();
        super.removeNotify();
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastTick) / 1_000_000_000.0);
        lastTick = now;

        if (state == State.LEAVING) {
            return;
        }

        ArduinoInput.Reading r = ArduinoInput.INSTANCE.read();

        if (r == null) {
            startReady = false;
        } else if (!r.start) {
            startReady = true;
        } else if (startReady) {
            startReady = false;
            handleStart();
            return;
        }

        // Keep polling Start while paused, but freeze the entire game.
        if (state == State.PLAYING) {
            updateGame(dt, r);
        }

        repaint();
    }

    private void handleStart() {
        switch (state) {
            case PLAYING:
                state = State.PAUSED;
                keys.clear();
                break;

            case PAUSED:
                state = State.PLAYING;
                lastTick = System.nanoTime();
                break;

            case LEVEL_COMPLETE:
                level++;
                loadLevel();
                break;

            case FINISHED:
                finishAndReturn();
                return;

            case LEAVING:
                return;
        }

        repaint();
    }

    private void finishAndReturn() {
        if (state != State.FINISHED) {
            return;
        }

        state = State.LEAVING;
        timer.stop();
        keys.clear();

        try {
            if (totalScore > 0) {
                Leaderboard.submit(this, totalScore);
            }
        } finally {
            if (isDisplayable()) {
                returnToMenu.run();
            }
        }
    }

    private void leaveGame() {
        state = State.LEAVING;
        timer.stop();
        keys.clear();
        returnToMenu.run();
    }

    private void loadLevel() {
        state = State.PLAYING;
        strikes = 0;
        elapsed = 0;
        sweepTime = 0;
        crackProgress = 0;
        strikeFlash = 0;
        hidden = false;
        wasExposed = false;
        player.setRect(60, 540, 24, 24);
        keys.clear();

        if (level == 1) {
            obstacles = new Rectangle[] {
                new Rectangle(220, 370, 120, 80),
                new Rectangle(570, 230, 120, 80)
            };
            hidingZones = new Rectangle[] {
                new Rectangle(230, 465, 100, 65),
                new Rectangle(580, 325, 100, 65)
            };
        } else if (level == 2) {
            obstacles = new Rectangle[] {
                new Rectangle(180, 390, 120, 70),
                new Rectangle(380, 220, 90, 160),
                new Rectangle(600, 400, 130, 70)
            };
            hidingZones = new Rectangle[] {
                new Rectangle(190, 475, 100, 65),
                new Rectangle(485, 255, 75, 100),
                new Rectangle(615, 485, 100, 65)
            };
        } else {
            obstacles = new Rectangle[] {
                new Rectangle(160, 420, 110, 80),
                new Rectangle(350, 280, 100, 140),
                new Rectangle(540, 410, 120, 75),
                new Rectangle(620, 190, 110, 100)
            };
            hidingZones = new Rectangle[] {
                new Rectangle(175, 515, 80, 65),
                new Rectangle(365, 435, 75, 65),
                new Rectangle(555, 500, 90, 65),
                new Rectangle(635, 305, 80, 65)
            };
        }

        sweepX = sweepPosition(0);
        lastTick = System.nanoTime();
        repaint();
    }

    private int maximumStrikes() {
        return 4 - level;
    }

    private int timeLimit() {
        return 70 - level * 10;
    }

    private int secondsLeft() {
        return Math.max(0, (int) Math.ceil(timeLimit() - elapsed));
    }

    private int levelPoints() {
        return Math.max(100, 1000 + secondsLeft() * 20 - strikes * 150);
    }

    private double sweepPosition(double time) {
        double multiplier = 1.0 + (level - 1) * 0.3;
        return 25 + strategy.positionAt(time * multiplier, 850);
    }

    private int joystickAxis(int value, int centre) {
        int delta = value - centre;
        if (Math.abs(delta) < 200) {
            return 0;
        }
        // Both axes were reversed in your working controller.
        return delta > 0 ? -1 : 1;
    }

    private void updateGame(double dt, ArduinoInput.Reading r) {
        double dx = 0;
        double dy = 0;

        if (keys.contains("LEFT"))  dx--;
        if (keys.contains("RIGHT")) dx++;
        if (keys.contains("UP"))    dy--;
        if (keys.contains("DOWN"))  dy++;

        if (r != null) {
            dx = Math.max(-1, Math.min(1, dx + joystickAxis(r.x, 503)));
            dy = Math.max(-1, Math.min(1, dy + joystickAxis(r.y, 515)));
        }

        boolean moving = dx != 0 || dy != 0;
        if (moving) {
            double length = Math.hypot(dx, dy);
            movePlayer(dx / length * SPEED * dt, dy / length * SPEED * dt);
        }

        hidden = false;
        if (!moving) {
            for (Rectangle zone : hidingZones) {
                if (zone.contains(player)) {
                    hidden = true;
                    break;
                }
            }
        }

        elapsed += dt;
        strikeFlash = Math.max(0, strikeFlash - dt);

        double oldSweep = sweepX;
        sweepTime += dt;
        sweepX = sweepPosition(sweepTime);

        Rectangle2D crossed = new Rectangle2D.Double(
                Math.min(oldSweep, sweepX) - 10, 75,
                Math.abs(sweepX - oldSweep) + 20, 520);

        boolean exposed = !hidden && crossed.intersects(player);

        if (exposed && !wasExposed) {
            strikes++;
            crackProgress = 0;
            strikeFlash = 0.8;
            if (strikes >= maximumStrikes()) {
                finishRun("GAME OVER — Security caught you!");
                return;
            }
        }

        wasExposed = exposed;

        boolean action = keys.contains("SPACE") || (r != null && r.action);

        if (nearVault() && action && !moving && !exposed) {
            crackProgress += dt;
        } else {
            crackProgress = Math.max(0, crackProgress - dt * 0.35);
        }

        if (elapsed >= timeLimit()) {
            finishRun("GAME OVER — Time ran out!");
        } else if (crackProgress >= CRACK_SECONDS) {
            lastLevelPoints = levelPoints();
            totalScore += lastLevelPoints;
            keys.clear();

            if (level < 3) {
                state = State.LEVEL_COMPLETE;
            } else {
                finishRun("YOU WIN — All three vaults cracked!");
            }
        }
    }

    private void finishRun(String message) {
        result = message;
        state = State.FINISHED;
        keys.clear();
    }

    private void movePlayer(double dx, double dy) {
        double oldX = player.x;
        player.x = Math.max(25, Math.min(875 - player.width, player.x + dx));
        if (blocked()) {
            player.x = oldX;
        }

        double oldY = player.y;
        player.y = Math.max(75, Math.min(595 - player.height, player.y + dy));
        if (blocked()) {
            player.y = oldY;
        }
    }

    private boolean blocked() {
        if (player.intersects(vault)) {
            return true;
        }
        for (Rectangle box : obstacles) {
            if (player.intersects(box)) {
                return true;
            }
        }
        return false;
    }

    private boolean nearVault() {
        Rectangle area = new Rectangle(vault);
        area.grow(32, 32);
        return area.intersects(player);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();

        try {
            double scale = Math.min(getWidth() / (double) WIDTH,
                                    getHeight() / (double) HEIGHT);
            if (scale <= 0) {
                return;
            }

            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                               RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate((getWidth() - WIDTH * scale) / 2.0,
                        (getHeight() - HEIGHT * scale) / 2.0);
            g.scale(scale, scale);
            g.clipRect(0, 0, WIDTH, HEIGHT);

            drawBoard(g);
            drawPlayer(g);
            drawHud(g);
            drawOverlay(g);
        } finally {
            g.dispose();
        }
    }

    private void drawBoard(Graphics2D g) {
        Color[] floors = {
            new Color(25, 32, 42), new Color(31, 28, 43),
            new Color(42, 25, 29)
        };

        g.setColor(floors[level - 1]);
        g.fillRoundRect(20, 70, 860, 530, 12, 12);

        g.setColor(new Color(255, 255, 255, 12));
        for (int x = 25; x < 880; x += 40) g.drawLine(x, 75, x, 595);
        for (int y = 75; y < 600; y += 40) g.drawLine(25, y, 875, y);

        for (Rectangle z : hidingZones) {
            g.setColor(new Color(32, 140, 91, 85));
            g.fillRoundRect(z.x, z.y, z.width, z.height, 12, 12);
            g.setColor(GREEN);
            g.drawRoundRect(z.x, z.y, z.width, z.height, 12, 12);
            font(g, Font.BOLD, 11);
            g.drawString("HIDE", z.x + 12, z.y + 18);
        }

        for (Rectangle b : obstacles) {
            g.setColor(new Color(0, 0, 0, 90));
            g.fillRoundRect(b.x + 5, b.y + 6, b.width, b.height, 8, 8);
            g.setPaint(new GradientPaint(b.x, b.y, new Color(123, 101, 70),
                    b.x, b.y + b.height, new Color(63, 57, 48)));
            g.fillRoundRect(b.x, b.y, b.width, b.height, 8, 8);
            g.setColor(new Color(193, 164, 108));
            g.drawRoundRect(b.x, b.y, b.width, b.height, 8, 8);
            g.drawRect(b.x + 8, b.y + 8, b.width - 16, b.height - 16);
            g.drawLine(b.x + 8, b.y + 8,
                       b.x + b.width - 8, b.y + b.height - 8);
        }

        int x = vault.x, y = vault.y, w = vault.width, h = vault.height;
        g.setPaint(new GradientPaint(x, y, new Color(250, 204, 91),
                x + w, y + h, new Color(143, 92, 24)));
        g.fillRoundRect(x, y, w, h, 12, 12);
        g.setColor(new Color(55, 42, 25));
        g.setStroke(new BasicStroke(3));
        g.drawRoundRect(x + 6, y + 6, w - 12, h - 12, 8, 8);
        g.drawOval(x + 20, y + 25, 36, 36);
        g.drawLine(x + 38, y + 25, x + 38, y + 61);
        g.drawLine(x + 20, y + 43, x + 56, y + 43);

        int beam = (int) Math.round(sweepX);
        for (int bw = 40; bw >= 20; bw -= 4) {
            g.setColor(new Color(255, 45, 65, 14));
            g.fillRect(beam - bw / 2, 75, bw, 520);
        }
        g.setColor(new Color(255, 50, 65, 60));
        g.fillRect(beam - 10, 75, 20, 520);
        g.setColor(new Color(255, 95, 105));
        g.setStroke(new BasicStroke(2));
        g.drawLine(beam, 75, beam, 595);
    }

    private void drawPlayer(Graphics2D g) {
        int x = (int) player.x, y = (int) player.y;
        g.setColor(new Color(0, 0, 0, 100));
        g.fillOval(x - 3, y + 17, 30, 12);
        g.setColor(hidden ? GREEN : new Color(75, 196, 230));
        g.fillOval(x, y, 24, 24);
        g.setColor(new Color(22, 32, 43));
        g.fillRoundRect(x + 3, y + 7, 18, 10, 5, 5);
        g.setColor(Color.WHITE);
        g.fillRect(x + 6, y + 10, 3, 3);
        g.fillRect(x + 15, y + 10, 3, 3);

        if (hidden) {
            g.setColor(GREEN);
            font(g, Font.BOLD, 11);
            g.drawString("HIDDEN", x - 11, y - 8);
        }
    }

    private void drawHud(Graphics2D g) {
        g.setColor(GOLD);
        font(g, Font.BOLD, 22);
        g.drawString("GUARD THE VAULT", 25, 30);

        g.setColor(Color.WHITE);
        font(g, Font.BOLD, 14);
        g.drawString("LEVEL " + level + " / 3", 310, 28);
        g.drawString("TIME " + secondsLeft(), 435, 28);
        g.drawString("STRIKES " + strikes + " / " + maximumStrikes(), 545, 28);
        g.drawString("SCORE " + totalScore, 730, 28);

        g.setColor(Color.LIGHT_GRAY);
        font(g, Font.PLAIN, 12);
        g.drawString("Green zones: stop to hide immediately", 25, 53);
        g.drawString("LEVEL PTS: " + levelPoints(), 545, 53);
        g.drawString(ArduinoInput.INSTANCE.read() != null
                ? "ARDUINO CONNECTED" : "KEYBOARD MODE", 730, 53);

        font(g, Font.PLAIN, 13);
        if (nearVault() && state == State.PLAYING) {
            g.drawString("Stop and hold ACTION / SPACE to crack the vault", 25, 625);
            g.setColor(new Color(35, 38, 45));
            g.fillRoundRect(610, 608, 260, 20, 8, 8);
            g.setColor(GOLD);
            int width = (int) (260 * Math.min(1, crackProgress / CRACK_SECONDS));
            g.fillRoundRect(610, 608, width, 20, 8, 8);
        } else {
            g.drawString("Joystick: move    ACTION: crack vault    "
                    + "START: pause / resume    ESC: menu", 25, 625);
        }

        if (strikeFlash > 0 && state == State.PLAYING) {
            g.setColor(new Color(255, 45, 65, 100));
            g.setStroke(new BasicStroke(5));
            g.drawRoundRect(22, 72, 856, 526, 12, 12);
        }
    }

    private void drawOverlay(Graphics2D g) {
        if (state == State.PLAYING || state == State.LEAVING) {
            return;
        }

        g.setColor(new Color(0, 0, 0, 210));
        g.fillRoundRect(20, 70, 860, 530, 12, 12);
        g.setColor(GOLD);
        font(g, Font.BOLD, 27);

        if (state == State.PAUSED) {
            centered(g, "PAUSED", 285);
            g.setColor(Color.WHITE);
            font(g, Font.PLAIN, 18);
            centered(g, "Press START or Enter to resume", 340);

        } else if (state == State.LEVEL_COMPLETE) {
            centered(g, "VAULT CRACKED — LEVEL " + level + " COMPLETE", 255);
            g.setColor(Color.WHITE);
            font(g, Font.PLAIN, 17);
            centered(g, "Base: 1000    Time bonus: " + secondsLeft() * 20
                    + "    Strike penalty: " + strikes * 150, 305);
            centered(g, "Level points: " + lastLevelPoints
                    + "    Total score: " + totalScore, 340);
            font(g, Font.BOLD, 18);
            centered(g, "Press START or Enter for level " + (level + 1), 400);

        } else if (state == State.FINISHED) {
            centered(g, result, 275);
            g.setColor(Color.WHITE);
            font(g, Font.BOLD, 19);
            centered(g, "Final score: " + totalScore, 330);
            font(g, Font.PLAIN, 17);
            centered(g, "Press START or Enter to finish and return to the menu", 385);
        }
    }

    private void font(Graphics2D g, int style, int size) {
        g.setFont(new Font("SansSerif", style, size));
    }

    private void centered(Graphics2D g, String text, int y) {
        int width = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (WIDTH - width) / 2, y);
    }
}