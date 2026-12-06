import java.awt.Color;

// A minion that keeps its distance and shoots at the hero
public class RangedEnemy extends Enemy {

    private static final double KEEP_DISTANCE = 250;
    private static final double SHOOT_RANGE = 350;
    private static final long SHOOT_DELAY = 1800; // milliseconds
    private long lastShot = 0;

    public RangedEnemy(int x, int y, int maxHealth) {
        super(x, y, maxHealth);
        this.speed = 1.2;
    }

    // Only walk closer if the hero is far away
    @Override
    public void chase(double targetX, double targetY) {
        double dist = Math.hypot(targetX - getCenterX(), targetY - getCenterY());
        if (dist > KEEP_DISTANCE) {
            super.chase(targetX, targetY);
        }
    }

    // Shoot when the hero is in range and the cooldown is over
    @Override
    public double[] tryShoot(double targetX, double targetY, long now) {
        double dx = targetX - getCenterX();
        double dy = targetY - getCenterY();
        double dist = Math.hypot(dx, dy);

        if (dist > 0 && dist <= SHOOT_RANGE && now - lastShot >= SHOOT_DELAY) {
            lastShot = now;
            return new double[] { dx / dist, dy / dist };
        }
        return null;
    }

    @Override
    public int getReward() {
        return 45;
    }

    @Override
    protected Color getBodyColor() {
        return new Color(150, 40, 200); // purple
    }
}