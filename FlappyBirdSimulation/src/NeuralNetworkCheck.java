import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;

public class NeuralNetworkCheck {
    private static final double TOLERANCE = 1e-9;
    private static final double MAX_REASONABLE_SCORE = 2.0;
    private static int failures = 0;

    public static void main(String[] args) {
        run("hand-computed 2-2-1 network gives 7.0", NeuralNetworkCheck::checkKnownOutput);
        run("hidden biases are added", NeuralNetworkCheck::checkHiddenBiasIsUsed);
        run("random 3-16-2 network gives sensible scores", NeuralNetworkCheck::checkRandomNetworkScores);
        run("copy is independent of the original", NeuralNetworkCheck::checkCopyIsIndependent);
        run("backprop matches the numerical gradient", NeuralNetworkCheck::checkBackpropMatchesNumericalGradient);
        run("repeated training reaches the target", NeuralNetworkCheck::checkTrainingReachesTarget);
        run("save then load gives the same network", NeuralNetworkCheck::checkSaveLoadRoundTrip);

        System.out.println(failures == 0 ? "All checks passed." : failures + " check(s) failed.");
    }

    private static void run(String name, Runnable check) {
        try {
            check.run();
            System.out.println("PASS  " + name);
        } catch (RuntimeException e) {
            failures++;
            System.out.println("FAIL  " + name + ": " + e);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static NeuralNetwork handBuiltNetwork() {
        NeuralNetwork network = new NeuralNetwork(2, 2, 1, new Random(0));
        network.hiddenWeights[0] = new double[] { 1, 1 };
        network.hiddenWeights[1] = new double[] { 1, -1 };
        network.outputWeights[0] = new double[] { 2, 5 };
        network.outputBiases[0] = 1;
        return network;
    }

    private static void checkKnownOutput() {
        double[] output = handBuiltNetwork().predict(new double[] { 1, 2 });

        require(output.length == 1, "expected 1 output but got " + output.length);
        require(Math.abs(output[0] - 7.0) < TOLERANCE, "expected 7.0 but got " + output[0]);
    }

    private static void checkHiddenBiasIsUsed() {
        NeuralNetwork network = handBuiltNetwork();
        network.hiddenBiases[1] = 2;

        double[] output = network.predict(new double[] { 1, 2 });

        require(Math.abs(output[0] - 12.0) < TOLERANCE, "expected 12.0 but got " + output[0]);
    }

    private static void checkRandomNetworkScores() {
        double[] state = new FlappyEnvironment(42).reset();
        NeuralNetwork network = new NeuralNetwork(state.length, 16, 2, new Random(42));

        double[] scores = network.predict(state);

        require(scores.length == 2, "expected 2 scores but got " + scores.length);
        for (double score : scores) {
            require(!Double.isNaN(score), "a score is NaN: " + Arrays.toString(scores));
            require(Math.abs(score) < MAX_REASONABLE_SCORE, "scores are suspiciously large: " + Arrays.toString(scores));
        }
        require(scores[0] != scores[1], "both actions got exactly the same score: " + Arrays.toString(scores));
    }

    private static void checkCopyIsIndependent() {
        NeuralNetwork original = new NeuralNetwork(3, 16, 2, new Random(7));
        double[] input = { 0.1, 0.5, -0.2 };
        double[] originalScores = original.predict(input);

        NeuralNetwork copy = original.copy();
        require(copy != null, "copy() returned null");
        require(copy != original, "copy() returned the same object instead of a new one");
        require(Arrays.equals(copy.predict(input), originalScores), "a fresh copy gives different scores than the original");

        requireChangeLeavesOriginalAlone(original, input, originalScores, "hiddenWeights", c -> c.hiddenWeights[0][0] += 100);
        requireChangeLeavesOriginalAlone(original, input, originalScores, "hiddenBiases", c -> c.hiddenBiases[0] += 100);
        requireChangeLeavesOriginalAlone(original, input, originalScores, "outputWeights", c -> c.outputWeights[0][0] += 100);
        requireChangeLeavesOriginalAlone(original, input, originalScores, "outputBiases", c -> c.outputBiases[0] += 100);
    }

    /**
     * Compares the update train() makes with a slope measured by nudging each parameter up and down.
     * The target sits 0.5 away from the current score so the error stays inside train()'s [-1, 1] clip.
     */
    private static final class GradientCheck {
        private static final double NUDGE = 1e-5;
        private static final double LEARNING_RATE = 1e-3;
        private static final double GRADIENT_TOLERANCE = 1e-6;

        private final NeuralNetwork original = new NeuralNetwork(3, 5, 2, new Random(3));
        private final double[] input = { 0.3, -0.6, 0.9 };
        private final int action = FlappyEnvironment.ACTION_FLAP;
        private final double target = original.predict(input)[action] + 0.5;
        private final NeuralNetwork trained = original.copy();

        GradientCheck() {
            trained.train(input, action, target, LEARNING_RATE);
        }

        void requireMatches(String arrayName, Function<NeuralNetwork, double[][]> parameters) {
            double[][] before = parameters.apply(original);
            double[][] after = parameters.apply(trained);
            for (int row = 0; row < before.length; row++) {
                for (int column = 0; column < before[row].length; column++) {
                    double backpropGradient = (before[row][column] - after[row][column]) / LEARNING_RATE;
                    double numericalGradient = numericalGradient(parameters, row, column);
                    require(Math.abs(backpropGradient - numericalGradient) < GRADIENT_TOLERANCE,
                            arrayName + "[" + row + "][" + column + "]: backprop " + backpropGradient
                                    + " vs numerical " + numericalGradient);
                }
            }
        }

        private double numericalGradient(Function<NeuralNetwork, double[][]> parameters, int row, int column) {
            NeuralNetwork nudgedUp = original.copy();
            parameters.apply(nudgedUp)[row][column] += NUDGE;
            NeuralNetwork nudgedDown = original.copy();
            parameters.apply(nudgedDown)[row][column] -= NUDGE;
            return (loss(nudgedUp) - loss(nudgedDown)) / (2 * NUDGE);
        }

        private double loss(NeuralNetwork network) {
            double error = network.predict(input)[action] - target;
            return 0.5 * error * error;
        }
    }

    private static void checkBackpropMatchesNumericalGradient() {
        GradientCheck check = new GradientCheck();
        check.requireMatches("hiddenWeights", network -> network.hiddenWeights);
        check.requireMatches("hiddenBiases", network -> new double[][] { network.hiddenBiases });
        check.requireMatches("outputWeights", network -> network.outputWeights);
        check.requireMatches("outputBiases", network -> new double[][] { network.outputBiases });
    }

    private static void checkTrainingReachesTarget() {
        NeuralNetwork network = new NeuralNetwork(3, 16, 2, new Random(5));
        double[] input = { 0.2, 0.4, -0.1 };
        double target = 3.0;

        for (int i = 0; i < 500; i++) {
            network.train(input, FlappyEnvironment.ACTION_IDLE, target, 0.05);
        }

        double score = network.predict(input)[FlappyEnvironment.ACTION_IDLE];
        require(Math.abs(score - target) < 0.01, "expected a score near " + target + " but got " + score);
    }

    private static void checkSaveLoadRoundTrip() {
        try {
            NeuralNetwork network = new NeuralNetwork(3, 16, 2, new Random(9));
            Path file = Files.createTempFile("network", ".txt");
            file.toFile().deleteOnExit();
            double[] input = { 0.1, -0.3, 0.7 };

            network.save(file);
            NeuralNetwork loaded = NeuralNetwork.load(file);

            require(Arrays.equals(loaded.predict(input), network.predict(input)), "the loaded network scores differently");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void requireChangeLeavesOriginalAlone(NeuralNetwork original, double[] input, double[] originalScores,
                                                         String arrayName, Consumer<NeuralNetwork> changeCopy) {
        changeCopy.accept(original.copy());
        boolean originalUnchanged = Arrays.equals(original.predict(input), originalScores);
        require(originalUnchanged, "changing the copy's " + arrayName + " also changed the original, so that array is shared");
    }
}
