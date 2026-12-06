# FlappyBirdGame
Automated Flappy Bird game 

## Project layout
- `FlappyBirdSimulation/src/`: Java source code
- `FlappyBirdSimulation/images/`: image assets

## Requirements
JDK 8 or newer (the project is built with JDK 24). No third-party libraries.

## Run
    cd FlappyBirdSimulation
    javac -d out/production/FlappyBirdSimulation src/*.java
    cp images/*.png out/production/FlappyBirdSimulation/
    java -cp out/production/FlappyBirdSimulation Main

The copy step puts the sprites on the classpath (IntelliJ does this automatically because images/ is a resource folder; in cmd.exe use copy images\*.png out\production\FlappyBirdSimulation\).
