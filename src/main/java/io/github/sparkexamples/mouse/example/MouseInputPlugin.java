package io.github.sparkexamples.mouse.example;

import io.github.sparkexamples.mouse.core.MouseFrame;
import io.github.sparkexamples.mouse.core.MouseFrame.Button;
import io.github.sparkexamples.mouse.paper.GestureInput;
import io.github.sparkexamples.mouse.paper.MouseInput;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** 利用例。個々の画面の状態は open ごとに作り、コールバックに保持させる。 */
public final class MouseInputPlugin extends JavaPlugin {
    private MouseInput input;
    private GestureInput gestures;

    @Override public void onEnable() {
        input = new MouseInput(this);
        gestures = new GestureInput(this);
    }

    @Override public void onDisable() {
        if (input != null) input.close();
        if (gestures != null) gestures.close();
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("ゲーム内で実行してください。");
            return true;
        }
        if (command.getName().equals("mousegesture")) {
            if (args.length != 0) return false;
            toggleGestures(player);
            return true;
        }
        if (input.isOpen(player)) {
            input.close(player);
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("class")) {
            if (new ClassMenu(this, player).open(input)) gestures.close(player);
            else player.sendMessage("乗り物を降り、地面の上で静止してから実行してください。観戦中は使えません。");
            return true;
        }
        if (args.length > 1 || (args.length == 1 && !args[0].matches("[0-9]{2,3}"))) return false;
        int sensitivity = args.length == 0 ? 100 : Integer.parseInt(args[0]);
        if (sensitivity < 40 || sensitivity > 200) return false;

        var demo = new CursorFeedback();
        if (input.open(player, sensitivity, frame -> demo.update(player, frame))) {
            gestures.close(player);
            player.sendMessage("水色の＋を動かし、左右クリック・ホイールで入力を確認。F で終了します。");
            player.sendMessage("空中への右クリックを試すときは、開く前に紙などを手に持ってください。");
        } else {
            player.sendMessage("乗り物を降り、地面の上で静止してから実行してください。観戦中は使えません。");
        }
        return true;
    }

    private void toggleGestures(Player player) {
        if (gestures.isOpen(player)) {
            gestures.close(player);
            player.sendActionBar(Component.empty());
            player.sendMessage("操作の観察を終了しました。");
        } else if (input.isOpen(player)) {
            player.sendMessage("先に F キーでカーソルを閉じてください。");
        } else {
            var demo = new GestureFeedback();
            if (gestures.open(player, Material.SHIELD, event -> demo.update(player, event))) {
                player.sendMessage("通常操作を観察します。採掘は実際に行われます。/mousegesture で終了。");
            }
        }
    }

    private static final class CursorFeedback {
        int wheel, clicks, age;
        String last = "待機中";
        String previous = "";

        void update(Player player, MouseFrame frame) {
            // 中央 96 × 28 のヒット判定。メニューならここを決定処理に差し替える。
            if (frame.button() == Button.LEFT && frame.inside(224, 130, 96, 28)) {
                player.sendMessage("中央を選択しました。");
            }
            wheel += frame.scroll();
            if (frame.button() != Button.NONE) {
                clicks++;
                last = frame.button() == Button.LEFT ? "左" : "右";
            }
            String status = "X " + (int) frame.x() + "   Y " + (int) frame.y()
                    + "   |   " + last + "  × " + clicks + "   |   ホイール " + wheel + "   |   F で終了";
            if (!status.equals(previous) || age++ >= 20) {
                player.sendActionBar(Component.text(status, NamedTextColor.AQUA));
                previous = status;
                age = 0;
            }
        }
    }

    private static final class GestureFeedback {
        int age;
        String last = "盾をメインハンドで使用 / ブロックを採掘";
        String previous = "";

        void update(Player player, GestureInput.Event event) {
            last = switch (event.released()) {
                case TAP -> "右 / タップ";
                case HOLD -> "右 / 長押し";
                case DRAG -> "右 / ドラッグ終了";
                case NONE -> last;
            };
            String status = event.digging() ? "左 / 採掘中"
                    : event.dragging() ? "右 / ドラッグ中"
                    : event.using() ? "右 / 使用中" : last;
            if (!status.equals(previous) || age++ >= 20) {
                player.sendActionBar(Component.text(status));
                previous = status;
                age = 0;
            }
        }
    }
}
