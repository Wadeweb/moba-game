import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.ArrayList;

public class GamePanel extends JPanel {

    // World size (the window is a camera that moves around inside it)
    private static final int WORLD_W = 2000;
    private static final int WORLD_H = 1200;

    // Hero
    private int x = 150;
    private int y = 580;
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

    // Ultimate: Clone Army (E)
    private final ArrayList<Clone> clones = new ArrayList<>();
    private long lastUlt = 0;
    private long ultEnd = 0;
    private final long ultCooldown = 20000;  // milliseconds
    private final long ultDuration = 8000;   // how long the clones last
    private final long cloneFireDelay = 600; // time between clone shots
    private final double cloneRange = 300;

    // Gold and shop
    private int gold = 0;
    private int swordLevel = 0;
    private int bootsLevel = 0;
    private final int maxBoots = 3;
    private final int potionCost = 40;
    private boolean towerRewarded = false;

    // Enemy minion waves
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final int maxEnemies = 4;
    private final long spawnInterval = 5000; // milliseconds between spawns
    private long lastSpawn = System.currentTimeMillis();
    private final int enemyHealth = 60;
    private final int enemyDamage = 10;
    private final long hitCooldown = 800;
    private long lastHit = 0;

    // Tower and base
    private Structure tower = newTower();
    private Structure base = newBase();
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

    // A clone orbits the hero and shoots on its own
    private static class Clone {
        double angle;
        double x, y;
        long lastShot = 0;

        Clone(double angle) {
            this.angle = angle;
        }
    }

    public GamePanel() {
        setPreferredSize(new Dimension(800, 500));
        setBackground(new Color(60, 140, 60));
        setFocusable(true);
        spawnEnemy();

        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                setKey(code, true);

                if (code == KeyEvent.VK_M) {
                    Sound.setEnabled(!Sound.isEnabled());
                }

                if (!gameOver && !victory) {
                    if (code == KeyEvent.VK_J) attack();
                    if (code == KeyEvent.VK_Q) useSkill();
                    if (code == KeyEvent.VK_E) useUltimate();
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

    // Tower and base are created here so restart() can rebuild them
    private Structure newTower() {
        return new Structure(1400, 575, 50, 200, new Color(150, 0, 150));
    }

    private Structure newBase() {
        return new Structure(1800, 560, 80, 300, new Color(200, 100, 0));
    }

    private void setKey(int code, boolean pressed) {
        if (code == KeyEvent.VK_W) up = pressed;
        if (code == KeyEvent.VK_S) down = pressed;
        if (code == KeyEvent.VK_A) left = pressed;
        if (code == KeyEvent.VK_D) right = pressed;
    }

    // Create a new minion near the enemy base
    private void spawnEnemy() {
        int newY = 150 + (int) (Math.random() * (WORLD_H - 300));
        enemies.add(new Enemy(1700, newY, enemyHealth));
        lastSpawn = System.currentTimeMillis();
    }

    private void restart() {
        x = 150;
        y = 580;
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
        clones.clear();
        enemies.clear();
        spawnEnemy();
        tower = newTower();
        base = newBase();
        lastHit = 0;
        lastTowerShot = 0;
        lastSkill = 0;
        lastUlt = 0;
        ultEnd = 0;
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
            Sound.buy();
        } else if (item == 2 && gold >= potionCost && heroHealth < maxHeroHealth) {
            gold -= potionCost;
            heroHealth = Math.min(maxHeroHealth, heroHealth + 50);
            Sound.buy();
        } else if (item == 3 && bootsLevel < maxBoots && gold >= bootsCost()) {
            gold -= bootsCost();
            bootsLevel++;
            speed++;
            Sound.buy();
        }
    }

    private void damageHero(int amount) {
        heroHealth -= amount;
        if (heroHealth <= 0) {
            heroHealth = 0;
            gameOver = true;
            Sound.gameOver();
        } else {
            Sound.hurt();
        }
    }

    private void attack() {
        long now = System.currentTimeMillis();
        if (now - lastAttack < attackCooldown) {
            return;
        }
        lastAttack = now;
        Sound.attack();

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
        Sound.nova();

        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            double dx = Math.cos(angle) * 8;
            double dy = Math.sin(angle) * 8;
            bullets.add(new Projectile(x + size / 2.0, y + size / 2.0, dx, dy,
                                       skillDamage, Color.ORANGE));
        }
    }

