# Guard the Vault Arcade Game

A tabletop arcade game built for Computer Systems Engineering Lab (COE421L) at the American University of Sharjah, Fall 2026. The project combines a Java desktop game, an embedded controller and a custom arcade cabinet.

## Project Gallery

![Completed Guard the Vault arcade machine](images/arcade%20game.jpg)

*The completed tabletop arcade cabinet with custom artwork, integrated display, joystick and push-button controls.*

## My contribution

I worked on hardware development, "Steady Sweep" and "Pause and Sweep" code, cabinet design and assembly as part of a four-person engineering team.

## Gameplay

Reach the vault before the countdown ends, avoid the moving security beam, and hold Action for two seconds beside the vault. Crates block movement and green hiding zones offer cover. The game includes three levels, two beam movement modes and a persistent local leaderboard.

## Engineering design

- Java Swing: game interface, collision detection, timing and scoring.
- Strategy design pattern: interchangeable Steady Sweep and Pause and Sweep beam behaviors.
- Arduino LilyPad: joystick and two push-button inputs.
- jSerialComm: serial communication at 9600 baud, with input validation and a 500 ms stale-input timeout.
- XBee-PRO S1: transparent wireless serial link tested by the team.

Controller → wired serial or XBee link → Java serial reader → game logic → Swing display.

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

The build and hardware were not independently retested for this portfolio.

## Credits

Team: Ahmed Almash, Rashed Alduwaihy, Rouda Alawadhi and Haleema Saud.

The team reported successful controller integration and positive student playtests. Generative AI tools were used to assist with serial troubleshooting and Java revisions, as documented in the original report.

This is a group academic project. Confirm team and university permission before redistributing the source publicly; no new open-source license is asserted here.
