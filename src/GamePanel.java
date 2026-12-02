import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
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
    private int faceX = 1;
    private int faceY = 0;
    private final int maxHeroHealth = 100;
    private int heroHealth = maxHeroHealth;

    // Attack
    private final ArrayList<Projectile> bullets = new ArrayList<>();
    private long lastAttack = 0;
    private final long attackCooldown = 400; // milliseconds
    private final int attackDamage = 20;

    // Enemy
    private Enemy enemy = new Enemy(600, 200, 100);
    private final int enemyDamage = 10;
    private final long hitCooldown = 800; // milliseconds between enemy hits
    private long lastHit = 0;

    // Game state
    private int kills = 0;
    private boolean gameOver = false;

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
                if (e.getKeyCode() == KeyEvent.VK_J && !gameOver) {
                    attack();
                }
                if (e.getKeyCode() == KeyEvent.VK_R && gameOver) {
                    restart();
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

    private void restart() {
        x = 100;
        y = 200;
        heroHealth = maxHeroHealth;
        kills = 0;
        bullets.clear();
        enemy = new Enemy(600, 200, 100);
        lastHit = 0;
        gameOver = false;
    }

    private void attack() {
        long now = System.currentTimeMillis();
        if (now - lastAttack < attackCooldown) {
            return;
        }
        lastAttack = now;

        double length = Math.sqrt(faceX * faceX + faceY * faceY);
        double dx = faceX / length * 10;
        double dy = faceY / length * 10;
        bullets.add(new Projectile(x + size / 2.0, y + size / 2.0, dx, dy));
    }

    private void update() {
        if (gameOver) {
            return; // freeze the game
        }

        int dx = (right ? 1 : 0) - (left ? 1 : 0);
        int dy = (down ? 1 : 0) - (up ? 1 : 0);

        if (dx != 0 || dy != 0) {
            faceX = dx;
            faceY = dy;
        }

        x += dx * speed;
        y += dy * speed;

        x = Math.max(0, Math.min(x, getWidth() - size));
        y = Math.max(0, Math.min(y, getHeight() - size));

        // Move projectiles
        for (Projectile b : bullets) {
            b.x += b.dx;
            b.y += b.dy;
        }

        // Remove projectiles that hit the enemy or left the map
        bullets.removeIf(b -> {
            if (enemy.isHit(b.x, b.y)) {
                enemy.takeDamage(attackDamage);
                return true;
            }
            return b.x < 0 || b.x > getWidth() || b.y < 0 || b.y > getHeight();
        });

        // Enemy chases the hero
        enemy.chase(x + size / 2.0, y + size / 2.0);

        // Enemy hurts the hero on contact (with a cooldown)
        long now = System.currentTimeMillis();
        if (enemy.touches(x, y, size) && now - lastHit >= hitCooldown) {
            heroHealth -= enemyDamage;
            lastHit = now;
            if (heroHealth <= 0) {
                heroHealth = 0;
                gameOver = true;
            }
        }

        // Enemy died: count the kill and spawn a new one
        if (!enemy.isAlive()) {
            kills++;
            int newX = 300 + (int) (Math.random() * 400);
            int newY = 20 + (int) (Math.random() * (getHeight() - 100));
            enemy = new Enemy(newX, newY, 100);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Enemy
        enemy.draw(g);

        // Hero
        g.setColor(Color.BLUE);
        g.fillOval(x, y, size, size);

        // Projectiles
        g.setColor(Color.YELLOW);
        for (Projectile b : bullets) {
            g.fillOval((int) b.x - 5, (int) b.y - 5, 10, 10);
        }

        // HUD: kill counter and hero health bar
        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.PLAIN, 14));
        g.drawString("Kills: " + kills, 10, 20);
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 30, 150, 14);
        g.setColor(Color.GREEN);
        g.fillRect(10, 30, (int) (150 * (heroHealth / (double) maxHeroHealth)), 14);

        // Game over message
        if (gameOver) {
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 36));
            g.drawString("GAME OVER", getWidth() / 2 - 110, getHeight() / 2 - 10);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            g.drawString("Press R to restart", getWidth() / 2 - 75, getHeight() / 2 + 25);
        }
    }
}