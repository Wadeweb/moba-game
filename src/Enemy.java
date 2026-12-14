import java.awt.Color;
import java.awt.Graphics;

// Basic melee minion. Other enemy types extend this class.
public class Enemy {

    protected double x;
    protected double y;
    protected final int size = 50;
    protected double speed = 1.5;
    private final int maxHealth;
    private int health;

    public Enemy(int x, int y, int maxHealth) {
        this.x = x;
        this.y = y;
        this.maxHealth = maxHealth;
        this.health = maxHealth;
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

    // Is this point (like a projectile) inside the enemy?
    public boolean isHit(double px, double py) {
        return px >= x && px <= x + size && py >= y && py <= y + size;
    }

    // Gold given when this enemy dies
    public int getReward() {
        return 30;
    }

    // Body color (subclasses can change it)
    protected Color getBodyColor() {
        return Color.RED;
    }

    // Walk toward a target point
    public void chase(double targetX, double targetY) {
        double dx = targetX - getCenterX();
        double dy = targetY - getCenterY();
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length > 1) {
            x += dx / length * speed;
            y += dy / length * speed;
        }
    }

    // Melee enemies never shoot. Returns a direction {dx, dy} when it shoots.
    public double[] tryShoot(double targetX, double targetY, long now) {
        return null;
    }

    // Is the enemy overlapping the hero's box?
    public boolean touches(int hx, int hy, int hsize) {
        return x < hx + hsize && x + size > hx
            && y < hy + hsize && y + size > hy;
    }

    // Simple flat drawing (the game now draws enemies in GamePanel instead)
    public void draw(Graphics g) {
        int drawX = (int) x;
        int drawY = (int) y;

        g.setColor(getBodyColor());
        g.fillRect(drawX, drawY, size, size);

        g.setColor(Color.DARK_GRAY);
        g.fillRect(drawX, drawY - 12, size, 6);
        g.setColor(Color.GREEN);
        g.fillRect(drawX, drawY - 12, (int) (size * getHealthRatio()), 6);
    }
}