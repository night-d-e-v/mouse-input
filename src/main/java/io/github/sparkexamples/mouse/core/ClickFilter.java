package io.github.sparkexamples.mouse.core;

import io.github.sparkexamples.mouse.core.MouseFrame.Button;

/** Netty で受け取った信号をメインスレッドへ渡す。1 tick に最大 1 クリック。 */
public final class ClickFilter {
    private boolean attack, use, swing;
    private int quietSwing, quietUse, quietAttack;

    public synchronized void attack() { attack = true; }
    public synchronized void use() { use = true; }
    public synchronized void swing() { swing = true; }
    public synchronized void drop() { quietSwing = 5; }

    public synchronized Button poll() {
        Button result = Button.NONE;
        // 右クリック・Q に伴う腕振りを左クリックとして数えない。
        if (use) {
            if (quietUse == 0) result = Button.RIGHT;
            quietUse = 6; // 右長押しの再送でも毎回延長する
            quietSwing = Math.max(quietSwing, 3);
        } else if (attack || (swing && quietSwing == 0)) {
            if (quietAttack == 0) result = Button.LEFT;
            quietAttack = 3; // 攻撃と直後の腕振りをまとめる
        }
        attack = use = swing = false;
        if (quietSwing > 0) quietSwing--;
        if (quietUse > 0) quietUse--;
        if (quietAttack > 0) quietAttack--;
        return result;
    }
}
