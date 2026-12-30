package io.github.sparkexamples.mouse.core;

import java.util.Objects;

/** 採掘対象ごとに開始と中断を対応させる。中断が届かなくても期限を超えたら解除する。 */
public final class DigHold<T> {
    private T target;
    private long deadline;

    public void start(T block, long tick, int maxTicks) {
        if (maxTicks < 1) throw new IllegalArgumentException("maxTicks must be positive");
        target = Objects.requireNonNull(block);
        deadline = tick + maxTicks;
    }

    public void stop(T block) {
        if (Objects.equals(target, block)) target = null;
    }

    public boolean active(long tick) {
        if (tick >= deadline) target = null;
        return target != null;
    }
}
