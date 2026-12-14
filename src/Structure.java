import java.awt.Color;
import java.awt.Graphics;

// Used for both the tower and the base
public class Structure {

    private final int x;
    private final int y;
    private final int size;
    private final int maxHealth;
    private int health;
    private final Color color;

    public Structure(int x, int y, int size, int maxHealth, Color color) {
        this.x = x;
        this.y = y;
        this.size = size;
        this.maxHealth = maxHealth;
        this.health = maxHealth;
        this.color = color;
    }

    public double getCenterX() {
        return x + size / 2.0;
    }

    public double getCenterY() {
        return y + size / 2.0;
    }

    public int getSize() {
        return size;
    }

    public Color getColor() {
        return color;
    }

    // Health as a number between 0 and 1 (used for health bars)
    public double getHealthRatio() {
        return Math.max(health, 0) / (double) maxHealth;
    }

    public boolean isAlive() {
        return health > 0;
    }

    public void takeDamage(int amount) {
        health -= amount;
    }

    public boolean isHit(double px, double py) {
        return px >= x && px <= x + size && py >= y && py <= y + size;
    }

    // Simple flat drawing (the game now draws structures in GamePanel instead)
    public void draw(Graphics g) {
        if (!isAlive()) {
            g.setColor(Color.GRAY);
            g.fillRect(x, y + size - 10, size, 10);
            return;
        }

        g.setColor(color);
        g.fillRect(x, y, size, size);

        g.setColor(Color.DARK_GRAY);
        g.fillRect(x, y - 12, size, 6);
        g.setColor(Color.GREEN);
        g.fillRect(x, y - 12, (int) (size * getHealthRatio()), 6);
    }
}