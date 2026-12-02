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

    public boolean isAlive() {
        return health > 0;
    }

    public void takeDamage(int amount) {
        health -= amount;
    }

    public boolean isHit(double px, double py) {
        return px >= x && px <= x + size && py >= y && py <= y + size;
    }

    public void draw(Graphics g) {
        if (!isAlive()) {
            // Destroyed: draw gray rubble
            g.setColor(Color.GRAY);
            g.fillRect(x, y + size - 10, size, 10);
            return;
        }

        g.setColor(color);
        g.fillRect(x, y, size, size);

        // Health bar
        g.setColor(Color.DARK_GRAY);
        g.fillRect(x, y - 12, size, 6);
        g.setColor(Color.GREEN);
        int barWidth = (int) (size * (Math.max(health, 0) / (double) maxHealth));
        g.fillRect(x, y - 12, barWidth, 6);
    }
}