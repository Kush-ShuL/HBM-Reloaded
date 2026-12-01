package com.hbm.world.structure.meteor.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundJigsawGeneratePacket;
import net.minecraft.network.protocol.game.ServerboundSetJigsawBlockPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerGamePacketListenerImpl.class, remap = false)
public abstract class JigsawAuthoringRangeMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetJigsawBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;canUseGameMasterBlocks()Z"), cancellable = true)
    private void hbm$checkJigsawEdit(ServerboundSetJigsawBlockPacket packet, CallbackInfo ci) {
        if (outOfRange(packet.getPos(), packet.getPool().getNamespace().equals("hbm"))) ci.cancel();
    }

    @Inject(method = "handleJigsawGenerate", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;canUseGameMasterBlocks()Z"), cancellable = true)
    private void hbm$checkJigsawGenerate(ServerboundJigsawGeneratePacket packet, CallbackInfo ci) {
        if (outOfRange(packet.getPos(), false)) ci.cancel();
    }

    @org.spongepowered.asm.mixin.Unique
    private boolean outOfRange(BlockPos pos, boolean hbmPool) {
        if (!player.canUseGameMasterBlocks()) return false;
        var level = player.serverLevel();
        if (!level.hasChunkAt(pos)) return true;
        if (player.distanceToSqr(pos.getCenter()) < 225) return false;
        return hbmPool || level.getBlockEntity(pos) instanceof JigsawBlockEntity jigsaw
                && jigsaw.getPool().location().getNamespace().equals("hbm");
    }
}
