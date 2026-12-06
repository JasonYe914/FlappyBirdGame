import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;


public class gamePanel extends JPanel implements Runnable {
    private static final BufferedImage BACKGROUND = loadImage("background-day.png");
    private static final int FRAME_DELAY_MS = 32;
    private static final int FAST_FORWARD_TICKS_PER_FRAME = 20;
    private static final int STATUS_LINE_HEIGHT = 15;

    /**
     * Anything the panel can animate. All worlds must be built from the same seed so their pipes
     * line up; the panel draws the pipes of one world and the birds of all of them.
     */
    public interface Simulation {
        void tick();
        List<FlappyEnvironment> worlds();
        List<String> statusLines();
        FeaturedBird featuredBird();
    }

    /** The bird that gets circled on screen and whose network is drawn in the corner. */
    public record FeaturedBird(FlappyEnvironment world, NeuralNetwork brain, double[] state) {}

    /** Live drawing of one network's forward pass: what it sees, which neurons fire, and what it picks. */
    private static final class NetworkDiagram {
        private static final int LEFT = 6;
        private static final int TOP = 6;
        private static final int WIDTH = 190;
        private static final int HEIGHT = 210;
        private static final int TITLE_HEIGHT = 18;
        private static final int INPUT_X = LEFT + 60;
        private static final int HIDDEN_X = LEFT + 104;
        private static final int OUTPUT_X = LEFT + 140;
        private static final int LAYER_NODE_RADIUS = 6;
        private static final String[] INPUT_LABELS = { "gap dy", "pipe dx", "speed" };
        private static final String[] OUTPUT_LABELS = { "idle", "flap" };
        private static final Color PANEL_COLOR = new Color(0, 0, 0, 150);
        private static final Color POSITIVE_COLOR = new Color(255, 170, 60);
        private static final Color NEGATIVE_COLOR = new Color(80, 160, 255);
        private static final Color IDLE_NODE_COLOR = new Color(90, 90, 90);
        private static final Color CHOSEN_COLOR = new Color(90, 220, 110);

        /** Draws the diagram and returns the y coordinate just below it. */
        static int draw(Graphics2D g, NeuralNetwork network, double[] state) {
            double[] hidden = network.hiddenActivations(state);
            double[] scores = network.predict(state);
            int chosenAction = network.bestAction(state);
            int[] inputY = spreadVertically(state.length);
            int[] hiddenY = spreadVertically(hidden.length);
            int[] outputY = spreadVertically(scores.length);

            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setFont(g.getFont().deriveFont(10f));
            g.setColor(PANEL_COLOR);
            g.fillRoundRect(LEFT, TOP, WIDTH, HEIGHT, 12, 12);
            g.setColor(Color.WHITE);
            g.drawString("Brain of the circled bird", LEFT + 8, TOP + 14);

            drawSignals(g, network.hiddenWeights, state, INPUT_X, inputY, HIDDEN_X, hiddenY);
            drawSignals(g, network.outputWeights, hidden, HIDDEN_X, hiddenY, OUTPUT_X, outputY);
            drawInputs(g, state, inputY);
            drawHidden(g, hidden, hiddenY);
            drawOutputs(g, scores, chosenAction, outputY);
            return TOP + HEIGHT;
        }

        private static int[] spreadVertically(int count) {
            int areaTop = TOP + TITLE_HEIGHT + 4;
            int areaHeight = HEIGHT - TITLE_HEIGHT - 12;
            int[] positions = new int[count];
            for (int i = 0; i < count; i++) {
                positions[i] = areaTop + (int) ((i + 0.5) * areaHeight / count);
            }
            return positions;
        }

        // A line shows what actually flows along it (weight x the value feeding in), not the weight alone,
        // so the picture changes as the bird moves and shows which inputs are driving the decision.
        private static void drawSignals(Graphics2D g, double[][] weights, double[] sourceValues,
                                        int sourceX, int[] sourceY, int targetX, int[] targetY) {
            for (int target = 0; target < weights.length; target++) {
                for (int source = 0; source < sourceValues.length; source++) {
                    double signal = weights[target][source] * sourceValues[source];
                    float strength = (float) Math.min(1.0, Math.abs(signal));
                    if (strength < 0.02f) {
                        continue;
                    }
                    g.setColor(withAlpha(signal > 0 ? POSITIVE_COLOR : NEGATIVE_COLOR, 0.15f + 0.85f * strength));
                    g.setStroke(new BasicStroke(0.5f + 2f * strength));
                    g.drawLine(sourceX, sourceY[source], targetX, targetY[target]);
                }
            }
            g.setStroke(new BasicStroke(1f));
        }

        private static void drawInputs(Graphics2D g, double[] state, int[] inputY) {
            FontMetrics metrics = g.getFontMetrics();
            for (int i = 0; i < state.length; i++) {
                drawNode(g, INPUT_X, inputY[i], LAYER_NODE_RADIUS, valueColor(state[i]));
                String label = INPUT_LABELS[i];
                int labelX = INPUT_X - LAYER_NODE_RADIUS - 4 - metrics.stringWidth(label);
                g.setColor(Color.WHITE);
                g.drawString(label, labelX, inputY[i] + 4);
            }
        }

