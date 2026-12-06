import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class FlappyEnvironment {
    public static final int WIDTH = 800;
    public static final int HEIGHT = 600;
    public static final int ACTION_IDLE = 0;
    public static final int ACTION_FLAP = 1;
    public static final int ACTION_COUNT = 2;
    public static final int STATE_SIZE = 3;

    private static final double REWARD_ALIVE = 0.1;
    private static final double REWARD_PIPE_PASSED = 1.0;
    private static final double REWARD_DEATH = -1.0;

    public record StepResult(double[] nextState, double reward, boolean done) {}

    private final Random random;
    private final ArrayList<Pipe> pipes = new ArrayList<>();
    private Bird bird;
    private int pipesPassed;

    public FlappyEnvironment(long seed) {
        this.random = new Random(seed);
    }

    public double[] reset() {
        pipes.clear();
        pipes.add(new Pipe(WIDTH, random));
        bird = new Bird(HEIGHT / 2);
        pipesPassed = 0;
        return observe();
    }

    public StepResult step(int action) {
        if (isOver()) {
            throw new IllegalStateException("The episode has ended; call reset() before stepping again");
        }
        Pipe pipeAheadBeforeMove = nextPipe();
        bird.update(action == ACTION_FLAP);
        updatePipes();

        if (isBirdDead()) {
            bird.isAlive = false;
            return new StepResult(observe(), REWARD_DEATH, true);
        }

        double reward = REWARD_ALIVE;
        boolean passedAPipe = nextPipe() != pipeAheadBeforeMove;
        if (passedAPipe) {
            pipesPassed++;
            reward += REWARD_PIPE_PASSED;
        }
        return new StepResult(observe(), reward, false);
    }

    public boolean isOver() {
        return !bird.isAlive;
    }

    public int pipesPassed() {
        return pipesPassed;
    }

    public Bird bird() {
        return bird;
    }

    public List<Pipe> pipes() {
        return Collections.unmodifiableList(pipes);
    }

    private double[] observe() {
        Pipe pipe = nextPipe();
        double birdCenterY = bird.y + Bird.HEIGHT / 2.0;
        double offsetToGapCenter = (pipe.gapCenterY() - birdCenterY) / HEIGHT;
        double distanceToPipe = (pipe.x - bird.x) / (double) WIDTH;
        double normalizedVelocity = bird.velocity / (double) Bird.MAX_FALL_SPEED;
        return new double[] { offsetToGapCenter, distanceToPipe, normalizedVelocity };
    }

    private Pipe nextPipe(){
        return pipes.stream().filter(p -> p.x + p.width > bird.x).findFirst().orElse(pipes.get(0));
    }

    private boolean isBirdDead() {
        if (bird.y + Bird.HEIGHT > HEIGHT || bird.y < 0) {
            return true;
        }
        for (Pipe p : pipes){
            if (p.collidesWith(bird.x, bird.y)){
                return true; 
            }
        }
        return false;
    }

    private void updatePipes(){
        Iterator<Pipe> iter = pipes.iterator(); 
        while(iter.hasNext()){
            Pipe p = iter.next(); 
            p.update(); 
            if(p.x + p.width < 0){
                iter.remove(); 
            }
        }
        if (pipes.get(pipes.size() - 1).x < WIDTH / 2) {
            pipes.add(new Pipe(WIDTH, random));
        }
    }
}

