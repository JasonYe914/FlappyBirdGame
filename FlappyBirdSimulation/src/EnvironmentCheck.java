import java.util.Random;

public class EnvironmentCheck {
    private static final double RANDOM_FLAP_PROBABILITY = 0.1;

    public static void main(String[] args) {
        FlappyEnvironment environment = new FlappyEnvironment(42);
        Random random = new Random(42);
        int episodes = 1000;
        long totalSteps = 0;

        long startTime = System.nanoTime();
        for (int episode = 0; episode < episodes; episode++) {
            environment.reset();
            boolean done = false;
            while (!done) {
                done = environment.step(randomAction(random)).done();
                totalSteps++;
            }
        }
        double seconds = (System.nanoTime() - startTime) / 1e9;
        System.out.printf("avg steps/episode: %.1f, time: %.2fs%n", (double) totalSteps / episodes, seconds);
    }

    private static int randomAction(Random random) {
        boolean shouldFlap = random.nextDouble() < RANDOM_FLAP_PROBABILITY;
        return shouldFlap ? FlappyEnvironment.ACTION_FLAP : FlappyEnvironment.ACTION_IDLE;
    }
}
