import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import javax.swing.JPanel;
import javax.swing.Timer;

public class GamePanel extends JPanel {

    // Hero
    private int x = 100;
    private int y = 200;
    private final int size = 40;
    private final int speed = 4;
    private boolean up, down, left, right;
    private int faceX = 1;  // direction the hero is facing
    private int faceY = 0;

    // Attack
    private final ArrayList<Projectile> bullets = new ArrayList<>();
    private long lastAttack = 0;
    private final long attackCooldown = 400; // milliseconds

    // A projectile is a small moving object
    private static class Projectile {
        double x, y, dx, dy;

        Projectile(double x, double y, double dx, double dy) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
        }
    }

    public GamePanel() {
        setPreferredSize(new Dimension(800, 500));
        setBackground(new Color(60, 140, 60));
        setFocusable(true);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                setKey(e.getKeyCode(), true);
                if (e.getKeyCode() == KeyEvent.VK_J) {
                    attack();
                }
            }

            @Override
            public void keyReleased(KeyEvent e) {
                setKey(e.getKeyCode(), false);
            }
        });

        // Game loop: about 60 times per second
        new Timer(16, e -> {
            update();
            repaint();
        }).start();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        requestFocusInWindow();
    }

    private void setKey(int code, boolean pressed) {
        if (code == KeyEvent.VK_W) up = pressed;
        if (code == KeyEvent.VK_S) down = pressed;
        if (code == KeyEvent.VK_A) left = pressed;
        if (code == KeyEvent.VK_D) right = pressed;
    }

    private void attack() {
        long now = System.currentTimeMillis();
        if (now - lastAttack < attackCooldown) {
            return; // still on cooldown
        }
        lastAttack = now;

        double length = Math.sqrt(faceX * faceX + faceY * faceY);
        double dx = faceX / length * 10;
        double dy = faceY / length * 10;
        bullets.add(new Projectile(x + size / 2.0, y + size / 2.0, dx, dy));
    }

    private void update() {
        int dx = (right ? 1 : 0) - (left ? 1 : 0);
        int dy = (down ? 1 : 0) - (up ? 1 : 0);

        if (dx != 0 || dy != 0) {
            faceX = dx;
            faceY = dy;
        }

        x += dx * speed;
        y += dy * speed;

        // Keep the hero inside the map
        x = Math.max(0, Math.min(x, getWidth() - size));
        y = Math.max(0, Math.min(y, getHeight() - size));

        // Move projectiles
        for (Projectile b : bullets) {
            b.x += b.dx;
            b.y += b.dy;
        }

        // Remove projectiles that left the map
        bullets.removeIf(b -> b.x < 0 || b.x > getWidth() || b.y < 0 || b.y > getHeight());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Hero
        g.setColor(Color.BLUE);
        g.fillOval(x, y, size, size);

        // Projectiles
        g.setColor(Color.YELLOW);
        for (Projectile b : bullets) {
            g.fillOval((int) b.x - 5, (int) b.y - 5, 10, 10);
        }
    }
}