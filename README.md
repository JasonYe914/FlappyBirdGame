# FlappyBirdGame
Automated Flappy Bird game where birds learn to fly with a hand-written neural network, trained two ways:

- **Neuroevolution:** a genetic algorithm. 50 birds fly the same course, and the best ones are copied and
  mutated into the next generation.
- **Deep Q-learning:** reinforcement learning. A Double DQN learns how much future reward each action is
  worth, from every decision the bird makes.

Everything, including backpropagation, is written from scratch in plain Java with no libraries.

## Features
- **Two learning methods** that share the same environment and network code.
- **Live "brain" panel** in the top-left corner. It shows the circled bird's network as it decides: inputs,
  which hidden neurons fire, the signal along every connection (orange pushes up, blue pushes down), and
  the two output scores. The winning action is drawn in green.
- **Only live birds are drawn**, so you can see how much of the population is left.
- **Fast-forward:** press **F** to toggle 20x speed.
- **Headless training:** DQN trains in about 10 seconds and saves the best network it found.

## Project layout
- `FlappyBirdSimulation/src/`: Java source code
- `FlappyBirdSimulation/images/`: sprites (background, bird animation frames, pipes)

| File | Role |
|---|---|
| `FlappyEnvironment` | One bird and its pipes, with an RL interface: `reset()` and `step(action)` return state, reward and done |
| `Bird`, `Pipe` | Physics, collisions and sprites |
| `NeuralNetwork` | Network with one hidden layer (ReLU): forward pass, backprop, mutation, copy, save/load |
| `NeuroEvolution` | Genetic algorithm: 50 networks per generation, 2 elites kept, children mutated with Gaussian noise |
| `DeepQLearning` | Double DQN: replay buffer, target network, epsilon-greedy exploration, a decision every 3 frames |
| `gamePanel` | Draws any simulation and the live network diagram |
| `Main` | Picks the mode: `evolve`, `train` or `watch` |
| `EnvironmentCheck`, `NeuralNetworkCheck` | Self-checks with their own `main`, including a numerical gradient check of backprop |

## How it works
The bird sees three normalised numbers:
- the vertical offset to the centre of the next gap,
- the horizontal distance to the next pipe,
- its own velocity.

The network turns them into two scores, one for idle and one for flap, and the bird does whichever is
higher. Rewards are +0.1 per frame alive, +1 per pipe passed and −1 for dying.

- **Neuroevolution** never computes a gradient. It only compares how far each bird got.
- **DQN** trains the network so each score predicts the future reward of that action, using the Bellman
  target `reward + 0.99 × (value of the next state)`. Once training is done, it saves whichever network
  scored best on 10 fixed test courses.

## Requirements
JDK 16 or newer (records and switch expressions; the project is built with JDK 24). No third-party libraries.

## Run
    cd FlappyBirdSimulation
    javac -d out/production/FlappyBirdSimulation src/*.java
    cp images/*.png out/production/FlappyBirdSimulation/
    java -cp out/production/FlappyBirdSimulation Main [evolve | train | watch]

- **`evolve`** (default): watch a population evolve in a window.
- **`train`**: train a DQN agent headless (about 10 seconds) and save the best network to `dqn-weights.txt` in the current folder. The log shows the greedy test score every 10,000 decisions; 296 pipes is the maximum the test allows.
- **`watch`**: load `dqn-weights.txt` and watch the trained agent play. Run it from the same folder you trained in.

Run the checks with `java -cp out/production/FlappyBirdSimulation NeuralNetworkCheck` (or `EnvironmentCheck`).

The copy step puts the sprites on the classpath. IntelliJ does this automatically because `images/` is a resource folder. In cmd.exe, use `copy images\*.png out\production\FlappyBirdSimulation\`. In IntelliJ, set the mode under **Program arguments** in the `Main` run configuration.
