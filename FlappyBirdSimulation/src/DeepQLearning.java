import java.util.Random;

/** Trains a network to estimate Q(state, action): the total future reward of taking an action now. */
public class DeepQLearning {
    private static final int HIDDEN_SIZE = 32;
    private static final double LEARNING_RATE = 3e-3;
    private static final double DISCOUNT = 0.99;
    private static final int REPLAY_CAPACITY = 50_000;
    private static final int BATCH_SIZE = 32;
    private static final int WARMUP_STEPS = 1_000;
    private static final int TARGET_SYNC_INTERVAL = 1_000;
    private static final double EPSILON_START = 1.0;
    private static final double EPSILON_END = 0.01;
    private static final int EPSILON_DECAY_STEPS = 50_000;
    // A 50/50 coin flaps so often the bird hits the ceiling before it ever reaches a pipe.
    private static final double EXPLORATION_FLAP_PROBABILITY = 0.1;
    private static final int MAX_EPISODE_DECISIONS = 10_000;
    private static final int EVALUATION_INTERVAL = 10_000;
    private static final int EVALUATION_EPISODES = 10;
    private static final long EVALUATION_SEED = 12345;

    /**
     * The agent chooses once every few frames and coasts in between. Choosing every frame makes each
     * single choice matter so little that the two action values end up almost equal (about 0.03 apart
     * on values near 5), and approximation noise then decides which action wins.
     */
    public static final int FRAMES_PER_DECISION = 3;

    private record Transition(double[] state, int action, double reward, double[] nextState, boolean done) {}

    /** Fixed-size memory of past transitions; once full, the oldest are overwritten. */
    private static final class ReplayBuffer {
        private final Transition[] slots;
        private int nextSlot = 0;
        private int size = 0;

        ReplayBuffer(int capacity) {
            slots = new Transition[capacity];
        }

        void add(Transition transition) {
            slots[nextSlot] = transition;
            nextSlot = (nextSlot + 1) % slots.length;
            size = Math.min(size + 1, slots.length);
        }

        Transition sample(Random random) {
            return slots[random.nextInt(size)];
        }

        int size() {
            return size;
        }
    }

    private final Random random;
    private final FlappyEnvironment environment;
    private final ReplayBuffer replayBuffer = new ReplayBuffer(REPLAY_CAPACITY);
    private final NeuralNetwork onlineNetwork;
    private NeuralNetwork targetNetwork;
    private NeuralNetwork bestNetwork;
    private double bestEvaluationPipes = -1;

    public DeepQLearning(long seed) {
        this.random = new Random(seed);
        this.environment = new FlappyEnvironment(seed);
        this.onlineNetwork = new NeuralNetwork(FlappyEnvironment.STATE_SIZE, HIDDEN_SIZE, FlappyEnvironment.ACTION_COUNT, random);
        this.targetNetwork = onlineNetwork.copy();
        this.bestNetwork = onlineNetwork.copy();
    }

    /** Runs the training loop and returns the network that scored best in the greedy evaluations. */
    public NeuralNetwork train(int totalSteps) {
        double[] state = environment.reset();
        int episodeDecisions = 0;

        for (int step = 1; step <= totalSteps; step++) {
            int action = explorationAction(state, epsilonAt(step));
            FlappyEnvironment.StepResult result = decide(environment, action);
            replayBuffer.add(new Transition(state, action, result.reward(), result.nextState(), result.done()));
            state = result.nextState();
            episodeDecisions++;

            // Hitting the step cap is not a death, so that transition keeps done = false and the
            // network still learns that the state it was in had future value.
            boolean episodeTimedOut = episodeDecisions >= MAX_EPISODE_DECISIONS;
            if (result.done() || episodeTimedOut) {
                state = environment.reset();
                episodeDecisions = 0;
            }

            if (replayBuffer.size() >= WARMUP_STEPS) {
                trainOnRandomBatch();
            }
            if (step % TARGET_SYNC_INTERVAL == 0) {
                targetNetwork = onlineNetwork.copy();
            }
            if (step % EVALUATION_INTERVAL == 0) {
                evaluateAndReport(step);
            }
        }
        return bestNetwork;
    }

    /** Plays the chosen action on the first frame, then idles; rewards of all frames are added up. */
    private static FlappyEnvironment.StepResult decide(FlappyEnvironment world, int action) {
        FlappyEnvironment.StepResult result = world.step(action);
        double totalReward = result.reward();
        for (int frame = 1; frame < FRAMES_PER_DECISION && !result.done(); frame++) {
            result = world.step(FlappyEnvironment.ACTION_IDLE);
            totalReward += result.reward();
        }
        return new FlappyEnvironment.StepResult(result.nextState(), totalReward, result.done());
    }

    private double epsilonAt(int step) {
        double decayProgress = Math.min(1.0, (double) step / EPSILON_DECAY_STEPS);
        return EPSILON_START + decayProgress * (EPSILON_END - EPSILON_START);
    }

    private int explorationAction(double[] state, double epsilon) {
        if (random.nextDouble() >= epsilon) {
            return onlineNetwork.bestAction(state);
        }
        boolean flap = random.nextDouble() < EXPLORATION_FLAP_PROBABILITY;
        return flap ? FlappyEnvironment.ACTION_FLAP : FlappyEnvironment.ACTION_IDLE;
    }

    private void trainOnRandomBatch() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            Transition transition = replayBuffer.sample(random);
            onlineNetwork.train(transition.state(), transition.action(), bellmanTarget(transition), LEARNING_RATE);
        }
    }

    private double bellmanTarget(Transition transition) {
        if (transition.done()) {
            return transition.reward();
        }
        // Double DQN: the online network picks the next action and the target network scores it.
        // Letting one network do both makes it chase its own overestimates, which made training swing.
        int nextAction = onlineNetwork.bestAction(transition.nextState());
        double nextValue = targetNetwork.predict(transition.nextState())[nextAction];
        return transition.reward() + DISCOUNT * nextValue;
    }

    private void evaluateAndReport(int step) {
        double averagePipes = averageGreedyPipes(onlineNetwork);
        if (averagePipes > bestEvaluationPipes) {
            bestEvaluationPipes = averagePipes;
            bestNetwork = onlineNetwork.copy();
        }
        System.out.printf("step %7d | epsilon %.2f | greedy avg pipes %6.1f | best %6.1f%n",
                step, epsilonAt(step), averagePipes, bestEvaluationPipes);
    }

    /** Plays without exploration on a fixed set of courses, so scores from different steps are comparable. */
    private static double averageGreedyPipes(NeuralNetwork network) {
        FlappyEnvironment evaluationEnvironment = new FlappyEnvironment(EVALUATION_SEED);
        int totalPipes = 0;
        for (int episode = 0; episode < EVALUATION_EPISODES; episode++) {
            double[] state = evaluationEnvironment.reset();
            for (int decision = 0; decision < MAX_EPISODE_DECISIONS && !evaluationEnvironment.isOver(); decision++) {
                state = decide(evaluationEnvironment, network.bestAction(state)).nextState();
            }
            totalPipes += evaluationEnvironment.pipesPassed();
        }
        return (double) totalPipes / EVALUATION_EPISODES;
    }
}
