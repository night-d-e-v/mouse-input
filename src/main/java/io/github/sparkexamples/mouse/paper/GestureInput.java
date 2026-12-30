package io.github.sparkexamples.mouse.paper;

import io.github.sparkexamples.mouse.core.DigHold;
import io.github.sparkexamples.mouse.core.RightGesture;
import io.papermc.paper.event.player.PlayerStopUsingItemEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * 通常視点でメインハンドの連続使用と採掘を観察する。操作をキャンセルしない。
 * 全 API とコールバックはメインスレッド用。各プレイヤーにつき 1 tick に 1 回通知する。
 */
public final class GestureInput implements Listener, AutoCloseable {
    /** released は解放した tick だけ NONE 以外。dx, dy はドラッグ中の角度差（度）。 */
    public record Event(boolean digging, boolean using, boolean dragging,
                        RightGesture.Result released, float dx, float dy) {}

    private static final class State {
        final Player player;
        final Material item;
        final Consumer<Event> receiver;
        final RightGesture right = new RightGesture();
        final DigHold<Block> left = new DigHold<>();
        RightGesture.Result released = RightGesture.Result.NONE;
        float dx, dy;
        int inactiveTicks;

        State(Player player, Material item, Consumer<Event> receiver) {
            this.player = player;
            this.item = Objects.requireNonNull(item);
            this.receiver = Objects.requireNonNull(receiver);
        }

        void move() {
            var motion = right.move(player.getYaw(), player.getPitch());
            dx += motion.dx();
            dy += motion.dy();
        }

        void sample(long tick) {
            if (player.hasActiveItem() && player.getActiveItemHand() == EquipmentSlot.HAND
                    && player.getActiveItem().getType() == item) {
                inactiveTicks = 0;
                right.press(System.nanoTime(), player.getYaw(), player.getPitch());
                move();
            } else if (right.active() && ++inactiveTicks >= 7) {
                // 持ち替えなどで使用終了を受け取れなかった場合にタップを誤発火させない。
                right.cancel();
            }
            var event = new Event(left.active(tick), right.active(), right.dragging(), released, dx, dy);
            released = RightGesture.Result.NONE;
            dx = dy = 0;
            receiver.accept(event);
        }
    }

    private final Plugin plugin;
    private final BukkitTask timer;
    private final int digMaxTicks;
    private final Map<UUID, State> observers = new HashMap<>();
    private long tick;

    /** 採掘の長押し期限は 5 秒（100 tick）。黒曜石など長いブロックはコンストラクタで延ばす。 */
    public GestureInput(Plugin plugin) {
        this(plugin, 100);
    }

    public GestureInput(Plugin plugin, int digMaxTicks) {
        if (digMaxTicks < 1) throw new IllegalArgumentException("digMaxTicks must be positive");
        this.plugin = plugin;
        this.digMaxTicks = digMaxTicks;
        var server = plugin.getServer();
        server.getPluginManager().registerEvents(this, plugin);
        timer = server.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** item は盾など、使用終了が通知されるアイテムを指定する。 */
    public boolean open(Player player, Material item, Consumer<Event> receiver) {
        if (timer.isCancelled() || !player.isOnline() || player.isDead() || isOpen(player)) return false;
        observers.put(player.getUniqueId(), new State(player, item, receiver));
        return true;
    }

    public boolean isOpen(Player player) { return observers.containsKey(player.getUniqueId()); }
    public void close(Player player) { observers.remove(player.getUniqueId()); }

    @Override public void close() {
        timer.cancel();
        HandlerList.unregisterAll(this);
        observers.clear();
    }

    private void tick() {
        tick++;
        for (var state : List.copyOf(observers.values())) {
            Player player = state.player;
            if (observers.get(player.getUniqueId()) != state) continue;
            try {
                if (!player.isOnline()) close(player);
                else state.sample(tick);
            } catch (RuntimeException failure) {
                close(player);
                plugin.getLogger().log(Level.SEVERE, "ジェスチャー処理に失敗しました", failure);
            }
        }
    }

    // 1 tick の間に押して離した場合も、押したときの角度を記録しておく。
    @EventHandler(priority = EventPriority.MONITOR)
    public void press(PlayerInteractEvent e) {
        var p = e.getPlayer();
        var s = observers.get(p.getUniqueId());
        if (s == null || e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick()
                || e.getMaterial() != s.item) return;
        s.inactiveTicks = 0;
        s.right.press(System.nanoTime(), p.getYaw(), p.getPitch());
    }

    @EventHandler
    public void release(PlayerStopUsingItemEvent e) {
        var p = e.getPlayer();
        var s = observers.get(p.getUniqueId());
        if (s == null || e.getItem().getType() != s.item || !s.right.active()) return;
        s.move();
        s.released = s.right.release(System.nanoTime());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void start(BlockDamageEvent e) {
        var s = observers.get(e.getPlayer().getUniqueId());
        if (s != null && !e.getInstaBreak()) s.left.start(e.getBlock(), tick, digMaxTicks);
    }

    @EventHandler
    public void abort(BlockDamageAbortEvent e) {
        var s = observers.get(e.getPlayer().getUniqueId());
        if (s != null) s.left.stop(e.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void finish(BlockBreakEvent e) {
        var s = observers.get(e.getPlayer().getUniqueId());
        if (s != null) s.left.stop(e.getBlock());
    }

    @EventHandler public void quit(PlayerQuitEvent e) { close(e.getPlayer()); }
    @EventHandler public void death(PlayerDeathEvent e) { close(e.getEntity()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) { close(e.getPlayer()); }
}
