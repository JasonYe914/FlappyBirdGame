import java.awt.*;
import java.awt.image.BufferedImage;

public class Bird {
    public static final int WIDTH = 34;
    public static final int HEIGHT = 24;
    private static final int TICKS_PER_WING_FRAME = 3;
    private static final BufferedImage[] WING_FRAMES = {
            gamePanel.loadImage("bluebird-upflap.png"),
            gamePanel.loadImage("bluebird-midflap.png"),
            gamePanel.loadImage("bluebird-downflap.png")
    };

    int y, velocity;
    Genome genome;
    boolean isAlive;
    public int fitness = 0;
    public final int x = 200;

    public Bird(Genome genome, int startY) {
        this.y = startY; 
        this.velocity = 0;
        this.isAlive = true;
        this.genome = genome;
    }

    public void update(Pipe nextPipe){
        if(!isAlive) return;


        if(collidesWith(nextPipe)){
            isAlive = false;
        }

        double dy = nextPipe.gapY - this.y;
        double dx = nextPipe.x - this.x;

        if(genome.shouldFlap(dy, dx, velocity)){
            velocity = -9;
        }

        velocity += 2;
        y+= velocity;
        fitness++;

    }

    public void draw(Graphics g){
        Graphics2D g2d = (Graphics2D) g.create();
        float alpha = isAlive ? 0.6f : 0.1f;
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2d.drawImage(currentWingFrame(), x, y, WIDTH, HEIGHT, null);
        g2d.dispose();
    }

    private BufferedImage currentWingFrame() {
        int frameIndex = (fitness / TICKS_PER_WING_FRAME) % WING_FRAMES.length;
        return WING_FRAMES[frameIndex];
    }

    public boolean collidesWith(Pipe pipe) {
        return pipe.collidesWith(x, y);
    }

}