        private static void drawHidden(Graphics2D g, double[] hidden, int[] hiddenY) {
            int spacing = hidden.length > 1 ? hiddenY[1] - hiddenY[0] : LAYER_NODE_RADIUS * 2;
            int radius = Math.max(2, Math.min(5, (int) (spacing * 0.4)));
            for (int j = 0; j < hidden.length; j++) {
                drawNode(g, HIDDEN_X, hiddenY[j], radius, valueColor(hidden[j]));
            }
        }

        private static void drawOutputs(Graphics2D g, double[] scores, int chosenAction, int[] outputY) {
            for (int k = 0; k < scores.length; k++) {
                boolean isChosen = k == chosenAction;
                drawNode(g, OUTPUT_X, outputY[k], LAYER_NODE_RADIUS, isChosen ? CHOSEN_COLOR : IDLE_NODE_COLOR);
                g.setColor(isChosen ? CHOSEN_COLOR : Color.LIGHT_GRAY);
                int labelX = OUTPUT_X + LAYER_NODE_RADIUS + 4;
                g.drawString(OUTPUT_LABELS[k], labelX, outputY[k] - 1);
                g.drawString(String.format("%.3f", scores[k]), labelX, outputY[k] + 10);
            }
        }

        private static void drawNode(Graphics2D g, int centerX, int centerY, int radius, Color fill) {
            g.setColor(fill);
            g.fillOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
            g.setColor(Color.WHITE);
            g.drawOval(centerX - radius, centerY - radius, radius * 2, radius * 2);
        }

        private static Color valueColor(double value) {
            float strength = (float) Math.min(1.0, Math.abs(value));
            Color direction = value > 0 ? POSITIVE_COLOR : NEGATIVE_COLOR;
            return blend(IDLE_NODE_COLOR, direction, strength);
        }

        private static Color blend(Color from, Color to, float amount) {
            int red = Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount);
            int green = Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount);
            int blue = Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount);
            return new Color(red, green, blue);
        }

        private static Color withAlpha(Color color, float alpha) {
            return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.round(alpha * 255));
        }
    }

    private final int width = FlappyEnvironment.WIDTH;
    private final int height = FlappyEnvironment.HEIGHT;
    private final Simulation simulation;
    private int ticksPerFrame = 1;

    public gamePanel(Simulation simulation) {
        this.simulation = simulation;
        setPreferredSize(new Dimension(width, height));
        setFocusable(true);
        setBackground(Color.WHITE);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_F) {
                    toggleFastForward();
                }
            }
        });
        new Thread(this).start();
    }

    private void toggleFastForward() {
        ticksPerFrame = ticksPerFrame == 1 ? FAST_FORWARD_TICKS_PER_FRAME : 1;
    }

    @Override
    public void run() {
        while (true) {
            // Updating on the Swing thread keeps paintComponent from iterating lists while they change.
            SwingUtilities.invokeLater(this::advanceSimulation);
            repaint();
            try {
                Thread.sleep(FRAME_DELAY_MS);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void advanceSimulation() {
        for (int tick = 0; tick < ticksPerFrame; tick++) {
            simulation.tick();
        }
    }

    private List<Pipe> pipesToDraw() {
        List<FlappyEnvironment> worlds = simulation.worlds();
        for (FlappyEnvironment world : worlds) {
            if (!world.isOver()) {
                return world.pipes();
            }
        }
        return worlds.get(0).pipes();
    }

    private void drawBackground(Graphics g) {
        int tileWidth = (int) Math.ceil(BACKGROUND.getWidth() * (double) height / BACKGROUND.getHeight());
        for (int tileX = 0; tileX < width; tileX += tileWidth) {
            g.drawImage(BACKGROUND, tileX, 0, tileWidth, height, null);
        }
    }

    private void drawStatus(Graphics g, int top) {
        g.setColor(Color.WHITE);
        int lineY = top + STATUS_LINE_HEIGHT;
        for (String line : simulation.statusLines()) {
            g.drawString(line, 10, lineY);
            lineY += STATUS_LINE_HEIGHT;
        }
        String speed = ticksPerFrame == 1 ? "normal" : ticksPerFrame + "x";
        g.drawString("Speed: " + speed + "  (press F to toggle)", 10, lineY);
    }

    @Override
    public void paintComponent(Graphics g) {
        super.paintComponent(g);
        drawBackground(g);
        for (Pipe p : pipesToDraw()) p.draw(g, height);
        for (FlappyEnvironment world : simulation.worlds()) {
            if (!world.isOver()) {
                world.bird().draw(g);
            }
        }

        FeaturedBird featured = simulation.featuredBird();
        circleBird(g, featured.world());
        Graphics2D diagramGraphics = (Graphics2D) g.create();
        int diagramBottom = NetworkDiagram.draw(diagramGraphics, featured.brain(), featured.state());
        diagramGraphics.dispose();
        drawStatus(g, diagramBottom);
    }

    private void circleBird(Graphics g, FlappyEnvironment world) {
        if (world.isOver()) {
            return;
        }
        Bird bird = world.bird();
        int padding = 6;
        g.setColor(Color.WHITE);
        g.drawOval(bird.x - padding, bird.y - padding, Bird.WIDTH + 2 * padding, Bird.HEIGHT + 2 * padding);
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
