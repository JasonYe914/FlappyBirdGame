import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;

public class Pipe {
    private static final BufferedImage UPPER_PIPE = gamePanel.loadImage("pipeDown.png");
    private static final BufferedImage LOWER_PIPE = gamePanel.loadImage("pipeTop.png");
    // The sprites are shorter than the tallest pipe, so a one-pixel body row is stretched to cover the rest.
    private static final BufferedImage UPPER_PIPE_BODY = UPPER_PIPE.getSubimage(0, 0, UPPER_PIPE.getWidth(), 1);
    private static final BufferedImage LOWER_PIPE_BODY = LOWER_PIPE.getSubimage(0, LOWER_PIPE.getHeight() - 1, LOWER_PIPE.getWidth(), 1);

    public int x, width = 52, gapY, gapHeight = 150;

    public Pipe(int startX, Random random) {
        this.x = startX;
        this.gapY = 100 + (random.nextInt(300));
    }

    public double gapCenterY(){
        return gapY + gapHeight / 2.0; 
    }

    public void update() {
        x -= 4;
    }

    public void draw(Graphics g, int windowHeight) {
        drawUpperPipe(g);
        drawLowerPipe(g, windowHeight);
    }

    private void drawUpperPipe(Graphics g) {
        g.drawImage(UPPER_PIPE_BODY, x, 0, width, gapY, null);
        int spriteTop = gapY - UPPER_PIPE.getHeight();
        g.drawImage(UPPER_PIPE, x, spriteTop, width, UPPER_PIPE.getHeight(), null);
    }

    private void drawLowerPipe(Graphics g, int windowHeight) {
        int lowerPipeTop = gapY + gapHeight;
        g.drawImage(LOWER_PIPE_BODY, x, lowerPipeTop, width, windowHeight - lowerPipeTop, null);
        g.drawImage(LOWER_PIPE, x, lowerPipeTop, width, LOWER_PIPE.getHeight(), null);
    }

    public boolean collidesWith(int birdX, double birdY) {
        boolean overlapsPipeColumn = birdX + Bird.WIDTH > x && birdX < x + width;
        if (!overlapsPipeColumn) {
            return false;
        }
        boolean hitsUpperPipe = birdY < gapY;
        boolean hitsLowerPipe = birdY + Bird.HEIGHT > gapY + gapHeight;
        return hitsUpperPipe || hitsLowerPipe;
    }
}
