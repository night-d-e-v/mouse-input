package io.github.sparkexamples.mouse.paper;

import io.github.sparkexamples.mouse.core.ClickFilter;
import io.github.sparkexamples.mouse.core.Cursor;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.joml.Matrix4f;

/** カメラと座席を本人のクライアント内だけに作る。ワールドには一切追加しない。 */
final class FixedView {
    private final ServerPlayer player;
    private final Location start;
    private final Entity seat, camera, marker;
    private final TextDisplay plus;
    private final InboundClicks inbound;
    private float lastX = Float.NaN, lastY;

    FixedView(Player owner, ClickFilter clicks) {
        player = ((CraftPlayer) owner).getHandle();
        start = owner.getLocation();
        var world = owner.getWorld();
        var eye = MouseInput.cameraLocation(owner);

        camera = handle(world.createEntity(eye, ItemDisplay.class));
        seat = handle(world.createEntity(start, ItemDisplay.class));
        // 乗車状態のクライアントは、カメラを切り替えてもプレイヤーの向きを送信する。
        Vec3 mount = player.getVehicleAttachmentPoint(seat);
        var base = start.clone().add(mount.x, mount.y, mount.z);

        plus = world.createEntity(eye, TextDisplay.class);
        plus.setBillboard(Display.Billboard.CENTER);
        plus.setBrightness(new Display.Brightness(15, 15));
        plus.setDefaultBackground(false);
        plus.setBackgroundColor(Color.fromARGB(0));
        plus.setShadowed(true);
        plus.text(Component.text("+", NamedTextColor.AQUA));
        marker = handle(plus);
        position(Cursor.WIDTH / 2f, Cursor.HEIGHT / 2f);

        inbound = new InboundClicks(player.connection.connection.channel.pipeline(), player.getId(), clicks);
        try {
            player.connection.send(new ClientboundBundlePacket(List.of(
                    spawn(seat, base), spawn(camera, eye), spawn(marker, eye),
                    new ClientboundSetEntityDataPacket(marker.getId(), marker.getEntityData().packDirty()),
                    passengers(seat, player.getId()), passengers(camera, marker.getId()),
                    new ClientboundSetCameraPacket(camera))));
        } catch (RuntimeException failure) {
            inbound.stop();
            throw failure;
        }
    }

    boolean atStart(Player owner) {
        return owner.getWorld().equals(start.getWorld()) && start.distanceSquared(owner.getLocation()) < 0.01;
    }

    void update(Cursor cursor, boolean resetPitch) {
        if (resetPitch) player.connection.send(new ClientboundPlayerRotationPacket(0, true, 0, false));
        if (lastX == cursor.x() && lastY == cursor.y()) return;
        position(cursor.x(), cursor.y());
        var changed = marker.getEntityData().packDirty();
        if (changed != null) player.connection.send(new ClientboundSetEntityDataPacket(marker.getId(), changed));
    }

    private void position(float x, float y) {
        // 基準 FOV 70°、仮想画面の高さ 480。拡大しても「＋」の中心を判定位置に合わせる。
        float depth = 0.4f;
        float size = 2.6f;
        float unit = (float) (depth * Math.tan(Math.toRadians(35)) / 240);
        plus.setTransformationMatrix(new Matrix4f()
                .translation((x - Cursor.WIDTH / 2f) * unit, (Cursor.HEIGHT / 2f - y - 5 * size) * unit, -depth)
                .scale(40 * size * unit));
        lastX = x;
        lastY = y;
    }

    void close(boolean online) {
        inbound.stop();
        if (!online) return;
        // 先に視点と乗車を戻す。カメラの参照先を消すのはその後。
        player.connection.send(new ClientboundBundlePacket(List.of(
                new ClientboundSetCameraPacket(player), passengers(seat),
                new ClientboundRemoveEntitiesPacket(marker.getId(), camera.getId(), seat.getId()),
                new ClientboundPlayerRotationPacket(start.getYaw(), false, start.getPitch(), false))));
    }

    private static Entity handle(org.bukkit.entity.Entity entity) {
        return ((CraftEntity) entity).getHandle();
    }

    private static ClientboundAddEntityPacket spawn(Entity entity, Location at) {
        return new ClientboundAddEntityPacket(entity.getId(), entity.getUUID(), at.getX(), at.getY(), at.getZ(),
                at.getPitch(), at.getYaw(), entity.getType(), 0, Vec3.ZERO, at.getYaw());
    }

    private static ClientboundSetPassengersPacket passengers(Entity vehicle, int... ids) {
        // Entity.addPassenger() はサーバーの乗車状態まで変えるので、ID 列から直接組み立てる。
        var bytes = new FriendlyByteBuf(Unpooled.buffer());
        try {
            bytes.writeVarInt(vehicle.getId());
            bytes.writeVarIntArray(ids);
            return ClientboundSetPassengersPacket.STREAM_CODEC.decode(bytes);
        } finally {
            bytes.release();
        }
    }
}
