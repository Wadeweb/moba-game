import java.awt.Color;
import java.awt.Graphics;

public class Enemy {

    private final int x;
    private final int y;
    private final int size = 50;
    private final int maxHealth;
    private int health;

    public Enemy(int x, int y, int maxHealth) {
        this.x = x;
        this.y = y;
        this.maxHealth = maxHealth;
        this.health = maxHealth;
    }

    public boolean isAlive() {
        return health > 0;
    }

    public void takeDamage(int amount) {
        health -= amount;
    }

    // Is this point (like a projectile) inside the enemy?
    public boolean isHit(double px, double py) {
        return px >= x && px <= x + size && py >= y && py <= y + size;
    }

    public void draw(Graphics g) {
        // Body
        g.setColor(Color.RED);
        g.fillRect(x, y, size, size);

        // Health bar: gray background, green on top
        g.setColor(Color.DARK_GRAY);
        g.fillRect(x, y - 12, size, 6);
        g.setColor(Color.GREEN);
        int barWidth = (int) (size * (Math.max(health, 0) / (double) maxHealth));
        g.fillRect(x, y - 12, barWidth, 6);
    }
}