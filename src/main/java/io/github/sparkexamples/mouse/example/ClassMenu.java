package io.github.sparkexamples.mouse.example;

import io.github.sparkexamples.mouse.core.Cursor;
import io.github.sparkexamples.mouse.core.MouseFrame;
import io.github.sparkexamples.mouse.paper.MouseInput;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;

/** /mouseinput class の例。選択はこの画面だけに保持し、装備やステータスは変更しない。 */
final class ClassMenu {
    private static final int WIDTH = 156, TOP = 42, HEIGHT = 206;

    private record Card(int x, String name, BlockDisplay border, BlockDisplay button, TextDisplay caption) {
        boolean contains(MouseFrame frame) {
            return frame.inside(x - WIDTH / 2, TOP, WIDTH, HEIGHT);
        }

        void highlight(boolean hover, boolean selected) {
            Material color = selected ? Material.LIME_CONCRETE
                    : hover ? Material.LIGHT_BLUE_CONCRETE : Material.GRAY_CONCRETE;
            border.setBlock(color.createBlockData());
            button.setBlock(color.createBlockData());
            caption.text(text(selected ? "選択中" : "選択する", hover || selected ? 0xffffff : 0xd3dce7));
        }
    }

    private final Plugin plugin;
    private final Player player;
    private final Location camera;
    private final List<Display> parts = new ArrayList<>();
    private final List<Card> cards = new ArrayList<>();
    private Card hovered, selected;
    private TextDisplay hint;

    ClassMenu(Plugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
        camera = MouseInput.cameraLocation(player);
    }

    boolean open(MouseInput input) {
        return input.open(player, 100, this::update, () -> parts.forEach(Display::remove));
    }

    private void update(MouseFrame frame) {
        if (cards.isEmpty()) draw();
        Card target = null;
        for (var card : cards) {
            if (card.contains(frame)) target = card;
        }
        if (target != null && frame.button() == MouseFrame.Button.LEFT && target != selected) {
            // 職業の保存やスキルの付与を行うならここで呼び出す。
            selected = target;
            hint.text(text(selected.name() + "を選択しました     F で閉じる", 0xbefa84));
        } else if (target == hovered) {
            return;
        }
        hovered = target;
        for (var card : cards) card.highlight(card == hovered, card == selected);
    }

    private void draw() {
        // 固定視点用の座席に乗った直後に出る「降りる」の案内を消す。
        player.sendActionBar(Component.empty());
        rectangle(161, -17, 222, 44, 0, Material.BLACK_CONCRETE);
        label(272, 5, 3, "職業を選択", 0xffe4a1);
        card(102, Material.DIAMOND_SWORD, "剣士", "剣で敵に斬り込む", 0x67f8ea);
        card(272, Material.BOW, "弓使い", "遠くから狙い撃つ", 0xffce79);
        card(442, Material.ENCHANTED_BOOK, "魔法使い", "魔法でまとめて攻撃", 0xd7a1ff);
        rectangle(104, 264, 336, 30, 0, Material.BLACK_CONCRETE);
        hint = label(272, 279, 1.55f, "左クリックで選択     F で閉じる", 0xffffff);
    }

    private void card(int x, Material icon, String name, String description, int tint) {
        var border = rectangle(x - WIDTH / 2, TOP, WIDTH, HEIGHT, 0, Material.GRAY_CONCRETE);
        rectangle(x - WIDTH / 2 + 3, TOP + 3, WIDTH - 6, HEIGHT - 6, 1, Material.BLACK_CONCRETE);
        float unit = unit(2);
        var item = add(ItemDisplay.class, at(x, 97, 2).rotateY((float) Math.PI).scale(78 * unit));
        item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
        item.setItemStack(ItemStack.of(icon));
        // バニラの照準が見えていても、中央の職業名に重ならないようにする。
        label(x, 162, 2.5f, name, tint);
        label(x, 186, 1.45f, description, 0xc2cdd9);
        var button = rectangle(x - 63, 201, 126, 32, 2, Material.GRAY_CONCRETE);
        var caption = label(x, 217, 1.75f, "選択する", 0xd3dce7);
        cards.add(new Card(x, name, border, button, caption));
    }

    // ここからは描画用の Paper API。Display は開いた本人にだけ見せる。
    private <T extends Display> T add(Class<T> type, Matrix4f transform) {
        T part = camera.getWorld().spawn(camera, type, display -> {
            display.setVisibleByDefault(false);
            display.setPersistent(false);
            display.setBillboard(Display.Billboard.CENTER);
            display.setBrightness(new Display.Brightness(15, 15));
            display.setTransformationMatrix(transform);
        });
        parts.add(part);
        player.showEntity(plugin, part);
        return part;
    }

    private BlockDisplay rectangle(int x, int y, int w, int h, int layer, Material material) {
        float unit = unit(layer);
        var block = add(BlockDisplay.class, at(x, y + h, layer).scale(w * unit, h * unit, .001f));
        block.setBlock(material.createBlockData());
        return block;
    }

    private TextDisplay label(int x, int y, float size, String value, int rgb) {
        var label = add(TextDisplay.class, at(x, y + 5 * size, 3).scale(40 * size * unit(3)));
        label.setDefaultBackground(false);
        label.setBackgroundColor(Color.fromARGB(0));
        label.setLineWidth(1024);
        label.setShadowed(true);
        label.text(text(value, rgb));
        return label;
    }

    private static Component text(String value, int rgb) {
        return Component.text(value, TextColor.color(rgb));
    }

    // FixedView と同じ仮想座標。カーソル (深さ 0.4) の奥に、背景 → 面 → アイコン → 文字を重ねる。
    private static float depth(int layer) { return .74f - layer * .08f; }
    private static float unit(int layer) {
        return (float) (depth(layer) * Math.tan(Math.toRadians(35)) / 240);
    }

    private static Matrix4f at(float x, float y, int layer) {
        float unit = unit(layer);
        return new Matrix4f().translation((x - Cursor.WIDTH / 2f) * unit,
                (Cursor.HEIGHT / 2f - y) * unit, -depth(layer));
    }
}
