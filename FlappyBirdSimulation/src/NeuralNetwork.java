import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Random;
import java.util.StringJoiner;

public class NeuralNetwork {
    final int inputSize, hiddenSize, outputSize;
    final double[][] hiddenWeights;   // [hiddenSize][inputSize]
    final double[] hiddenBiases;      // [hiddenSize]
    final double[][] outputWeights;   // [outputSize][hiddenSize]
    final double[] outputBiases;      // [outputSize]

    public NeuralNetwork(int inputSize, int hiddenSize, int outputSize, Random random) {
        this.inputSize = inputSize;
        this.hiddenSize = hiddenSize;
        this.outputSize = outputSize;
        hiddenWeights = randomWeights(hiddenSize, inputSize, random);
        hiddenBiases = new double[hiddenSize];
        outputWeights = randomWeights(outputSize, hiddenSize, random);
        outputBiases = new double[outputSize];
    }

    private static double[][] randomWeights(int rows, int columns, Random random) {
        double scale = Math.sqrt(2.0 / columns);
        double[][] weights = new double[rows][columns];
        for (int i = 0; i < rows; i++){
            for (int j = 0; j < columns; j++){
                weights[i][j] = random.nextGaussian() * scale; 
            }
        }
       
        return weights;
    }

    public double[] predict(double[] input) {
        double[] hidden = hiddenActivations(input);
        return outputValues(hidden);
    }

    double[] hiddenActivations(double[] input) {
        double[] hidden = new double[hiddenSize]; 
        for (int j = 0; j < hiddenBiases.length; j++){
            double sum = hiddenBiases[j];
            for (int i = 0; i < input.length; i++){
                sum += hiddenWeights[j][i] * input[i]; 
            }
            hidden[j] = Math.max(0, sum); 
        }

        return hidden; 
    }
    private double[] outputValues(double[] hidden) {
        double[] output = new double[outputSize];
        for (int k = 0; k < outputSize; k++){
            double sum = outputBiases[k];
            for (int j = 0; j < hidden.length; j++){
                sum += outputWeights[k][j] * hidden[j];
            }
            output[k] = sum;
        }
        return output;
    }

    public int bestAction(double[] input) {
        double[] scores = predict(input);
        int bestIndex = 0;
        for (int k = 1; k < scores.length; k++) {
            if (scores[k] > scores[bestIndex]) {
                bestIndex = k;
            }
        }
        return bestIndex;
    }

    public void mutate(double strength, Random random) {
        addNoise(hiddenWeights, strength, random);
        addNoise(outputWeights, strength, random);
        addNoise(new double[][] { hiddenBiases, outputBiases }, strength, random);
    }

    private static void addNoise(double[][] matrix, double strength, Random random) {
        for (double[] row : matrix) {
            for (int column = 0; column < row.length; column++) {
                row[column] += random.nextGaussian() * strength;
            }
        }
    }

    /**
     * One gradient-descent step that moves the score of {@code action} toward {@code target}.
     * The other actions get no error because we have no new information about them.
     */
    public void train(double[] input, int action, double target, double learningRate) {
        double[] hidden = hiddenActivations(input);
        double[] output = outputValues(hidden);
        // Clipping the error to [-1, 1] is the gradient of the Huber loss; it stops one surprising
        // transition from producing a huge update, which is the usual way DQN training blows up.
        double outputError = Math.max(-1, Math.min(1, output[action] - target));

        double[] hiddenErrors = hiddenErrors(hidden, action, outputError);
        updateOutputLayer(hidden, action, outputError, learningRate);
        updateHiddenLayer(input, hiddenErrors, learningRate);
    }

    private double[] hiddenErrors(double[] hidden, int action, double outputError) {
        double[] errors = new double[hiddenSize];
        for (int j = 0; j < hiddenSize; j++) {
            boolean neuronWasActive = hidden[j] > 0;
            errors[j] = neuronWasActive ? outputWeights[action][j] * outputError : 0;
        }
        return errors;
    }

    private void updateOutputLayer(double[] hidden, int action, double outputError, double learningRate) {
        for (int j = 0; j < hiddenSize; j++) {
            outputWeights[action][j] -= learningRate * outputError * hidden[j];
        }
        outputBiases[action] -= learningRate * outputError;
    }

    private void updateHiddenLayer(double[] input, double[] hiddenErrors, double learningRate) {
        for (int j = 0; j < hiddenSize; j++) {
            for (int i = 0; i < inputSize; i++) {
                hiddenWeights[j][i] -= learningRate * hiddenErrors[j] * input[i];
            }
            hiddenBiases[j] -= learningRate * hiddenErrors[j];
        }
    }

    public void save(Path file) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(file))) {
            writer.println(inputSize + " " + hiddenSize + " " + outputSize);
            writeMatrix(writer, hiddenWeights);
            writeMatrix(writer, new double[][] { hiddenBiases });
            writeMatrix(writer, outputWeights);
            writeMatrix(writer, new double[][] { outputBiases });
        }
    }

    private static void writeMatrix(PrintWriter writer, double[][] matrix) {
        for (double[] row : matrix) {
            StringJoiner line = new StringJoiner(" ");
            for (double value : row) {
                line.add(Double.toString(value));
            }
            writer.println(line);
        }
    }

    public static NeuralNetwork load(Path file) throws IOException {
        Iterator<String> tokens = Arrays.asList(Files.readString(file).trim().split("\\s+")).iterator();
        int inputSize = Integer.parseInt(tokens.next());
        int hiddenSize = Integer.parseInt(tokens.next());
        int outputSize = Integer.parseInt(tokens.next());

        double[][] hiddenWeights = readMatrix(tokens, hiddenSize, inputSize);
        double[] hiddenBiases = readMatrix(tokens, 1, hiddenSize)[0];
        double[][] outputWeights = readMatrix(tokens, outputSize, hiddenSize);
        double[] outputBiases = readMatrix(tokens, 1, outputSize)[0];
        return new NeuralNetwork(hiddenWeights, hiddenBiases, outputWeights, outputBiases);
    }

    // Double.parseDouble always reads '.' decimals, unlike Scanner, which follows the
    // system locale and would break on machines that write 0,5.
    private static double[][] readMatrix(Iterator<String> tokens, int rows, int columns) {
        double[][] matrix = new double[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                matrix[row][column] = Double.parseDouble(tokens.next());
            }
        }
        return matrix;
    }

    public NeuralNetwork copy() {
        return new NeuralNetwork(copyMatrix(hiddenWeights), hiddenBiases.clone(),
                                 copyMatrix(outputWeights), outputBiases.clone());
    }

    private NeuralNetwork(double[][] hiddenWeights, double[] hiddenBiases,
                          double[][] outputWeights, double[] outputBiases) {
        this.hiddenWeights = hiddenWeights;
        this.hiddenBiases = hiddenBiases;
        this.outputWeights = outputWeights;
        this.outputBiases = outputBiases;
        this.inputSize = hiddenWeights[0].length;
        this.hiddenSize = hiddenWeights.length;
        this.outputSize = outputWeights.length;
    }

    private static double[][] copyMatrix(double[][] matrix) {
        double[][] copy = new double[matrix.length][];
        for (int row = 0; row < matrix.length; row++) {
            copy[row] = matrix[row].clone();
        }
        return copy;
    }
}
