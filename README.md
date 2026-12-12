# Guard the Vault Arcade Game

A custom tabletop arcade system built for Computer Systems Engineering Lab (COE421L) at the American University of Sharjah, Fall 2026. The project combines a Java desktop game, an embedded controller and a custom arcade cabinet.

## Project Gallery

![Completed Guard the Vault arcade machine](images/arcade%20game.jpg)

*The completed tabletop arcade cabinet with custom artwork, integrated display and physical game controls.*

## My contribution

I contributed to hardware integration, cabinet design and assembly, and the Java implementations of the Steady Sweep and Pause and Sweep security-beam behaviors within a four-person engineering team.

## Engineering highlights

| Subsystem | Implementation |
|---|---|
| Game engine | Java Swing, timed gameplay, collision detection and three levels |
| Behavioral design | Strategy interface with two interchangeable beam-motion algorithms |
| Embedded interface | Analog input, digital switches and RGB feedback |
| Communication | Bidirectional serial protocol, asynchronous reader and stale-input protection |
| Physical product | Custom cabinet artwork, display integration and assembly |
| Persistence | Local leaderboard |

## Gameplay

Reach the vault before the countdown ends, avoid the moving security beam, and hold Action for two seconds beside the vault. Crates block movement and green hiding zones offer cover. The game includes three levels, two beam movement modes and a persistent local leaderboard.

## Engineering design

- Java Swing: game interface, collision detection, timing and scoring.
- Strategy design pattern: interchangeable Steady Sweep and Pause and Sweep beam behaviors.
- Arduino LilyPad: joystick and two push-button inputs.
- jSerialComm: serial communication at 9600 baud, with input validation and a 500 ms stale-input timeout.
- XBee-PRO S1: transparent wireless serial link tested by the team.

## Hardware–software architecture

```mermaid
flowchart LR
    A[Physical inputs] --> B[Arduino LilyPad]
    B -->|9600 baud input frames| C[Java serial reader]
    C --> D[Validated input snapshot]
    D --> E[Game engine]
    E --> F[Swing display]
    E -->|RGB commands| B
    E --> G[Local leaderboard]
```

The controller transmits input frames approximately every 30 ms (plus processing time). Java processes incoming data on a dedicated background thread and discards invalid frames. A 500 ms freshness check prevents stale input from remaining active. The return channel accepts R, G, B and O commands to control the RGB outputs.

### My beam-motion implementations

- [SteadySweep.java](src/guardthevault/SteadySweep.java): continuous eight-second traversal cycle, four seconds in each direction.
- [PauseAndSweep.java](src/guardthevault/PauseAndSweep.java): ten-second cycle with one-second pauses at both ends.
- [SweepStrategy.java](src/guardthevault/SweepStrategy.java): shared interface separating motion behavior from game logic.

### Explore the implementation

[Game engine](src/guardthevault/GamePanel.java) · [Serial interface](src/guardthevault/ArduinoInput.java) · [Leaderboard](src/guardthevault/Leaderboard.java) · [Controller firmware](controller/GuardTheVAultController/GuardTheVAultController.ino)

The archived firmware and Java interface document a joystick-based input protocol; the cabinet photograph documents the physical build. The setup instructions below describe the archived firmware.

## Repository layout

- `images/`: Completed arcade machine photograph.
- `src/guardthevault/`: Java source files.
- `controller/GuardTheVAultController/`: Arduino sketch.

## Running the project

1. Install a JDK and add the jSerialComm library to your Java project's classpath (the original dependency version was not supplied).
2. Import `src` into Eclipse or another Java IDE as a source folder.
3. Upload the controller sketch to the compatible Arduino board. Wire the joystick to A0/A1 and the Start/Action switches to digital pins 3/4 and ground, using the internal pull-ups.
4. Update the serial port constant in `ArduinoInput.java` to match your local receiver or controller port. Close other serial monitors before running the game.
5. Run `guardthevault.Main`. Use the physical controller for gameplay.

Local execution requires the serial hardware and Java dependency described above. The team reported successful integration and student playtests.

## Credits

Team: Ahmed Almash, Rashed Alduwaihy, Rouda Alawadhi and Haleema Saud.

The team reported successful controller integration and positive student playtests. Generative AI tools were used to assist with serial troubleshooting and Java revisions, as documented in the original report.

