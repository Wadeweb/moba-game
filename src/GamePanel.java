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
    private int speed = 4;
    private boolean up, down, left, right;
    private int faceX = 1;
    private int faceY = 0;
    private final int maxHeroHealth = 100;
    private int heroHealth = maxHeroHealth;

    // Basic attack (J)
    private final ArrayList<Projectile> bullets = new ArrayList<>();
    private long lastAttack = 0;
    private final long attackCooldown = 400; // milliseconds
    private int attackDamage = 20;
    private final double bulletRange = 300;

    // Skill: Nova blast (Q)
    private long lastSkill = 0;
    private final long skillCooldown = 5000; // milliseconds
    private int skillDamage = 30;

    // Gold and shop
    private int gold = 0;
    private int swordLevel = 0;
    private int bootsLevel = 0;
    private final int maxBoots = 3;
    private final int potionCost = 40;
    private boolean towerRewarded = false;

    // Enemy minion
    private Enemy enemy = new Enemy(600, 120, 100);
    private final int enemyDamage = 10;
    private final long hitCooldown = 800;
    private long lastHit = 0;

    // Tower and base
    private Structure tower = new Structure(480, 225, 50, 200, new Color(150, 0, 150));
    private Structure base = new Structure(690, 190, 80, 300, new Color(200, 100, 0));
    private final double towerRange = 350;
    private final int towerDamage = 10;
    private final long towerCooldown = 1000;
    private long lastTowerShot = 0;

    // Game state
    private int kills = 0;
    private boolean gameOver = false;
    private boolean victory = false;

    private static class Projectile {
        double x, y, dx, dy;
        double traveled = 0;
        int damage;
        Color color;

        Projectile(double x, double y, double dx, double dy, int damage, Color color) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
            this.damage = damage;
            this.color = color;
        }
    }

    public GamePanel() {
        setPreferredSize(new Dimension(800, 500));
        setBackground(new Color(60, 140, 60));
        setFocusable(true);

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                setKey(code, true);

                if (!gameOver && !victory) {
                    if (code == KeyEvent.VK_J) attack();
                    if (code == KeyEvent.VK_Q) useSkill();
                    if (code == KeyEvent.VK_1) buy(1);
                    if (code == KeyEvent.VK_2) buy(2);
                    if (code == KeyEvent.VK_3) buy(3);
                }
                if (code == KeyEvent.VK_R && (gameOver || victory)) {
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
        speed = 4;
        attackDamage = 20;
        skillDamage = 30;
        heroHealth = maxHeroHealth;
        gold = 0;
        swordLevel = 0;
        bootsLevel = 0;
        towerRewarded = false;
        kills = 0;
        bullets.clear();
        enemy = new Enemy(600, 120, 100);
        tower = new Structure(480, 225, 50, 200, new Color(150, 0, 150));
        base = new Structure(690, 190, 80, 300, new Color(200, 100, 0));
        lastHit = 0;
        lastTowerShot = 0;
        lastSkill = 0;
        gameOver = false;
        victory = false;
    }

    // Shop prices
    private int swordCost() {
        return 60 + 30 * swordLevel;
    }

    private int bootsCost() {
        return 80 + 40 * bootsLevel;
    }

    // Buy an item from the shop (1 = sword, 2 = potion, 3 = boots)
    private void buy(int item) {
        if (item == 1 && gold >= swordCost()) {
            gold -= swordCost();
            swordLevel++;
            attackDamage += 10;
            skillDamage += 10;
        } else if (item == 2 && gold >= potionCost && heroHealth < maxHeroHealth) {
            gold -= potionCost;
            heroHealth = Math.min(maxHeroHealth, heroHealth + 50);
        } else if (item == 3 && bootsLevel < maxBoots && gold >= bootsCost()) {
            gold -= bootsCost();
            bootsLevel++;
            speed++;
        }
    }

    private void damageHero(int amount) {
        heroHealth -= amount;
        if (heroHealth <= 0) {
            heroHealth = 0;
            gameOver = true;
        }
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
        bullets.add(new Projectile(x + size / 2.0, y + size / 2.0, dx, dy,
                                   attackDamage, Color.YELLOW));
    }

    // Nova blast: 8 shots in a circle
    private void useSkill() {
        long now = System.currentTimeMillis();
        if (now - lastSkill < skillCooldown) {
            return;
        }
        lastSkill = now;

        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            double dx = Math.cos(angle) * 8;
            double dy = Math.sin(angle) * 8;
            bullets.add(new Projectile(x + size / 2.0, y + size / 2.0, dx, dy,
                                       skillDamage, Color.ORANGE));
        }
    }

    private boolean heroInTowerRange() {
        double dist = Math.hypot(x + size / 2.0 - tower.getCenterX(),
                                 y + size / 2.0 - tower.getCenterY());
        return tower.isAlive() && dist <= towerRange;
    }

    private void update() {
        if (gameOver || victory) {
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
            b.traveled += Math.hypot(b.dx, b.dy);
        }

        // Projectiles hit things or disappear
        bullets.removeIf(b -> {
            if (enemy.isHit(b.x, b.y)) {
                enemy.takeDamage(b.damage);
                return true;
            }
            if (tower.isAlive() && tower.isHit(b.x, b.y)) {
                tower.takeDamage(b.damage);
                return true;
            }
            // The base can only be damaged after the tower is destroyed
            if (!tower.isAlive() && base.isAlive() && base.isHit(b.x, b.y)) {
                base.takeDamage(b.damage);
                return true;
            }
            return b.traveled > bulletRange
                || b.x < 0 || b.x > getWidth() || b.y < 0 || b.y > getHeight();
        });

        long now = System.currentTimeMillis();

        // Enemy minion chases the hero and hurts on contact
        enemy.chase(x + size / 2.0, y + size / 2.0);
        if (enemy.touches(x, y, size) && now - lastHit >= hitCooldown) {
            damageHero(enemyDamage);
            lastHit = now;
        }

        // Tower shoots the hero while the hero is in range
        if (heroInTowerRange() && now - lastTowerShot >= towerCooldown) {
            damageHero(towerDamage);
            lastTowerShot = now;
        }

        // Minion died: earn gold and spawn a new one near the base
        if (!enemy.isAlive()) {
            kills++;
            gold += 30;
            int newY = 40 + (int) (Math.random() * (getHeight() - 120));
            enemy = new Enemy(650, newY, 100);
        }

        // Tower destroyed: bonus gold (once)
        if (!tower.isAlive() && !towerRewarded) {
            gold += 50;
            towerRewarded = true;
        }

        // Base destroyed: you win
        if (!base.isAlive()) {
            victory = true;
        }
    }

    // Draw one shop item: yellow if you can buy it, gray if not
    private void drawShopItem(Graphics g, String text, boolean canBuy, int xPos, int yPos) {
        g.setColor(canBuy ? Color.YELLOW : Color.LIGHT_GRAY);
        g.drawString(text, xPos, yPos);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Tower range circle
        if (tower.isAlive()) {
            g.setColor(new Color(255, 0, 0, 90));
            int r = (int) towerRange;
            g.drawOval((int) tower.getCenterX() - r, (int) tower.getCenterY() - r, r * 2, r * 2);
        }

        // Structures and enemy
        tower.draw(g);
        base.draw(g);
        enemy.draw(g);

        // Hero
        g.setColor(Color.BLUE);
        g.fillOval(x, y, size, size);

        // Tower targeting line
        if (heroInTowerRange() && !gameOver) {
            g.setColor(Color.RED);
            g.drawLine((int) tower.getCenterX(), (int) tower.getCenterY(),
                       x + size / 2, y + size / 2);
        }

        // Projectiles
        for (Projectile b : bullets) {
            g.setColor(b.color);
            g.fillOval((int) b.x - 5, (int) b.y - 5, 10, 10);
        }

        // HUD: kills, gold and hero health
        g.setFont(new Font("Arial", Font.PLAIN, 14));
        g.setColor(Color.WHITE);
        g.drawString("Kills: " + kills, 10, 20);
        g.setColor(Color.YELLOW);
        g.drawString("Gold: " + gold, 100, 20);
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 30, 150, 14);
        g.setColor(Color.GREEN);
        g.fillRect(10, 30, (int) (150 * (heroHealth / (double) maxHeroHealth)), 14);

        // HUD: skill cooldown bar
        long now = System.currentTimeMillis();
        long remaining = Math.max(0, skillCooldown - (now - lastSkill));
        double ready = 1.0 - remaining / (double) skillCooldown;
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 50, 150, 10);
        g.setColor(remaining == 0 ? Color.ORANGE : new Color(120, 90, 30));
        g.fillRect(10, 50, (int) (150 * ready), 10);
        g.setColor(Color.WHITE);
        g.drawString(remaining == 0 ? "Q: Nova READY" : "Q: Nova recharging...", 170, 60);

        // Goal text
        if (tower.isAlive()) {
            g.drawString("Goal: destroy the tower, then the base!", 10, 85);
        } else if (base.isAlive()) {
            g.drawString("Tower destroyed! Attack the base!", 10, 85);
        }

        // Shop bar at the bottom
        int shopY = getHeight() - 12;
        drawShopItem(g, "[1] Sword +10 dmg (" + swordCost() + "g)",
                     gold >= swordCost(), 10, shopY);
        drawShopItem(g, "[2] Potion +50 HP (" + potionCost + "g)",
                     gold >= potionCost && heroHealth < maxHeroHealth, 250, shopY);
        if (bootsLevel < maxBoots) {
            drawShopItem(g, "[3] Boots +1 speed (" + bootsCost() + "g)",
                         gold >= bootsCost(), 500, shopY);
        } else {
            drawShopItem(g, "[3] Boots MAX", false, 500, shopY);
        }

        // End screens
        if (gameOver || victory) {
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 36));
            String message = victory ? "VICTORY!" : "GAME OVER";
            g.drawString(message, getWidth() / 2 - 100, getHeight() / 2 - 10);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            g.drawString("Press R to restart", getWidth() / 2 - 75, getHeight() / 2 + 25);
        }
    }
}