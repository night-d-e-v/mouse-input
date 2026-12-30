package io.github.sparkexamples.mouse.core;

/** 視点の角度差を左上原点の仮想座標に変換する。Bukkit には依存しない。 */
public final class Cursor {
    public static final int WIDTH = 544;
    public static final int HEIGHT = 288;
    private final float speed;
    private final boolean precision;
    private float x = WIDTH / 2f, y = HEIGHT / 2f;
    private float yaw, pitch;
    private boolean resetting;

    public Cursor(float yaw, float pitch, int sensitivity, boolean precision) {
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) throw new IllegalArgumentException("angle");
        this.yaw = yaw % 360;
        this.pitch = pitch;
        this.speed = 6f * Math.clamp(sensitivity, 40, 200) / 100;
        this.precision = precision;
    }

    public float x() { return x; }
    public float y() { return y; }

    /** 1 tick に 1 回。true ならプレイヤーの pitch だけを 0° に戻すパケットを送る。 */
    public boolean update(float newYaw, float newPitch) {
        if (!Float.isFinite(newYaw) || !Float.isFinite(newPitch)) return false;
        newYaw %= 360;
        float dx = (newYaw - yaw) % 360;
        if (dx > 180) dx -= 360;
        if (dx < -180) dx += 360;
        yaw = newYaw;

        // リセット前に送信済みの古い pitch と、リセット自体の角度差を除外する。
        float dy = newPitch - pitch;
        if (resetting) {
            if (Math.abs(newPitch) >= 40) dy = 0;
            else {
                resetting = false;
                dy = newPitch;
            }
        }
        pitch = newPitch;

        // 数度以上の動きは等速。細かい動きだけ滑らかに減速する。
        double t = precision ? Math.min(1, Math.hypot(dx, dy) * speed / 12) : 1;
        float gain = (float) (speed * (0.48 + 0.52 * t * t * (3 - 2 * t)));
        x = Math.clamp(x + dx * gain, 0f, WIDTH - 1f);
        y = Math.clamp(y + dy * gain, 0f, HEIGHT - 1f);
        if (!resetting && Math.abs(pitch) >= 65) {
            resetting = true;
            return true;
        }
        return false;
    }

    /** 8 → 0 は +1、0 → 8 は -1。数字キーによる移動も同じ信号になる。 */
    public static int scrollDirection(int from, int to) {
        int distance = Math.floorMod(to - from + 4, 9) - 4;
        return Integer.signum(distance);
    }
}
