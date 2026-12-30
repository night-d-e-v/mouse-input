package io.github.sparkexamples.mouse.core;

import io.github.sparkexamples.mouse.core.MouseFrame.Button;

/** Paper サーバーやクライアントを立ち上げずに実行できる境界値テスト。 */
public final class InputChecks {
    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    public static void main(String[] args) {
        // ゲームを起動せず、視点 → クリック → ボタン判定を 1 tick 再現する。
        var cursor = new Cursor(0, 0, 100, true);
        var signals = new ClickFilter();
        signals.attack();
        signals.swing();
        boolean reset = cursor.update(7, 1);
        var hit = new MouseFrame(cursor.x(), cursor.y(), signals.poll(), Cursor.scrollDirection(8, 0));
        check(!reset && hit.x() == 314 && hit.y() == 150 && hit.scroll() == 1, "入力の統合");
        check(hit.button() == Button.LEFT && hit.inside(224, 130, 96, 28), "中央のボタンを選択");
        check(signals.poll() == Button.NONE, "クリックを次の tick に持ち越さない");

        var c = new Cursor(179, 0, 100, false);
        c.update(-179, 3);
        check(c.x() == 284 && c.y() == 162, "横向きの折り返しと下方向");
        c.update(179, 0);
        check(c.x() == 272 && c.y() == 144, "逆方向の折り返し");
        c.update(Float.NaN, 1);
        c.update(180, Float.POSITIVE_INFINITY);
        c.update(180, 1);
        check(c.x() == 278 && c.y() == 150, "異常値を基準角にしない");
        check(c.update(280, 66) && c.x() == 543 && c.y() == 287, "右下で止まり pitch を戻す");
        check(!c.update(278, 70) && c.x() == 531 && c.y() == 287, "復帰中も左右は動く");
        check(!c.update(278, 0) && c.y() == 287, "リセットでカーソルを動かさない");
        c.update(178, -60);
        check(c.x() == 0 && c.y() == 0, "左上で止まる");

        var precise = new Cursor(0, -80, 100, true);
        check(precise.update(0, -80), "上を向いて開始");
        precise.update(1, 0);
        check(precise.x() > 272 && precise.x() < 278 && precise.y() == 144, "低速の精密移動");
        float before = precise.x();
        precise.update(11, 0);
        check(precise.x() - before == 60, "高速の移動");
        var fast = new Cursor(0, 0, 300, false);
        fast.update(1, 0);
        check(fast.x() == 284, "感度を 200 % に制限");

        check(Cursor.scrollDirection(8, 0) == 1 && Cursor.scrollDirection(0, 8) == -1, "ホイールの循環");
        check(Cursor.scrollDirection(2, 2) == 0 && Cursor.scrollDirection(2, 6) == 1, "スロット差");
        var frame = new MouseFrame(20, 30, Button.LEFT, 0);
        check(frame.inside(20, 30, 10, 10) && !frame.inside(10, 20, 10, 10), "矩形の境界");

        var clicks = new ClickFilter();
        clicks.attack();
        clicks.swing();
        check(clicks.poll() == Button.LEFT, "攻撃と腕振りを一つにまとめる");
        clicks.swing();
        check(clicks.poll() == Button.NONE, "遅れて届いた腕振りを無視する");
        clicks.use();
        clicks.swing();
        check(clicks.poll() == Button.RIGHT, "右クリックを左と誤認しない");
        for (int i = 0; i < 3; i++) {
            for (int tick = 0; tick < 3; tick++) clicks.poll();
            clicks.use();
            check(clicks.poll() == Button.NONE, "使用の長押し再送");
        }
        for (int tick = 0; tick < 5; tick++) clicks.poll();
        clicks.use();
        check(clicks.poll() == Button.RIGHT, "次の右クリックを認識");
        clicks.drop();
        clicks.swing();
        check(clicks.poll() == Button.NONE, "Q に伴う腕振りは除外");
        for (int tick = 0; tick < 5; tick++) clicks.poll();
        clicks.swing();
        check(clicks.poll() == Button.LEFT, "空振りを認識");
        System.out.println("InputChecks passed");
    }
}
