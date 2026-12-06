import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.swing.*;

public class Main {
    private static final Path WEIGHTS_FILE = Path.of("dqn-weights.txt");
    private static final int TRAINING_STEPS = 300_000;

    /** Replays a trained network forever, restarting whenever the bird dies. */
    private static final class TrainedAgentPlayback implements gamePanel.Simulation {
        private final NeuralNetwork network;
        private final FlappyEnvironment world;
        private double[] state;
        private int framesSinceReset = 0;
        private int attempts = 1;
        private int bestPipes = 0;

        TrainedAgentPlayback(NeuralNetwork network, long seed) {
            this.network = network;
            this.world = new FlappyEnvironment(seed);
            this.state = world.reset();
        }

        @Override
        public void tick() {
            if (world.isOver()) {
                state = world.reset();
                framesSinceReset = 0;
                attempts++;
                return;
            }
            // Must match the rhythm the network was trained with: choose, then coast until the next decision.
            boolean isDecisionFrame = framesSinceReset % DeepQLearning.FRAMES_PER_DECISION == 0;
            int action = isDecisionFrame ? network.bestAction(state) : FlappyEnvironment.ACTION_IDLE;
            state = world.step(action).nextState();
            framesSinceReset++;
            bestPipes = Math.max(bestPipes, world.pipesPassed());
        }

        @Override
        public List<FlappyEnvironment> worlds() {
            return List.of(world);
        }

        @Override
        public gamePanel.FeaturedBird featuredBird() {
            return new gamePanel.FeaturedBird(world, network, state);
        }

        @Override
        public List<String> statusLines() {
            return List.of(
                    "Trained DQN agent - attempt " + attempts,
                    "Pipes: " + world.pipesPassed(),
                    "Best: " + bestPipes);
        }
    }

    public static void main(String[] args) throws IOException {
        String mode = args.length > 0 ? args[0] : "evolve";
        switch (mode) {
            case "evolve" -> showWindow(new NeuroEvolution(System.nanoTime()));
            case "train" -> trainAndSave();
            case "watch" -> watchTrainedAgent();
            default -> System.out.println("Usage: java Main [evolve | train | watch]");
        }
    }

    private static void trainAndSave() throws IOException {
        System.out.println("Training DQN for " + TRAINING_STEPS + " decisions...");
        NeuralNetwork bestNetwork = new DeepQLearning(System.nanoTime()).train(TRAINING_STEPS);
        bestNetwork.save(WEIGHTS_FILE);
        System.out.println("Saved the best network to " + WEIGHTS_FILE.toAbsolutePath());
    }

    private static void watchTrainedAgent() throws IOException {
        if (!Files.exists(WEIGHTS_FILE)) {
            System.out.println(WEIGHTS_FILE.toAbsolutePath() + " not found; run 'java Main train' first.");
            return;
        }
        NeuralNetwork network = NeuralNetwork.load(WEIGHTS_FILE);
        showWindow(new TrainedAgentPlayback(network, System.nanoTime()));
    }

    private static void showWindow(gamePanel.Simulation simulation) {
        JFrame frame = new JFrame("Happy Bird Simulation");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(false);

        gamePanel panel = new gamePanel(simulation);
        frame.add(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        panel.requestFocus();
        frame.setVisible(true);
    }
}