    // Ultimate: summon 3 clones that fight for a few seconds
    private void useUltimate() {
        long now = System.currentTimeMillis();
        if (now - lastUlt < ultCooldown) {
            return;
        }
        lastUlt = now;
        ultEnd = now + ultDuration;
        Sound.ultimate();

        clones.clear();
        for (int i = 0; i < 3; i++) {
            clones.add(new Clone(i * 2 * Math.PI / 3));
        }
    }

    // Find the closest target to a point; returns {x, y} or null if none in range
    private double[] findTarget(double fromX, double fromY) {
        double bestDist = cloneRange;
        double[] best = null;

        for (Enemy en : enemies) {
            double d = Math.hypot(en.getCenterX() - fromX, en.getCenterY() - fromY);
            if (d <= bestDist) {
                bestDist = d;
                best = new double[] { en.getCenterX(), en.getCenterY() };
            }
        }
        if (tower.isAlive()) {
            double d = Math.hypot(tower.getCenterX() - fromX, tower.getCenterY() - fromY);
            if (d <= bestDist) {
                bestDist = d;
                best = new double[] { tower.getCenterX(), tower.getCenterY() };
            }
        } else if (base.isAlive()) {
            double d = Math.hypot(base.getCenterX() - fromX, base.getCenterY() - fromY);
            if (d <= bestDist) {
                bestDist = d;
                best = new double[] { base.getCenterX(), base.getCenterY() };
            }
        }
        return best;
    }

