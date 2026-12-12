package guardthevault;

import java.util.Scanner;
import com.fazecast.jSerialComm.SerialPort;

public final class ArduinoInput {

    public static final ArduinoInput INSTANCE = new ArduinoInput();

    private static final String PORT = "/dev/cu.usbserial-A901JY5L";

    public static final class Reading {
        public final int x;
        public final int y;
        public final boolean start;
        public final boolean action;
        private final long receivedAt;

        private Reading(int x, int y, boolean start, boolean action) {
            this.x = x;
            this.y = y;
            this.start = start;
            this.action = action;
            this.receivedAt = System.nanoTime();
        }
    }

    private volatile Reading latest;
    private SerialPort port;

    private ArduinoInput() {
    }

    public synchronized boolean connect() {
        if (port != null && port.isOpen()) {
            return true;
        }

        latest = null;
        final SerialPort opened;

        try {
            opened = SerialPort.getCommPort(PORT);
            opened.setComPortParameters(
                    9600, 8, SerialPort.ONE_STOP_BIT, SerialPort.NO_PARITY);
            opened.setFlowControl(SerialPort.FLOW_CONTROL_DISABLED);
            opened.setComPortTimeouts(
                    SerialPort.TIMEOUT_READ_SEMI_BLOCKING, 0, 0);

            if (!opened.openPort()) {
                System.err.println("Could not open " + PORT
                        + ". Close the XCTU console and try again.");
                return false;
            }
        } catch (RuntimeException e) {
            System.err.println("Could not connect to " + PORT
                    + ": " + e.getMessage());
            return false;
        }

        port = opened;
        System.out.println("Opened XBee receiver port: " + PORT);

        Thread reader = new Thread(() -> {
            try (Scanner scanner = new Scanner(
                    opened.getInputStream(), "US-ASCII")) {

                while (opened.isOpen() && scanner.hasNextLine()) {
                    // The LilyPad sends: I,x,y,start,action
                    String[] fields = scanner.nextLine().trim().split(",");
                    if (fields.length != 5 || !"I".equals(fields[0].trim())) {
                        continue;
                    }

                    try {
                        int x = Integer.parseInt(fields[1].trim());
                        int y = Integer.parseInt(fields[2].trim());
                        int start = Integer.parseInt(fields[3].trim());
                        int action = Integer.parseInt(fields[4].trim());

                        if (x >= 0 && x <= 1023
                                && y >= 0 && y <= 1023
                                && (start == 0 || start == 1)
                                && (action == 0 || action == 1)) {
                            latest = new Reading(x, y, start == 1, action == 1);
                        }
                    } catch (NumberFormatException ignored) {
                        // Skip this line and read the next one.
                    }
                }
            } catch (Exception e) {
                if (opened.isOpen()) {
                    System.err.println("XBee read error: " + e.getMessage());
                }
            } finally {
                opened.closePort();
            }
        }, "ArduinoGameReader");

        reader.setDaemon(true);
        reader.start();
        return true;
    }

    public Reading read() {
        Reading reading = latest;

        // Release the controls if no valid input arrived for half a second.
        if (reading == null
                || System.nanoTime() - reading.receivedAt > 500_000_000L) {
            return null;
        }

        return reading;
    }

    public synchronized void setColour(char colour) {
        // R = red, G = green, B = blue, O = off.
        if (colour != 'R' && colour != 'G'
                && colour != 'B' && colour != 'O') {
            return;
        }

        if (port != null && port.isOpen()) {
            byte[] message = { (byte) colour };
            port.writeBytes(message, message.length);
        }
    }

    public synchronized void close() {
        if (port != null && port.isOpen()) {
            setColour('O');
            port.closePort();
        }
        port = null;
        latest = null;
    }
}