import java.awt.*;
import java.awt.image.BufferedImage;

public class Bird {
    public static final int WIDTH = 34;
    public static final int HEIGHT = 24;
    public static final int FLAP_VELOCITY = -9;
    public static final int GRAVITY = 2;
    public static final int MAX_FALL_SPEED = 15; 
    private static final int TICKS_PER_WING_FRAME = 3;
    private static final float ALPHA = 0.6f;
    private static final BufferedImage[] WING_FRAMES = {
            gamePanel.loadImage("bluebird-upflap.png"),
            gamePanel.loadImage("bluebird-midflap.png"),
            gamePanel.loadImage("bluebird-downflap.png")
    };

    int y, velocity;
    boolean isAlive;
    public int ticksAlive = 0;
    public final int x = 200;

    public Bird(int startY) {
        this.y = startY;
        this.velocity = 0;
        this.isAlive = true;
    }

    public void update(boolean shouldFlap){
        if(shouldFlap){
            velocity = FLAP_VELOCITY;
        } 
        velocity = Math.min(velocity + GRAVITY, MAX_FALL_SPEED);
        y += velocity; 
        ticksAlive++; 
    }

    public void draw(Graphics g){
        Graphics2D g2d = (Graphics2D) g.create();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, ALPHA));
        g2d.drawImage(currentWingFrame(), x, y, WIDTH, HEIGHT, null);
        g2d.dispose();
    }

    private BufferedImage currentWingFrame() {
        int frameIndex = (ticksAlive / TICKS_PER_WING_FRAME) % WING_FRAMES.length;
        return WING_FRAMES[frameIndex];
    }

    public boolean collidesWith(Pipe pipe) {
        return pipe.collidesWith(x, y);
    }

}
