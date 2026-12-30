package io.github.sparkexamples.mouse.paper;

import io.github.sparkexamples.mouse.core.ClickFilter;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPipeline;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;

/** カメラを分離すると、自分自身への操作が Bukkit イベントより先に拒否されることがある。 */
final class InboundClicks extends ChannelInboundHandlerAdapter {
    private static final String KEY = "spark_examples_mouse_input";
    private final ChannelPipeline pipeline;
    private final int playerId;
    private final ClickFilter clicks;
    private volatile boolean active = true;

    InboundClicks(ChannelPipeline pipeline, int playerId, ClickFilter clicks) {
        this.pipeline = pipeline;
        this.playerId = playerId;
        this.clicks = clicks;
        pipeline.channel().eventLoop().execute(() -> {
            if (!active || !pipeline.channel().isActive()) return;
            if (pipeline.get(KEY) != null) pipeline.replace(KEY, KEY, this);
            else pipeline.addBefore("packet_handler", KEY, this);
        });
    }

    @Override public void channelRead(ChannelHandlerContext ctx, Object packet) {
        // Netty スレッドでは Bukkit API を呼ばない。
        if (packet instanceof ServerboundInteractPacket hit) {
            if (active) {
                if (hit.isAttack()) clicks.attack();
                else clicks.use();
                return; // 他者や Mob にも操作を伝えない
            }
            if (hit.getEntityId() == playerId) return;
        }
        if (active) {
            if (packet instanceof ServerboundSwingPacket swing) {
                if (swing.getHand() == InteractionHand.MAIN_HAND) clicks.swing();
                return;
            }
            if (packet instanceof ServerboundUseItemPacket use && use.getHand() == InteractionHand.MAIN_HAND)
                clicks.use();
            if (packet instanceof ServerboundUseItemOnPacket use && use.getHand() == InteractionHand.MAIN_HAND)
                clicks.use();
            if (packet instanceof ServerboundPlayerActionPacket action) {
                switch (action.getAction()) {
                    case START_DESTROY_BLOCK -> clicks.attack();
                    case DROP_ITEM, DROP_ALL_ITEMS -> clicks.drop();
                    default -> { }
                }
            }
        }
        // ブロック等の予測を修正する応答は Paper に任せ、操作は Bukkit 側でキャンセル。
        ctx.fireChannelRead(packet);
    }

    void stop() {
        active = false;
        // 復帰中に届く自分宛てのクリックだけ少しの間捨てる。再表示したセッションは消さない。
        pipeline.channel().eventLoop().schedule(() -> {
            if (pipeline.get(KEY) == this) pipeline.remove(this);
        }, 500, TimeUnit.MILLISECONDS);
    }
}
