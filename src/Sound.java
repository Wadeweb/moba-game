import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;

// Generates and plays simple sound effects (no audio files needed)
public class Sound {

    private static final float SAMPLE_RATE = 44100f;
    private static boolean enabled = true;

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    // Play a tone that slides from startHz to endHz and fades out
    private static void tone(double startHz, double endHz, int ms, double volume) {
        if (!enabled) {
            return;
        }

        // Run on a separate thread so the game never freezes while sound loads
        Thread t = new Thread(() -> {
            try {
                int samples = (int) (SAMPLE_RATE * ms / 1000);
                byte[] data = new byte[samples * 2];
                double phase = 0;

                for (int i = 0; i < samples; i++) {
                    double progress = i / (double) samples;
                    double freq = startHz + (endHz - startHz) * progress;
                    phase += 2 * Math.PI * freq / SAMPLE_RATE;
                    double fade = 1.0 - progress;
                    short value = (short) (Math.sin(phase) * fade * volume * Short.MAX_VALUE);
                    data[i * 2] = (byte) (value & 0xFF);
                    data[i * 2 + 1] = (byte) ((value >> 8) & 0xFF);
                }

                AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
                Clip clip = AudioSystem.getClip();
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) {
                        clip.close();
                    }
                });
                clip.open(format, data, 0, data.length);
                clip.start();
            } catch (Exception e) {
                // No sound device available: ignore and keep the game running
            }
        });
        t.setDaemon(true);
        t.start();
    }

    public static void attack()    { tone(900, 500, 90, 0.25); }
    public static void nova()      { tone(300, 900, 250, 0.30); }
    public static void ultimate()  { tone(200, 1000, 600, 0.35); }
    public static void hurt()      { tone(200, 80, 150, 0.40); }
    public static void kill()      { tone(500, 1000, 120, 0.30); }
    public static void buy()       { tone(700, 1200, 100, 0.30); }
    public static void towerDown() { tone(150, 40, 500, 0.50); }
    public static void gameOver()  { tone(400, 100, 700, 0.40); }
    public static void victory()   { tone(400, 1200, 700, 0.40); }
    public static void dash()      { tone(400, 1200, 120, 0.25); }
}