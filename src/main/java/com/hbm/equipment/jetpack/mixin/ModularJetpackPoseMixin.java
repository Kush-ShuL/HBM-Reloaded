package com.hbm.equipment.jetpack.mixin;

import com.hbm.client.jetpack.ModularJetpackVisuals;
import com.hbm.equipment.jetpack.JetpackNetwork;
import com.hbm.equipment.jetpack.ModularJetpackItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class ModularJetpackPoseMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("HEAD"))
    private void hbm$tiltGlider(AbstractClientPlayer player, PoseStack pose, float age, float bodyYaw, float partial, float scale, CallbackInfo ci) {
        if (!JetpackNetwork.gliding(player) || player.onGround() || ModularJetpackItem.worn(player).isEmpty()) return;
        float yaw = player.getViewYRot(partial);
        pose.translate(0, -1, 0);
        pose.mulPose(Axis.YN.rotationDegrees(yaw));
        pose.mulPose(Axis.XN.rotationDegrees(ModularJetpackVisuals.tilt(player, partial)));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, 1, 0);
        player.walkAnimation.setSpeed(0);
    }
}
