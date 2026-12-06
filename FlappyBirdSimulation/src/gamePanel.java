import java.awt.*;
import java.util.*;
import javax.swing.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import javax.imageio.ImageIO;


public class gamePanel extends JPanel implements Runnable {
    private static final BufferedImage BACKGROUND = loadImage("background-day.png");
     int width = 800;
     int height = 600;

    ArrayList<Pipe> pipes = new ArrayList<>();
    ArrayList<Bird> birds = new ArrayList<>();
    int generation = 0;
    Random random = new Random();
    private double score = 0;

    /*
    Preconditions: No arguments
    Postconditions: sets up the game
     */
    public gamePanel() {
        setPreferredSize(new Dimension(width, height));
        setFocusable(true);
        setBackground(Color.WHITE);
        initPopulation();
        new Thread(this).start();


    }

    public void initPopulation(){
        birds.clear();
        pipes.clear();
        Pipe firstPipe = new Pipe(width);
        pipes.add(firstPipe);
        double gapY = firstPipe.gapY;
        for(int i = 0; i < 50; i++){
            birds.add(new Bird(Genome.randomeGenome(), (int) gapY));
        }

    }

    public void run() {
        long lastTime = System.nanoTime();
        while (true) {
            // Updating on the Swing thread keeps paintComponent from iterating lists while they change.
            SwingUtilities.invokeLater(this::updateGame);
            repaint();
            try { Thread.sleep(32); } catch (Exception e) {}
        }
    }

    public void updateGame(){
        Pipe nextPipe = goNextPipe();
        for(Bird b : birds){
            if(b.isAlive){
                b.update(nextPipe);
                if(b.collidesWith(nextPipe) || b.y + Bird.HEIGHT > height || b.y < 0){
                    b.isAlive = false;
                }
            }
        }

        updatePipes();

        if(allBirdsDead()){
            evolve();
        }
    }


    public void updatePipes(){
        Iterator<Pipe> iter = pipes.iterator();
        while (iter.hasNext()) {
            Pipe p = iter.next();
            p.update(); // moves the pipe left
            if (p.x + p.width < 0) {
                iter.remove(); // pipe offscreen
            }
        }

        // Add new pipes at intervals
        if (pipes.get(pipes.size() - 1).x < width / 2) {
            pipes.add(new Pipe(width));
        }
    }


    public boolean allBirdsDead() {
        for (Bird b : birds) {
            if (b.isAlive) return false;
        }
        return true;
    }

    public Pipe goNextPipe(){
        return pipes.stream().filter(p -> p.x + p.width > 200).findFirst().orElse(pipes.get(0));
    }

    public void evolve(){
        generation++;
        score++;
        birds.sort(Comparator.comparingInt(b -> -b.fitness));
        ArrayList<Bird> nextGen = new ArrayList<>();
        Pipe nextPipe = new Pipe(width);

        for(int i = 0; i < 10; i++){
            Bird parent = birds.get(i);
            for(int j = 0; j < 5; j++){
                Genome g = mutate(cloneGenome(parent.genome));
                nextGen.add(new Bird(g, nextPipe.gapY));
            }
        }

        birds = nextGen;
    }

    public Genome cloneGenome(Genome genome){
        return new Genome(genome.wDy, genome.wDx, genome.wVel, genome.threshold);
    }

    public Genome mutate(Genome g) {
        double m = 0.1;
        if (Math.random() < m) g.wDy += Math.random() * 0.2 - 0.1;
        if (Math.random() < m) g.wDx += Math.random() * 0.2 - 0.1;
        if (Math.random() < m) g.wVel += Math.random() * 0.2 - 0.1;
        if (Math.random() < m) g.threshold += Math.random() * 0.2 - 0.1;
        return g;
    }

    private void drawBackground(Graphics g) {
        int tileWidth = (int) Math.ceil(BACKGROUND.getWidth() * (double) height / BACKGROUND.getHeight());
        for (int tileX = 0; tileX < width; tileX += tileWidth) {
            g.drawImage(BACKGROUND, tileX, 0, tileWidth, height, null);
        }
    }

    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        drawBackground(g);
        for (Pipe p : pipes) p.draw(g, height);
        for (Bird b : birds) b.draw(g);

        g.setColor(Color.WHITE);
        g.drawString("Generation: " + generation, 10, 20);
        g.drawString("Score: " + score, 10, 30);
    }

    static BufferedImage loadImage(String fileName) {
        URL imageUrl = gamePanel.class.getResource("/" + fileName);
        if (imageUrl == null) {
            throw new IllegalStateException(fileName + " is not on the classpath; copy images/*.png into the compiled output folder");
        }
        try {
            return ImageIO.read(imageUrl);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + fileName, e);
        }
    }
}
