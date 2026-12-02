import java.awt.Color;
import java.awt.Graphics;

public class Enemy {

    private double x;
    private double y;
    private final int size = 50;
    private final double speed = 1.5;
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

    // Walk toward a target point
    public void chase(double targetX, double targetY) {
        double dx = targetX - (x + size / 2.0);
        double dy = targetY - (y + size / 2.0);
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length > 1) {
            x += dx / length * speed;
            y += dy / length * speed;
        }
    }

    public double getCenterX() {
        return x + size / 2.0;
    }

    public double getCenterY() {
        return y + size / 2.0;
    }
    // Is the enemy overlapping the hero's box?
    public boolean touches(int hx, int hy, int hsize) {
        return x < hx + hsize && x + size > hx
            && y < hy + hsize && y + size > hy;
    }

    public void draw(Graphics g) {
        int drawX = (int) x;
        int drawY = (int) y;

        // Body
        g.setColor(Color.RED);
        g.fillRect(drawX, drawY, size, size);

        // Health bar
        g.setColor(Color.DARK_GRAY);
        g.fillRect(drawX, drawY - 12, size, 6);
        g.setColor(Color.GREEN);
        int barWidth = (int) (size * (Math.max(health, 0) / (double) maxHealth));
        g.fillRect(drawX, drawY - 12, barWidth, 6);
    }
}