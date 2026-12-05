package com.gtlmodular.network;

import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gtlmodular.common.compat.structuretier.IStructureTierMachine;
import com.gtlmodular.common.compat.structuretier.StructureTierTrait;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 哦鲸鲸终端「结构升级」面板的操作包：升级 / 降级。
 *
 * <p>客户端只发<b>坐标 + 动作</b>；手持物、距离、目标是否结构分级机器、等级是否合法
 * 全部在服务端重新校验，客户端伪造包不能远程操作任意机器。
 *
 * <p>升级本身是「结构即状态」：解锁后机器改用完整图案判定，玩家把扩展段搭齐即自动升到二级，
 * 没有单独的「激活」动作。
 */
public record StructureUpgradeActionPacket(BlockPos pos, Action action) {

    public enum Action {
        /** 解锁下一级：直接升级立即通过，提交材料的从背包扣（付不清则部分付款）。 */
        UPGRADE,
        /** 选回 1 级：降级，已付材料不退还。 */
        DOWNGRADE
    }

    /** 与终端扫描/探测一致：超过 8 格忽略。 */
    private static final double MAX_DISTANCE_SQR = 64.0;

    public StructureUpgradeActionPacket(FriendlyByteBuf buf) {
        this(buf.readBlockPos(), buf.readEnum(Action.class));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeBlockPos(pos);
        buf.writeEnum(action);
    }

    public static void handle(StructureUpgradeActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        ServerPlayer player = context.getSender();
        if (player == null) {
            context.setPacketHandled(true);
            return;
        }
        context.enqueueWork(() -> apply(packet, player));
        context.setPacketHandled(true);
    }

    private static void apply(StructureUpgradeActionPacket packet, ServerPlayer player) {
        if (!player.level().isLoaded(packet.pos())) return;
        if (player.position().distanceToSqr(Vec3.atCenterOf(packet.pos())) > MAX_DISTANCE_SQR) return;
        // 目标必须是接了结构分级的机器；不是就直接忽略，不给客户端任何反馈信道。
        if (!(MetaMachine.getMachine(player.level(), packet.pos()) instanceof IStructureTierMachine machine)) {
            return;
        }
        StructureTierTrait trait = machine.getStructureTierTrait();
        if (trait == null) return;

        StructureTierTrait.Result result = switch (packet.action()) {
            case UPGRADE -> trait.upgrade(player);
            case DOWNGRADE -> trait.downgrade();
        };

        if (!result.ok()) {
            player.displayClientMessage(
                    Component.literal("§e[哦鲸鲸终端] " + result.message()), false);
            return;
        }

        // 升级 / 降级只改等级：按要求只做控制器周围 26 格的轻量校验，
        // 不重判整张结构（那会把已成形的机器踢成失形，巨型结构还会卡服务端）。
        if (!trait.verifySurroundings()) {
            player.displayClientMessage(Component.literal(
                    "§e[哦鲸鲸终端] " + result.message() + "，但控制器周围 26 格有缺口，请先修复"), false);
            return;
        }
        player.displayClientMessage(
                Component.literal("§a[哦鲸鲸终端] " + result.message()), false);
    }
}
