package io.github.sparkexamples.mouse.core;

import static io.github.sparkexamples.mouse.core.RightGesture.Result.*;

public final class GestureChecks {
    public static void main(String[] args) {
        var gesture = new RightGesture();
        gesture.press(0, 179.9f, 4);
        gesture.move(-179.9f, 4.1f);
        check(!gesture.dragging());
        check(gesture.release(249_999_999) == TAP);
        check(gesture.release(249_999_999) == NONE);

        gesture.press(0, 12, 3);
        gesture.press(200_000_000, 12, 3);
        check(gesture.release(250_000_000) == HOLD);
        gesture.press(0, 179, 5);
        check(gesture.move(179.25f, 5).dx() == 0);
        check(gesture.move(Float.NaN, 0).dy() == 0);
        var first = gesture.move(-179, 6);
        check(first.dx() == 2 && first.dy() == 1);
        check(gesture.move(-178.875f, 6).dx() == .125f);
        check(gesture.release(100_000_000) == DRAG);

        gesture.press(0, -179, 0);
        check(gesture.move(179, 0).dx() == -2);
        gesture.cancel();
        check(!gesture.active() && !gesture.dragging() && gesture.release(1) == NONE);

        var dig = new DigHold<String>();
        dig.start("A", 20, 100);
        dig.start("B", 21, 100);
        dig.stop("A");
        check(dig.active(120) && !dig.active(121));
        dig.start("B", 200, 100);
        dig.stop("B");
        check(!dig.active(201));
        System.out.println("GestureChecks passed");
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
