package com.hbm.client.jetpack;

import com.hbm.equipment.jetpack.JetpackNetwork;
import com.hbm.equipment.jetpack.ModularJetpackItem;
import com.hbm.weapon.sedna.gun.Crosshair;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "hbm", value = Dist.CLIENT)
public final class ModularJetpackVisuals {
    private static final WeakHashMap<AbstractClientPlayer, Animation> ANIMATIONS = new WeakHashMap<>();
    private static final class Animation {
        float previous, extension;
        double previousSpeed, speed;
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        var pack = ModularJetpackItem.worn(player);
        if (pack.isEmpty()) { ANIMATIONS.remove(player); return; }
        var state = ANIMATIONS.computeIfAbsent(player, ignored -> new Animation());
        state.previous = state.extension;
        state.extension = Mth.approach(state.extension, JetpackNetwork.enabled(player) && ModularJetpackItem.gliderMode(pack) ? 1F : 0F, .2F);
        state.previousSpeed = state.speed;
        state.speed = player.isLocalPlayer() ? player.getDeltaMovement().length() : player.position().distanceTo(new net.minecraft.world.phys.Vec3(player.xo, player.yo, player.zo));
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof AbstractClientPlayer player) {
            ANIMATIONS.remove(player);
            JetpackNetwork.clearKeys(player);
        }
    }

    static float folded(AbstractClientPlayer player, float partial) {
        var state = ANIMATIONS.get(player);
        return state == null ? 1 : 1 - Mth.lerp(partial, state.previous, state.extension);
    }

    public static float tilt(AbstractClientPlayer player, float partial) {
        var state = ANIMATIONS.get(player);
        double speed = state == null ? player.getDeltaMovement().length() : Mth.lerp(partial, state.previousSpeed, state.speed);
        var motion = player.isLocalPlayer() ? player.getDeltaMovement() : player.position().subtract(player.xo, player.yo, player.zo);
        return ModularJetpackItem.flightTilt(player.getViewXRot(partial), player.getViewYRot(partial), motion, speed);
    }

    @SubscribeEvent public static void crosshair(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.options.hideGui || player.onGround() || player.getAbilities().flying ||
                !JetpackNetwork.enabled(player) || ModularJetpackItem.worn(player).isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var pose = event.getPoseStack();
        var offset = player.getEyePosition(partial).subtract(event.getCamera().getPosition());
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YN.rotationDegrees(player.getViewYRot(partial)));
        pose.mulPose(Axis.XN.rotationDegrees(90 + tilt(player, partial)));
        var type = RenderType.entityTranslucentEmissive(com.hbm.client.weapon.pepperbox.GunHudComponents.OVERLAY);
        var buffers = mc.renderBuffers().bufferSource();
        var vertices = buffers.getBuffer(type);
        var crs = Crosshair.L_BOX;
        for (int i = 0; i < 4; i++) {
            int x = i < 2 ? 1 : -1, y = i == 1 || i == 2 ? 1 : -1;
            float u = (crs.x + (x == 1 ? crs.size-1 : 1))/256F;
            float v = (crs.y + (y == 1 ? crs.size-1 : 1))/256F;
            vertices.addVertex(pose.last(),x,y,10).setColor(0xff00ff00).setUv(u,v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,-1);
        }
        pose.popPose();
        buffers.endBatch(type);
    }
    private ModularJetpackVisuals() {}
}
