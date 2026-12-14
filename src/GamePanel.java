import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.JPanel;
import javax.swing.Timer;

public class GamePanel extends JPanel {

    // World size (the window is a camera that moves around inside it).
    // Change these two numbers to make the map bigger or smaller.
    private static final int WORLD_W = 4000;
    private static final int WORLD_H = 2400;

    // 2.5D look: how much the ground is squashed vertically.
    // 1.0 = flat top-down view, lower = more tilted (try 0.5 to 0.8)
    private static final double TILT = 0.6;

    // Lane (the tan strip across the middle) and hero start, worked out from the world size
    private static final int LANE_H = 200;
    private static final int LANE_Y = WORLD_H / 2 - LANE_H / 2;
    private static final int START_X = 200;
    private static final int START_Y = WORLD_H / 2 - 20;

    // Camera position (top-left of the view, in world coordinates)
    private int camX = 0;
    private int camY = 0;

    // Game screens
    private boolean started = false;  // false = start menu
    private boolean paused = false;
    private long pauseStart = 0;

    // Hero
    private int x = START_X;
    private int y = START_Y;
    private final int size = 40;
    private int speed = 4;
    private boolean up, down, left, right;
    private int faceX = 1;
    private int faceY = 0;
    private final int maxHeroHealth = 100;
    private int heroHealth = maxHeroHealth;
    private final Image heroImage = loadHeroImage();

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

    // Dash (SPACE)
    private long lastDash = 0;
    private long dashEnd = 0;
    private final long dashCooldown = 3000;  // milliseconds
    private final long dashDuration = 150;   // how long the burst lasts

    // Gold and shop
    private int gold = 0;
    private int swordLevel = 0;
    private int bootsLevel = 0;
    private final int maxBoots = 3;
    private final int potionCost = 40;
    private boolean towerRewarded = false;

    // Enemy minion waves
    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<EnemyShot> enemyShots = new ArrayList<>();
    private final int maxEnemies = 4;
    private final long spawnInterval = 5000; // milliseconds between spawns
    private long lastSpawn = System.currentTimeMillis();
    private final int enemyHealth = 60;
    private final int enemyDamage = 10;
    private final int enemyShotDamage = 8;
    private final long hitCooldown = 800;
    private long lastHit = 0;

    // Floating damage numbers
    private final ArrayList<FloatingText> floatingTexts = new ArrayList<>();

    // Decoration: trees scattered around the map
    private final ArrayList<int[]> trees = makeTrees();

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

    // A shot fired by a ranged enemy
    private static class EnemyShot {
        double x, y, dx, dy;
        double traveled = 0;

        EnemyShot(double x, double y, double dx, double dy) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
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

    // A number that floats up and fades out
    private static class FloatingText {
        double x, y;
        String text;
        Color color;
        int life = 40; // frames left

        FloatingText(double x, double y, String text, Color color) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
        }
    }

    // Something standing on the ground. Drawn back-to-front using sortY.
    private static class Renderable {
        final double sortY;
        final Runnable draw;

