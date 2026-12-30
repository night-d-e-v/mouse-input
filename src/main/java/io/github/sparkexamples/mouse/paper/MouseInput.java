package io.github.sparkexamples.mouse.paper;

import io.github.sparkexamples.mouse.core.ClickFilter;
import io.github.sparkexamples.mouse.core.Cursor;
import io.github.sparkexamples.mouse.core.MouseFrame;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/** プラグインに 1 つ作成する。全 API とコールバックはメインスレッド用。 */
public final class MouseInput implements Listener, AutoCloseable {
    private static final class Session {
        final Player owner;
        final Cursor cursor;
        final ClickFilter clicks = new ClickFilter();
        final FixedView view;
        final Consumer<MouseFrame> receiver;
        final Runnable onClose;
        int scroll;

        Session(Player owner, int sensitivity, Consumer<MouseFrame> receiver, Runnable onClose) {
            this.owner = owner;
            this.receiver = Objects.requireNonNull(receiver);
            this.onClose = Objects.requireNonNull(onClose);
            cursor = new Cursor(owner.getYaw(), owner.getPitch(), sensitivity, true);
            view = new FixedView(owner, clicks);
        }

        void tick() {
            boolean reset = cursor.update(owner.getYaw(), owner.getPitch());
            view.update(cursor, reset);
            var frame = new MouseFrame(cursor.x(), cursor.y(), clicks.poll(), scroll);
            scroll = 0;
            receiver.accept(frame);
        }
    }

    private final Plugin plugin;
    private final BukkitTask timer;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public MouseInput(Plugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        timer = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    private static boolean available(Player player) {
        // 乗車中のクライアントが送る接地フラグには頼らず、足元の衝突を調べる。
        return player.isOnline() && !player.isDead() && !player.isFlying()
                && !player.isInsideVehicle() && player.getGameMode() != GameMode.SPECTATOR
                && player.wouldCollideUsing(player.getBoundingBox().shift(0, -0.02, 0));
    }

    public boolean isOpen(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /** 固定カメラの原点。表示を重ねる場合は open と同じタイミングで取得する。 */
    public static Location cameraLocation(Player player) {
        var eye = player.getEyeLocation();
        var front = eye.clone().add(eye.getDirection().multiply(0.42));
        return front.getBlock().isPassable() ? front : eye;
    }

    /** 既に開いている場合や、空中・乗車中・観戦中などは false。感度は 40～200 %。 */
    public boolean open(Player player, int sensitivity, Consumer<MouseFrame> receiver) {
        return open(player, sensitivity, receiver, () -> {});
    }

    /** 開いた画面を片付ける。F、切断、テレポートなど、どの終了経路でも一度だけ呼ぶ。 */
    public boolean open(Player player, int sensitivity, Consumer<MouseFrame> receiver, Runnable onClose) {
        if (timer.isCancelled() || isOpen(player) || !available(player)) return false;
        player.clearActiveItem();
        sessions.put(player.getUniqueId(), new Session(player, sensitivity, receiver, onClose));
        return true;
    }

    private void tick() {
        // コールバックから close / open されても次のプレイヤーの処理を続ける。
        for (var session : List.copyOf(sessions.values())) {
            Player owner = session.owner;
            if (sessions.get(owner.getUniqueId()) != session) continue;
            try {
                if (!available(owner) || !session.view.atStart(owner)) close(owner);
                else session.tick();
            } catch (RuntimeException failure) {
                close(owner);
                plugin.getLogger().log(Level.SEVERE, "マウス入力の処理に失敗しました", failure);
            }
        }
    }

    public void close(Player player) {
        Session session = sessions.remove(player.getUniqueId());
        if (session == null) return;
        try {
            session.view.close(player.isOnline());
        } finally {
            try {
                session.onClose.run();
            } catch (RuntimeException failure) {
                plugin.getLogger().log(Level.SEVERE, "画面の終了処理に失敗しました", failure);
            }
        }
    }

    @Override public void close() {
        timer.cancel();
        HandlerList.unregisterAll(this);
        for (var session : List.copyOf(sessions.values())) close(session.owner);
    }

    @EventHandler public void onScroll(PlayerItemHeldEvent event) {
        Session session = sessions.get(event.getPlayer().getUniqueId());
        if (session == null) return;
        event.setCancelled(true);
        session.scroll += Cursor.scrollDirection(event.getPreviousSlot(), event.getNewSlot());
    }

    @EventHandler public void onSwap(PlayerSwapHandItemsEvent event) {
        if (!isOpen(event.getPlayer())) return;
        event.setCancelled(true);
        close(event.getPlayer());
    }

    @EventHandler public void onUse(PlayerInteractEvent event) {
        // 感圧板などの PHYSICAL はそのまま通す。
        var action = event.getAction();
        if ((action.isLeftClick() || action.isRightClick()) && isOpen(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler public void onBreak(BlockBreakEvent event) {
        if (isOpen(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler public void onDrop(PlayerDropItemEvent event) {
        if (isOpen(event.getPlayer())) event.setCancelled(true);
    }

    @EventHandler public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player && isOpen(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player && isOpen(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) { close(event.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) { close(event.getPlayer()); }

    @EventHandler public void onDeath(PlayerDeathEvent event) { close(event.getEntity()); }
    @EventHandler public void onQuit(PlayerQuitEvent event) { close(event.getPlayer()); }
}