    // Move the clones around the hero and let them shoot
    private void updateClones(long now) {
        if (now > ultEnd) {
            clones.clear();
            return;
        }

        double heroCx = x + size / 2.0;
        double heroCy = y + size / 2.0;

        for (Clone c : clones) {
            c.angle += 0.05;
            c.x = heroCx + Math.cos(c.angle) * 70;
            c.y = heroCy + Math.sin(c.angle) * 70;

            if (now - c.lastShot >= cloneFireDelay) {
                double[] target = findTarget(c.x, c.y);
                if (target != null) {
                    double ddx = target[0] - c.x;
                    double ddy = target[1] - c.y;
                    double len = Math.hypot(ddx, ddy);
                    if (len > 0) {
                        bullets.add(new Projectile(c.x, c.y, ddx / len * 9, ddy / len * 9,
                                                   Math.max(5, attackDamage / 2),
                                                   new Color(100, 200, 255)));
                        c.lastShot = now;
                    }
                }
            }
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

        // Keep the hero inside the world
        x = Math.max(0, Math.min(x, WORLD_W - size));
        y = Math.max(0, Math.min(y, WORLD_H - size));

        long now = System.currentTimeMillis();

        // Clones follow the hero and shoot
        updateClones(now);

        // Move projectiles
        for (Projectile b : bullets) {
            b.x += b.dx;
            b.y += b.dy;
            b.traveled += Math.hypot(b.dx, b.dy);
        }

        // Projectiles hit things or disappear
        bullets.removeIf(b -> {
            for (Enemy en : enemies) {
                if (en.isHit(b.x, b.y)) {
                    en.takeDamage(b.damage);
                    return true;
                }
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
                || b.x < 0 || b.x > WORLD_W || b.y < 0 || b.y > WORLD_H;
        });

        // Every minion chases the hero; any one touching hurts (shared cooldown)
        boolean touching = false;
        for (Enemy en : enemies) {
            en.chase(x + size / 2.0, y + size / 2.0);
            if (en.touches(x, y, size)) {
                touching = true;
            }
        }
        if (touching && now - lastHit >= hitCooldown) {
            damageHero(enemyDamage);
            lastHit = now;
        }

        // Tower shoots the hero while the hero is in range
        if (heroInTowerRange() && now - lastTowerShot >= towerCooldown) {
            damageHero(towerDamage);
            lastTowerShot = now;
        }

        // Remove dead minions: each one gives a kill and gold
        int before = enemies.size();
        enemies.removeIf(en -> !en.isAlive());
        int killed = before - enemies.size();
        if (killed > 0) {
            Sound.kill();
        }
        kills += killed;
        gold += 30 * killed;

        // Spawn a new minion on a timer, up to the maximum
        if (enemies.size() < maxEnemies && now - lastSpawn >= spawnInterval) {
            spawnEnemy();
        }

        // Tower destroyed: bonus gold (once)
        if (!tower.isAlive() && !towerRewarded) {
            gold += 50;
            towerRewarded = true;
            Sound.towerDown();
        }

        // Base destroyed: you win
        if (!base.isAlive()) {
            victory = true;
            Sound.victory();
        }
    }

    // Draw one shop item: yellow if you can buy it, gray if not
    private void drawShopItem(Graphics g, String text, boolean canBuy, int xPos, int yPos) {
        g.setColor(canBuy ? Color.YELLOW : Color.LIGHT_GRAY);
        g.drawString(text, xPos, yPos);
    }

    // Draw a small dot on the minimap
    private void drawDot(Graphics g, Color color, double px, double py, int radius) {
        g.setColor(color);
        g.fillOval((int) px - radius, (int) py - radius, radius * 2, radius * 2);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Camera: follow the hero, but never show outside the world
        int camX = Math.max(0, Math.min(x + size / 2 - getWidth() / 2, WORLD_W - getWidth()));
        int camY = Math.max(0, Math.min(y + size / 2 - getHeight() / 2, WORLD_H - getHeight()));

        // ===== World drawing (moves with the camera) =====
        g.translate(-camX, -camY);

        // Lane
        g.setColor(new Color(194, 170, 110));
        g.fillRect(0, 500, WORLD_W, 200);

        // Grid, so you can see yourself moving
        g.setColor(new Color(0, 0, 0, 30));
        for (int gx = 0; gx <= WORLD_W; gx += 100) {
            g.drawLine(gx, 0, gx, WORLD_H);
        }
        for (int gy = 0; gy <= WORLD_H; gy += 100) {
            g.drawLine(0, gy, WORLD_W, gy);
        }

        // World border
        g.setColor(Color.DARK_GRAY);
        g.drawRect(0, 0, WORLD_W, WORLD_H);

        // Tower range circle
        if (tower.isAlive()) {
            g.setColor(new Color(255, 0, 0, 90));
            int r = (int) towerRange;
            g.drawOval((int) tower.getCenterX() - r, (int) tower.getCenterY() - r, r * 2, r * 2);
        }

        // Structures and minions
        tower.draw(g);
        base.draw(g);
        for (Enemy en : enemies) {
            en.draw(g);
        }

        // Hero: staff first, so the body draws on top of it
        Graphics2D g2 = (Graphics2D) g;
        double faceLen = Math.hypot(faceX, faceY);
        int cx = x + size / 2;
        int cy = y + size / 2;
        int staffX = (int) (cx + faceX / faceLen * 34);
        int staffY = (int) (cy + faceY / faceLen * 34);

        g2.setColor(new Color(139, 90, 43));
        g2.setStroke(new BasicStroke(5));
        g2.drawLine(cx, cy, staffX, staffY);
        g2.setStroke(new BasicStroke(1));

        // Body
        g.setColor(new Color(240, 180, 40));
        g.fillOval(x, y, size, size);
        g.setColor(Color.ORANGE);
        g.drawOval(x, y, size, size);

        // Face
        g.setColor(new Color(255, 220, 170));
        g.fillOval(x + 8, y + 10, 24, 22);
        g.setColor(Color.BLACK);
        g.fillOval(x + 14, y + 17, 4, 4);
        g.fillOval(x + 22, y + 17, 4, 4);

        // Clones (light blue with an orange outline)
        for (Clone c : clones) {
            g.setColor(new Color(80, 180, 255, 170));
            g.fillOval((int) c.x - 20, (int) c.y - 20, 40, 40);
            g.setColor(Color.ORANGE);
            g.drawOval((int) c.x - 20, (int) c.y - 20, 40, 40);
        }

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

        // ===== Screen drawing (HUD stays fixed on screen) =====
        g.translate(camX, camY);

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

        // HUD: sound on/off (top right)
        g.setColor(Color.WHITE);
        g.drawString("M: sound " + (Sound.isEnabled() ? "ON" : "OFF"), getWidth() - 110, 20);

        // HUD: skill cooldown bar (Q)
        long now = System.currentTimeMillis();
        long remaining = Math.max(0, skillCooldown - (now - lastSkill));
        double ready = 1.0 - remaining / (double) skillCooldown;
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 50, 150, 10);
        g.setColor(remaining == 0 ? Color.ORANGE : new Color(120, 90, 30));
        g.fillRect(10, 50, (int) (150 * ready), 10);
        g.setColor(Color.WHITE);
        g.drawString(remaining == 0 ? "Q: Nova READY" : "Q: Nova recharging...", 170, 60);

        // HUD: ultimate cooldown bar (E)
        long ultRemaining = Math.max(0, ultCooldown - (now - lastUlt));
        double ultReady = 1.0 - ultRemaining / (double) ultCooldown;
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 66, 150, 10);
        g.setColor(ultRemaining == 0 ? Color.CYAN : new Color(40, 100, 130));
        g.fillRect(10, 66, (int) (150 * ultReady), 10);
        g.setColor(Color.WHITE);
        String ultText;
        if (!clones.isEmpty()) {
            ultText = "E: Clones active! " + Math.max(0, (ultEnd - now) / 1000 + 1) + "s";
        } else if (ultRemaining == 0) {
            ultText = "E: Clone Army READY";
        } else {
            ultText = "E: Clone Army recharging...";
        }
        g.drawString(ultText, 170, 76);

        // Goal text
        g.setColor(Color.WHITE);
        if (tower.isAlive()) {
            g.drawString("Goal: destroy the tower, then the base!", 10, 100);
        } else if (base.isAlive()) {
            g.drawString("Tower destroyed! Attack the base!", 10, 100);
        }

        // Minimap (top right, under the sound text)
        int mmW = 150;
        int mmH = 90;
        int mmX = getWidth() - mmW - 10;
        int mmY = 30;
        double sx = mmW / (double) WORLD_W;
        double sy = mmH / (double) WORLD_H;

        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(mmX, mmY, mmW, mmH);
        g.setColor(new Color(194, 170, 110));
        g.fillRect(mmX, mmY + (int) (500 * sy), mmW, (int) (200 * sy));
        g.setColor(Color.WHITE);
        g.drawRect(mmX, mmY, mmW, mmH);
        // The rectangle showing what the camera sees
        g.drawRect(mmX + (int) (camX * sx), mmY + (int) (camY * sy),
                   (int) (getWidth() * sx), (int) (getHeight() * sy));

        if (tower.isAlive()) {
            drawDot(g, new Color(180, 0, 180), mmX + tower.getCenterX() * sx,
                    mmY + tower.getCenterY() * sy, 3);
        }
        if (base.isAlive()) {
            drawDot(g, new Color(255, 120, 0), mmX + base.getCenterX() * sx,
                    mmY + base.getCenterY() * sy, 4);
        }
        for (Enemy en : enemies) {
            drawDot(g, Color.RED, mmX + en.getCenterX() * sx, mmY + en.getCenterY() * sy, 2);
        }
        drawDot(g, Color.CYAN, mmX + (x + size / 2.0) * sx, mmY + (y + size / 2.0) * sy, 3);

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