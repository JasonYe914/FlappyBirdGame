import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Genetic algorithm over neural networks: the best birds of each generation become parents of the next. */
public class NeuroEvolution implements gamePanel.Simulation {
    private static final int POPULATION_SIZE = 50;
    private static final int PARENT_COUNT = 10;
    private static final int ELITE_COUNT = 2;
    private static final int HIDDEN_SIZE = 16;
    private static final double MUTATION_STRENGTH = 0.1;

    private static final class Contestant {
        final NeuralNetwork brain;
        final FlappyEnvironment world;
        double[] state;
        double fitness = 0;

        Contestant(NeuralNetwork brain, long courseSeed) {
            this.brain = brain;
            this.world = new FlappyEnvironment(courseSeed);
            this.state = world.reset();
        }

        void step() {
            FlappyEnvironment.StepResult result = world.step(brain.bestAction(state));
            state = result.nextState();
            fitness += result.reward();
        }
    }

    private final Random random;
    private List<Contestant> population = new ArrayList<>();
    private int generation = 1;
    private int bestPipesEver = 0;

    public NeuroEvolution(long seed) {
        this.random = new Random(seed);
        List<NeuralNetwork> firstBrains = new ArrayList<>();
        for (int i = 0; i < POPULATION_SIZE; i++) {
            firstBrains.add(new NeuralNetwork(FlappyEnvironment.STATE_SIZE, HIDDEN_SIZE, FlappyEnvironment.ACTION_COUNT, random));
        }
        startGeneration(firstBrains);
    }

    // Every contestant in a generation flies the same course, so fitness compares brains, not luck.
    private void startGeneration(List<NeuralNetwork> brains) {
        long courseSeed = random.nextLong();
        population = new ArrayList<>();
        for (NeuralNetwork brain : brains) {
            population.add(new Contestant(brain, courseSeed));
        }
    }

    @Override
    public void tick() {
        for (Contestant contestant : population) {
            if (!contestant.world.isOver()) {
                contestant.step();
                bestPipesEver = Math.max(bestPipesEver, contestant.world.pipesPassed());
            }
        }
        if (aliveCount() == 0) {
            generation++;
            startGeneration(breedNextGeneration());
        }
    }

    private List<NeuralNetwork> breedNextGeneration() {
        List<Contestant> ranked = new ArrayList<>(population);
        ranked.sort(Comparator.comparingDouble((Contestant c) -> c.fitness).reversed());

        List<NeuralNetwork> nextBrains = new ArrayList<>();
        for (int rank = 0; rank < ELITE_COUNT; rank++) {
            nextBrains.add(ranked.get(rank).brain.copy());
        }
        while (nextBrains.size() < POPULATION_SIZE) {
            NeuralNetwork parent = ranked.get(random.nextInt(PARENT_COUNT)).brain;
            NeuralNetwork child = parent.copy();
            child.mutate(MUTATION_STRENGTH, random);
            nextBrains.add(child);
        }
        return nextBrains;
    }

    private int aliveCount() {
        int alive = 0;
        for (Contestant contestant : population) {
            if (!contestant.world.isOver()) {
                alive++;
            }
        }
        return alive;
    }

    private int bestPipesThisGeneration() {
        int best = 0;
        for (Contestant contestant : population) {
            best = Math.max(best, contestant.world.pipesPassed());
        }
        return best;
    }

    @Override
    public gamePanel.FeaturedBird featuredBird() {
        Contestant leader = leader();
        return new gamePanel.FeaturedBird(leader.world, leader.brain, leader.state);
    }

    private Contestant leader() {
        Contestant leader = null;
        for (Contestant contestant : population) {
            if (contestant.world.isOver()) {
                continue;
            }
            if (leader == null || contestant.fitness > leader.fitness) {
                leader = contestant;
            }
        }
        return leader != null ? leader : population.get(0);
    }

    @Override
    public List<FlappyEnvironment> worlds() {
        List<FlappyEnvironment> worlds = new ArrayList<>();
        for (Contestant contestant : population) {
            worlds.add(contestant.world);
        }
        return worlds;
    }

    @Override
    public List<String> statusLines() {
        return List.of(
                "Neuroevolution - generation " + generation,
                "Alive: " + aliveCount() + " / " + POPULATION_SIZE,
                "Pipes this generation: " + bestPipesThisGeneration(),
                "Best ever: " + bestPipesEver);
    }
}