        Renderable(double sortY, Runnable draw) {
            this.sortY = sortY;
            this.draw = draw;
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

                if (code == KeyEvent.VK_M) {
                    Sound.setEnabled(!Sound.isEnabled());
                }

                // Start menu: only ENTER does something
                if (!started) {
                    if (code == KeyEvent.VK_ENTER) {
                        started = true;
                        restart();
                    }
                    return;
                }

                if (code == KeyEvent.VK_P && !gameOver && !victory) {
                    togglePause();
                }

                if (!paused && !gameOver && !victory) {
                    if (code == KeyEvent.VK_J) attack();
                    if (code == KeyEvent.VK_Q) useSkill();
                    if (code == KeyEvent.VK_E) useUltimate();
                    if (code == KeyEvent.VK_SPACE) useDash();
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

    // Load the hero picture; returns null if it can't be found
    private Image loadHeroImage() {
        try {
            return ImageIO.read(new File("images/hero.png"));
        } catch (Exception e) {
            return null; // no picture: the code-drawn hero is used instead
        }
    }

    // Place trees at fixed random spots (same every run), keeping the lane clear
    private ArrayList<int[]> makeTrees() {
        ArrayList<int[]> list = new ArrayList<>();
        Random rnd = new Random(7);
        for (int i = 0; i < 220; i++) {
            int tx = 60 + rnd.nextInt(WORLD_W - 120);
            int ty = 60 + rnd.nextInt(WORLD_H - 120);
            if (ty > LANE_Y - 70 && ty < LANE_Y + LANE_H + 70) {
                continue; // keep the lane clear
            }
            list.add(new int[] { tx, ty });
        }
        return list;
    }

    // Tower and base are created here so restart() can rebuild them
    private Structure newTower() {
        return new Structure(WORLD_W - 700, WORLD_H / 2 - 25, 50, 200, new Color(150, 0, 150));
    }

    private Structure newBase() {
        return new Structure(WORLD_W - 200, WORLD_H / 2 - 40, 80, 300, new Color(200, 100, 0));
    }

    private void setKey(int code, boolean pressed) {
        if (code == KeyEvent.VK_W) up = pressed;
        if (code == KeyEvent.VK_S) down = pressed;
        if (code == KeyEvent.VK_A) left = pressed;
        if (code == KeyEvent.VK_D) right = pressed;
    }

    // Create a new minion somewhere in the enemy half of the map
    // (1 in 3 is a ranged minion)
    private void spawnEnemy() {
        int newX = WORLD_W / 3 + (int) (Math.random() * (WORLD_W - 900 - WORLD_W / 3));
        int newY = 300 + (int) (Math.random() * (WORLD_H - 600));
        if (Math.random() < 0.33) {
            enemies.add(new RangedEnemy(newX, newY, enemyHealth - 10));
        } else {
            enemies.add(new Enemy(newX, newY, enemyHealth));
        }
        lastSpawn = System.currentTimeMillis();
    }

    private void restart() {
        x = START_X;
        y = START_Y;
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
        enemyShots.clear();
        floatingTexts.clear();
        enemies.clear();
        spawnEnemy();
        tower = newTower();
        base = newBase();
        lastHit = 0;
        lastTowerShot = 0;
        lastSkill = 0;
        lastUlt = 0;
        ultEnd = 0;
        lastDash = 0;
        dashEnd = 0;
        paused = false;
        gameOver = false;
        victory = false;
    }

    // Pause the game, and when resuming, push every timer forward
    // so cooldowns and spawns don't "run" while paused
    private void togglePause() {
        long now = System.currentTimeMillis();
        if (!paused) {
            paused = true;
            pauseStart = now;
        } else {
            paused = false;
            shiftTimers(now - pauseStart);
        }
    }

    private void shiftTimers(long d) {
        lastAttack += d;
        lastSkill += d;
        lastUlt += d;
        ultEnd += d;
        lastDash += d;
        dashEnd += d;
        lastHit += d;
        lastTowerShot += d;
        lastSpawn += d;
        for (Clone c : clones) {
            c.lastShot += d;
        }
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
        floatingTexts.add(new FloatingText(x + size / 2.0 - 10, y - 5, "-" + amount, Color.RED));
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

    // Dash: a quick burst of speed in the direction you are facing
    private void useDash() {
        long now = System.currentTimeMillis();
        if (now - lastDash < dashCooldown) {
            return;
        }
        lastDash = now;
        dashEnd = now + dashDuration;
        Sound.dash();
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
        if (!started || paused || gameOver || victory) {
            return; // menu, pause or end screen: freeze the game
        }

        long now = System.currentTimeMillis();
        boolean dashing = now < dashEnd;

        int dx = (right ? 1 : 0) - (left ? 1 : 0);
        int dy = (down ? 1 : 0) - (up ? 1 : 0);

        if (dx != 0 || dy != 0) {
            faceX = dx;
            faceY = dy;
        }

        // While dashing, move in the facing direction at triple speed
        int moveX = dashing ? faceX : dx;
        int moveY = dashing ? faceY : dy;
        int moveSpeed = dashing ? speed * 3 : speed;

        x += moveX * moveSpeed;
        y += moveY * moveSpeed;

        // Keep the hero inside the world
        x = Math.max(0, Math.min(x, WORLD_W - size));
        y = Math.max(0, Math.min(y, WORLD_H - size));

        // Clones follow the hero and shoot
        updateClones(now);

        // Move projectiles
        for (Projectile b : bullets) {
            b.x += b.dx;
            b.y += b.dy;
            b.traveled += Math.hypot(b.dx, b.dy);
        }

        // Projectiles hit things (showing damage numbers) or disappear
        bullets.removeIf(b -> {
            for (Enemy en : enemies) {
                if (en.isHit(b.x, b.y)) {
                    en.takeDamage(b.damage);
                    floatingTexts.add(new FloatingText(b.x, b.y, "" + b.damage, b.color));
                    return true;
                }
            }
            if (tower.isAlive() && tower.isHit(b.x, b.y)) {
                tower.takeDamage(b.damage);
                floatingTexts.add(new FloatingText(b.x, b.y, "" + b.damage, b.color));
                return true;
            }
            // The base can only be damaged after the tower is destroyed
            if (!tower.isAlive() && base.isAlive() && base.isHit(b.x, b.y)) {
                base.takeDamage(b.damage);
                floatingTexts.add(new FloatingText(b.x, b.y, "" + b.damage, b.color));
                return true;
            }
            return b.traveled > bulletRange
                || b.x < 0 || b.x > WORLD_W || b.y < 0 || b.y > WORLD_H;
        });

        // Every minion chases the hero; ranged ones also shoot
        double heroCx = x + size / 2.0;
        double heroCy = y + size / 2.0;
        boolean touching = false;
        for (Enemy en : enemies) {
            en.chase(heroCx, heroCy);
            if (en.touches(x, y, size)) {
                touching = true;
            }
            double[] dir = en.tryShoot(heroCx, heroCy, now);
            if (dir != null) {
                enemyShots.add(new EnemyShot(en.getCenterX(), en.getCenterY(),
                                             dir[0] * 5, dir[1] * 5));
            }
        }
        if (touching && now - lastHit >= hitCooldown) {
            damageHero(enemyDamage);
            lastHit = now;
        }

        // Enemy shots fly and hurt the hero
        for (EnemyShot s : enemyShots) {
            s.x += s.dx;
            s.y += s.dy;
            s.traveled += Math.hypot(s.dx, s.dy);
        }
        enemyShots.removeIf(s -> {
            if (s.x >= x && s.x <= x + size && s.y >= y && s.y <= y + size) {
                damageHero(enemyShotDamage);
                return true;
            }
            return s.traveled > 500
                || s.x < 0 || s.x > WORLD_W || s.y < 0 || s.y > WORLD_H;
        });

        // Tower shoots the hero while the hero is in range
        if (heroInTowerRange() && now - lastTowerShot >= towerCooldown) {
            damageHero(towerDamage);
            lastTowerShot = now;
        }

        // Dead minions: each gives a kill and gold (ranged ones give more)
        int killed = 0;
        for (Enemy en : enemies) {
            if (!en.isAlive()) {
                killed++;
                gold += en.getReward();
                floatingTexts.add(new FloatingText(en.getCenterX(), en.getCenterY() - 30,
                                                   "+" + en.getReward() + "g", Color.YELLOW));
            }
        }
        if (killed > 0) {
            Sound.kill();
            kills += killed;
        }
        enemies.removeIf(en -> !en.isAlive());

        // Damage numbers float up and fade
        for (FloatingText t : floatingTexts) {
            t.y -= 0.8;
            t.life--;
        }
        floatingTexts.removeIf(t -> t.life <= 0);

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

    // ===================== DRAWING =====================

    // Convert a world x position to a screen x position
    private int sx(double wx) {
        return (int) (wx - camX);
    }

    // Convert a world y position to a screen y position (squashed by TILT)
    private int sy(double wy) {
        return (int) ((wy - camY) * TILT);
    }

    // Make a color lighter (factor > 1) or darker (factor < 1)
    private Color shade(Color c, double f) {
        return new Color(Math.min(255, (int) (c.getRed() * f)),
                         Math.min(255, (int) (c.getGreen() * f)),
                         Math.min(255, (int) (c.getBlue() * f)),
                         c.getAlpha());
    }

    // Soft dark oval on the ground under something
    private void drawShadow(Graphics g, double wx, double wy, int w) {
        int h = Math.max(4, (int) (w * 0.35));
        g.setColor(new Color(0, 0, 0, 70));
        g.fillOval(sx(wx) - w / 2, sy(wy) - h / 2, w, h);
    }

    // A 3D-looking box: front face, top face and a shadow.
    // wx, wy = center on the ground. h = height in pixels. lift = how high above the ground.
    private void drawBox(Graphics g, double wx, double wy, int w, int d, int h, int lift, Color c) {
        int cx = sx(wx);
        int cy = sy(wy);
        int depth = Math.max(2, (int) (d * TILT));
        int left = cx - w / 2;
        int front = cy + depth / 2 - lift;
        int back = cy - depth / 2 - lift;

        if (lift == 0) {
            drawShadow(g, wx + 6, wy + 6, (int) (w * 1.3));
        }

        // Front face (darker)
        g.setColor(shade(c, 0.7));
        g.fillRect(left, front - h, w, h);
        // Top face (lighter)
        g.setColor(shade(c, 1.15));
        g.fillRect(left, back - h, w, front - back);
        // Outlines
        g.setColor(shade(c, 0.45));
        g.drawRect(left, front - h, w, h);
        g.drawRect(left, back - h, w, front - back);
    }

    // Health bar drawn just above topY
    private void drawBar(Graphics g, int cx, int topY, int w, double ratio) {
        g.setColor(Color.DARK_GRAY);
        g.fillRect(cx - w / 2, topY - 10, w, 6);
        g.setColor(Color.GREEN);
        g.fillRect(cx - w / 2, topY - 10, (int) (w * Math.max(0, ratio)), 6);
    }

    private void drawEnemy(Graphics g, Enemy en) {
        double wx = en.getCenterX();
        double wy = en.getCenterY();
        int w = (int) (en.getSize() * 0.9);
        int h = (en instanceof RangedEnemy) ? 54 : 40;
        int depth = Math.max(2, (int) (w * TILT));

        drawBox(g, wx, wy, w, w, h, 0, en.getBodyColor());

        // Eyes on the front face
        int cx = sx(wx);
        int front = sy(wy) + depth / 2;
        g.setColor(Color.WHITE);
        g.fillOval(cx - 12, front - h + 8, 10, 10);
        g.fillOval(cx + 2, front - h + 8, 10, 10);
        g.setColor(Color.BLACK);
        g.fillOval(cx - 8, front - h + 11, 4, 5);
        g.fillOval(cx + 6, front - h + 11, 4, 5);

        drawBar(g, cx, sy(wy) - depth / 2 - h, w, en.getHealthRatio());
    }

    private void drawStructure(Graphics g, Structure s, boolean isBase) {
        double wx = s.getCenterX();
        double wy = s.getCenterY();
        int w = s.getSize();

        // Destroyed: low pile of rubble
        if (!s.isAlive()) {
            drawBox(g, wx, wy, w, w, 10, 0, Color.GRAY);
            return;
        }

        Color c = s.getColor();
        int cx = sx(wx);
        int depth = Math.max(2, (int) (w * TILT));
        int topY;

        if (isBase) {
            // Big lower block with a smaller block on top
            drawBox(g, wx, wy, w, w, 60, 0, c);
            int w2 = (int) (w * 0.6);
            drawBox(g, wx, wy, w2, w2, 36, 60, shade(c, 1.1));
            topY = sy(wy) - (int) (w2 * TILT) / 2 - 96;
        } else {
            // Tall tower with a glowing orb on top
            drawBox(g, wx, wy, w, w, 100, 0, c);
            int boxTop = sy(wy) - depth / 2 - 100;
            g.setColor(new Color(255, 220, 80, 90));
            g.fillOval(cx - 16, boxTop - 26, 32, 32);
            g.setColor(new Color(255, 230, 100));
            g.fillOval(cx - 9, boxTop - 19, 18, 18);
            topY = boxTop - 30;
        }

        drawBar(g, cx, topY, w, s.getHealthRatio());
    }

    private void drawTree(Graphics g, int wx, int wy) {
        int cx = sx(wx);
        int cy = sy(wy);
        drawShadow(g, wx + 8, wy + 6, 50);

        // Trunk
        g.setColor(new Color(90, 60, 30));
        g.fillRect(cx - 5, cy - 28, 10, 28);
        // Leaves (three layers)
        g.setColor(new Color(25, 90, 35));
        g.fillOval(cx - 26, cy - 78, 52, 56);
        g.setColor(new Color(40, 120, 50));
        g.fillOval(cx - 18, cy - 86, 36, 40);
        g.setColor(new Color(70, 150, 70));
        g.fillOval(cx - 10, cy - 82, 14, 14);
    }

    private void drawStaff(Graphics2D g2, int fromX, int fromY, int toX, int toY) {
        g2.setColor(new Color(139, 90, 43));
        g2.setStroke(new BasicStroke(5));
        g2.drawLine(fromX, fromY, toX, toY);
        g2.setStroke(new BasicStroke(1));
        g2.setColor(Color.ORANGE);
        g2.fillOval(toX - 5, toY - 5, 10, 10);
    }

    private void drawHero(Graphics g, long now) {
        double hcx = x + size / 2.0;
        double hcy = y + size / 2.0;
        int scx = sx(hcx);
        int scy = sy(hcy);
        int bodyY = scy - 24; // center of the body, above the ground

        drawShadow(g, hcx + 4, hcy + 4, 50);

        // Dash afterimages
        if (now < dashEnd) {
            g.setColor(new Color(255, 255, 255, 110));
            g.fillOval(scx - faceX * 20 - 20, bodyY - (int) (faceY * 20 * TILT) - 26, 40, 52);
            g.setColor(new Color(255, 255, 255, 60));
            g.fillOval(scx - faceX * 40 - 20, bodyY - (int) (faceY * 40 * TILT) - 26, 40, 52);
        }

        // Custom picture, if there is one
        if (heroImage != null) {
            int iw = heroImage.getWidth(null);
            int ih = heroImage.getHeight(null);
            int drawH = 72;
            int drawW = iw * drawH / ih;
            int drawX = scx - drawW / 2;
            int drawY = scy + 8 - drawH;
            if (faceX < 0) {
                // facing left: draw the picture mirrored
                g.drawImage(heroImage, drawX + drawW, drawY, drawX, drawY + drawH,
                            0, 0, iw, ih, null);
            } else {
                g.drawImage(heroImage, drawX, drawY, drawX + drawW, drawY + drawH,
                            0, 0, iw, ih, null);
            }
            return;
        }

        // Code-drawn hero
        Graphics2D g2 = (Graphics2D) g;
        double len = Math.hypot(faceX, faceY);
        int endX = scx + (int) (faceX / len * 34);
        int endY = bodyY + (int) (faceY / len * 34 * TILT);
        boolean staffBehind = faceY < 0;

        if (staffBehind) {
            drawStaff(g2, scx, bodyY, endX, endY);
        }

        // Body with a highlight so it looks round
        g.setColor(new Color(240, 180, 40));
        g.fillOval(scx - 20, bodyY - 26, 40, 52);
        g.setColor(Color.ORANGE);
        g.drawOval(scx - 20, bodyY - 26, 40, 52);
        g.setColor(new Color(255, 235, 150, 150));
        g.fillOval(scx - 13, bodyY - 20, 14, 18);

        // Face (hidden when walking away from the camera)
        if (faceY >= 0) {
            int fx = scx + faceX * 4;
            g.setColor(new Color(255, 220, 170));
            g.fillOval(fx - 12, bodyY - 14, 24, 20);
            g.setColor(Color.BLACK);
            g.fillOval(fx - 7, bodyY - 7, 4, 4);
            g.fillOval(fx + 3, bodyY - 7, 4, 4);
        }

        if (!staffBehind) {
            drawStaff(g2, scx, bodyY, endX, endY);
        }
    }

    // A floating clone orb that bobs up and down
    private void drawClone(Graphics g, Clone c, long now) {
        drawShadow(g, c.x, c.y, 26);
        int bob = (int) (Math.sin(now / 200.0 + c.angle) * 4);
        int cx = sx(c.x);
        int cy = sy(c.y) - 30 - bob;
        g.setColor(new Color(80, 180, 255, 190));
        g.fillOval(cx - 14, cy - 14, 28, 28);
        g.setColor(new Color(255, 255, 255, 170));
        g.fillOval(cx - 8, cy - 10, 10, 10);
        g.setColor(Color.ORANGE);
        g.drawOval(cx - 14, cy - 14, 28, 28);
    }

    // Grass, lane and tower range
    private void drawGround(Graphics g, double viewWorldH) {
        // Checkered grass
        int startTx = (camX / 200) * 200;
        int startTy = (camY / 200) * 200;
        for (int tx = startTx; tx < camX + getWidth(); tx += 200) {
            for (int ty = startTy; ty < camY + viewWorldH; ty += 200) {
                boolean dark = ((tx / 200) + (ty / 200)) % 2 == 0;
                g.setColor(dark ? new Color(56, 135, 56) : new Color(66, 150, 66));
                int y1 = sy(ty);
                int y2 = sy(ty + 200);
                g.fillRect(sx(tx), y1, 200, y2 - y1 + 1);
            }
        }

        // Lane with a raised front edge
        int laneTop = sy(LANE_Y);
        int laneBottom = sy(LANE_Y + LANE_H);
        g.setColor(new Color(194, 170, 110));
        g.fillRect(sx(0), laneTop, WORLD_W, laneBottom - laneTop);
        g.setColor(new Color(150, 125, 75));
        g.fillRect(sx(0), laneBottom, WORLD_W, 8);

        // World border
        g.setColor(Color.DARK_GRAY);
        g.drawRect(sx(0), sy(0), WORLD_W, (int) (WORLD_H * TILT));

        // Tower range (an oval on the ground)
        if (tower.isAlive()) {
            int r = (int) towerRange;
            g.setColor(new Color(255, 0, 0, 90));
            g.drawOval(sx(tower.getCenterX()) - r, sy(tower.getCenterY()) - (int) (r * TILT),
                       r * 2, (int) (r * 2 * TILT));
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

    // Draw text centered horizontally
    private void drawCentered(Graphics g, String text, int yPos) {
        int w = g.getFontMetrics().stringWidth(text);
        g.drawString(text, (getWidth() - w) / 2, yPos);
    }

    // Start menu screen
    private void drawMenu(Graphics g) {
        g.setColor(new Color(20, 40, 30));
        g.fillRect(0, 0, getWidth(), getHeight());

        g.setColor(Color.ORANGE);
        g.setFont(new Font("Arial", Font.BOLD, 44));
        drawCentered(g, "MOBA GAME", 90);

        g.setColor(Color.WHITE);
        g.setFont(new Font("Arial", Font.PLAIN, 16));
        drawCentered(g, "Destroy the enemy tower, then the base!", 125);

        String[] lines = {
            "W A S D  -  Move",
            "J  -  Attack",
            "Q  -  Nova blast",
            "E  -  Clone Army (ultimate)",
            "SPACE  -  Dash",
            "1 / 2 / 3  -  Shop (sword, potion, boots)",
            "P  -  Pause          M  -  Sound on/off"
        };
        int lineY = 175;
        for (String line : lines) {
            drawCentered(g, line, lineY);
            lineY += 28;
        }

        g.setColor(Color.YELLOW);
        g.setFont(new Font("Arial", Font.BOLD, 22));
        drawCentered(g, "Press ENTER to start", 440);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Start menu: draw it and stop
        if (!started) {
            drawMenu(g);
            return;
        }

        long now = System.currentTimeMillis();

        // Camera: follow the hero, but never show outside the world.
        // The view shows more world vertically because the ground is squashed.
        double viewWorldH = getHeight() / TILT;
        camX = (int) Math.max(0, Math.min(x + size / 2.0 - getWidth() / 2.0, WORLD_W - getWidth()));
        camY = (int) Math.max(0, Math.min(y + size / 2.0 - viewWorldH / 2.0, WORLD_H - viewWorldH));

        // ===== Ground =====
        drawGround(g, viewWorldH);

        // ===== Things standing on the ground, drawn back-to-front =====
        ArrayList<Renderable> things = new ArrayList<>();

        for (int[] t : trees) {
            int px = sx(t[0]);
            int py = sy(t[1]);
            if (px < -60 || px > getWidth() + 60 || py < -100 || py > getHeight() + 60) {
                continue; // off screen
            }
            final int tx = t[0];
            final int ty = t[1];
            things.add(new Renderable(ty, () -> drawTree(g, tx, ty)));
        }
        for (Enemy en : enemies) {
            things.add(new Renderable(en.getCenterY(), () -> drawEnemy(g, en)));
        }
        things.add(new Renderable(tower.getCenterY(), () -> drawStructure(g, tower, false)));
        things.add(new Renderable(base.getCenterY(), () -> drawStructure(g, base, true)));
        things.add(new Renderable(y + size / 2.0, () -> drawHero(g, now)));
        for (Clone c : clones) {
            things.add(new Renderable(c.y, () -> drawClone(g, c, now)));
        }

        things.sort((a, b) -> Double.compare(a.sortY, b.sortY));
        for (Renderable r : things) {
            r.draw.run();
        }

        // ===== Effects drawn on top =====

        // Tower targeting line
        if (heroInTowerRange() && !gameOver) {
            g.setColor(Color.RED);
            g.drawLine(sx(tower.getCenterX()), sy(tower.getCenterY()) - 108,
                       sx(x + size / 2.0), sy(y + size / 2.0) - 24);
        }

        // Projectiles float above the ground, with a shadow below
        for (Projectile b : bullets) {
            drawShadow(g, b.x, b.y, 10);
            g.setColor(b.color);
            g.fillOval(sx(b.x) - 5, sy(b.y) - 27, 10, 10);
        }

        // Enemy shots (purple)
        for (EnemyShot s : enemyShots) {
            drawShadow(g, s.x, s.y, 12);
            g.setColor(new Color(200, 80, 255));
            g.fillOval(sx(s.x) - 6, sy(s.y) - 24, 12, 12);
        }

        // Floating damage numbers
        g.setFont(new Font("Arial", Font.BOLD, 14));
        for (FloatingText t : floatingTexts) {
            int alpha = Math.max(0, Math.min(255, t.life * 255 / 40));
            g.setColor(new Color(t.color.getRed(), t.color.getGreen(), t.color.getBlue(), alpha));
            g.drawString(t.text, sx(t.x), sy(t.y) - 30);
        }

        // ===== HUD (fixed on screen) =====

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

        // HUD: dash cooldown bar (SPACE)
        long dashRemaining = Math.max(0, dashCooldown - (now - lastDash));
        double dashReady = 1.0 - dashRemaining / (double) dashCooldown;
        g.setColor(Color.DARK_GRAY);
        g.fillRect(10, 82, 150, 10);
        g.setColor(dashRemaining == 0 ? Color.WHITE : Color.GRAY);
        g.fillRect(10, 82, (int) (150 * dashReady), 10);
        g.setColor(Color.WHITE);
        g.drawString(dashRemaining == 0 ? "SPACE: Dash READY" : "SPACE: Dash recharging...", 170, 92);

        // Goal text
        if (tower.isAlive()) {
            g.drawString("Goal: destroy the tower, then the base!", 10, 115);
        } else if (base.isAlive()) {
            g.drawString("Tower destroyed! Attack the base!", 10, 115);
        }

        // Minimap (top right, under the sound text)
        int mmW = 180;
        int mmH = 108;
        int mmX = getWidth() - mmW - 10;
        int mmY = 30;
        double mapSx = mmW / (double) WORLD_W;
        double mapSy = mmH / (double) WORLD_H;

        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(mmX, mmY, mmW, mmH);
        g.setColor(new Color(194, 170, 110));
        g.fillRect(mmX, mmY + (int) (LANE_Y * mapSy), mmW, Math.max(2, (int) (LANE_H * mapSy)));
        g.setColor(Color.WHITE);
        g.drawRect(mmX, mmY, mmW, mmH);
        // The rectangle showing what the camera sees
        g.drawRect(mmX + (int) (camX * mapSx), mmY + (int) (camY * mapSy),
                   (int) (getWidth() * mapSx), (int) (viewWorldH * mapSy));

        if (tower.isAlive()) {
            drawDot(g, new Color(180, 0, 180), mmX + tower.getCenterX() * mapSx,
                    mmY + tower.getCenterY() * mapSy, 3);
        }
        if (base.isAlive()) {
            drawDot(g, new Color(255, 120, 0), mmX + base.getCenterX() * mapSx,
                    mmY + base.getCenterY() * mapSy, 4);
        }
        for (Enemy en : enemies) {
            drawDot(g, Color.RED, mmX + en.getCenterX() * mapSx, mmY + en.getCenterY() * mapSy, 2);
        }
        drawDot(g, Color.CYAN, mmX + (x + size / 2.0) * mapSx, mmY + (y + size / 2.0) * mapSy, 3);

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

        // Pause screen
        if (paused) {
            g.setColor(new Color(0, 0, 0, 150));
            g.fillRect(0, 0, getWidth(), getHeight());
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 36));
            drawCentered(g, "PAUSED", getHeight() / 2 - 10);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            drawCentered(g, "Press P to resume", getHeight() / 2 + 25);
        }

        // End screens
        if (gameOver || victory) {
            g.setColor(Color.WHITE);
            g.setFont(new Font("Arial", Font.BOLD, 36));
            drawCentered(g, victory ? "VICTORY!" : "GAME OVER", getHeight() / 2 - 10);
            g.setFont(new Font("Arial", Font.PLAIN, 18));
            drawCentered(g, "Press R to restart", getHeight() / 2 + 25);
        }
    }
}