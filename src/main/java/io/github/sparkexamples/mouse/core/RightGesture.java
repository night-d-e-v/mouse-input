package io.github.sparkexamples.mouse.core;

/**
 * 連続使用できるアイテムの使用開始・回転・終了から、右ボタンの操作を分類する。
 * 1 人につき 1 インスタンス。時刻は同じ単調時計（System.nanoTime など）で渡す。
 */
public final class RightGesture {
    public enum Result { NONE, TAP, HOLD, DRAG }
    public record Motion(float dx, float dy) {}

    private static final long TAP_NANOS = 250_000_000L;
    private static final double DRAG_DEGREES = 0.35;
    private static final Motion STILL = new Motion(0, 0);
    private boolean active, dragging;
    private long start;
    private float yaw, pitch, pendingX, pendingY;

    public boolean active() { return active; }
    public boolean dragging() { return dragging; }

    public void press(long now, float yaw, float pitch) {
        if (active || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return;
        active = true;
        start = now;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    /** ドラッグ開始時には、しきい値を超える前の移動分もまとめて返す。 */
    public Motion move(float nextYaw, float nextPitch) {
        if (!active || !Float.isFinite(nextYaw) || !Float.isFinite(nextPitch)) return STILL;
        float dx = (nextYaw - yaw) % 360f;
        if (dx > 180) dx -= 360;
        if (dx < -180) dx += 360;
        pendingX += dx;
        pendingY += nextPitch - pitch;
        yaw = nextYaw;
        pitch = nextPitch;
        if (!dragging && Math.hypot(pendingX, pendingY) < DRAG_DEGREES) return STILL;
        dragging = true;
        Motion motion = new Motion(pendingX, pendingY);
        pendingX = pendingY = 0;
        return motion;
    }

    public Result release(long now) {
        if (!active) return Result.NONE;
        long duration = now - start;
        Result result = dragging ? Result.DRAG : duration < TAP_NANOS ? Result.TAP : Result.HOLD;
        cancel();
        return result;
    }

    /** 使用中断や画面を閉じた場合は、タップとして通知しない。 */
    public void cancel() {
        active = dragging = false;
        pendingX = pendingY = 0;
    }
}
