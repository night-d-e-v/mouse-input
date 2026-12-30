package io.github.sparkexamples.mouse.core;

/** 1 tick 分の操作。x と y は左上原点、scroll はスロット変更方向の合計。 */
public record MouseFrame(float x, float y, Button button, int scroll) {
    public enum Button { NONE, LEFT, RIGHT }

    /** 隣り合うボタンが重ならないよう、右端と下端は含めない。 */
    public boolean inside(float left, float top, float width, float height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }
}
