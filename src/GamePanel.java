import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import javax.swing.JPanel;

public class GamePanel extends JPanel {

    public GamePanel() {
        setPreferredSize(new Dimension(800, 500));
        setBackground(new Color(60, 140, 60)); // green map
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(Color.BLUE);
        g.fillOval(100, 200, 40, 40); // our hero
    }
}