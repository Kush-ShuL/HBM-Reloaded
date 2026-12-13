package com.hbm.client.jetpack;

import com.hbm.client.model.*;
import com.hbm.equipment.jetpack.JetpackPartItem.Part;
import com.hbm.equipment.jetpack.ModularJetpackItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

public final class ModularJetpackRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation MODEL = ResourceLocation.parse("hbm:models/armor/jetpack.obj");
    public ModularJetpackRenderer() { super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()); }
    public static void renderPack(ItemStack stack, float folded, boolean thrust, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mesh = LegacyObjModels.INSTANCE.get(Minecraft.getInstance().getResourceManager(), MODEL);
        part(mesh, "Base", "base", pose, buffers, light, overlay);
        var thruster=ModularJetpackItem.getInstalledThruster(stack);
        if(thruster!=null)renderPart(mesh,thruster,folded,pose,buffers,light,overlay);
        var tank=ModularJetpackItem.getInstalledTank(stack);
        if(tank!=null){
            renderPart(mesh,tank,folded,pose,buffers,light,overlay);
            if(ModularJetpackItem.isPartInstalled(stack,Part.EXTENSION_TANKS))renderPart(mesh,Part.EXTENSION_TANKS,folded,pose,buffers,light,overlay);
        }
        var flight=ModularJetpackItem.getInstalledFlightModel(stack);
        if(flight!=null)renderPart(mesh,flight,folded,pose,buffers,light,overlay);
        if (thrust) {
            var flame = buffers.getBuffer(RenderType.lightning());
            if (thruster == Part.THRUSTERS) {
                plume(pose, flame, -7,15,5,.75F,0xffffcc33);
                plume(pose, flame, 7,15,5,.75F,0xffffcc33);
            } else if (thruster == Part.THRUSTER_LARGE) plume(pose,flame,0,23,8,1.5F,0xff33ccff);
            if (flight == Part.STABILIZER && ModularJetpackItem.stabilizedMode(stack)) {
                plume(pose,flame,-9,14,9,.375F,0xffff6633);
                plume(pose,flame,9,14,9,.375F,0xffff6633);
            }
        }
    }
    private static void plume(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer out,
                              float x, float y, float z, float radius, int color) {
        var matrix = pose.last();
        float length = radius * (4 + java.util.concurrent.ThreadLocalRandom.current().nextFloat()*2);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI/4, next = (i+1) * Math.PI/4;
            out.addVertex(matrix,x+radius*(float)Math.cos(angle),y,z+radius*(float)Math.sin(angle)).setColor(color);
            out.addVertex(matrix,x+radius*(float)Math.cos(next),y,z+radius*(float)Math.sin(next)).setColor(color);
            out.addVertex(matrix,x,y+length,z).setColor(color & 0x00ffffff);
            out.addVertex(matrix,x,y+length,z).setColor(color & 0x00ffffff);
        }
    }
    private static void renderPart(WavefrontMesh mesh,Part installed,float folded,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        switch(installed){
            case TANK_COALGAS,TANK_KEROSENE,TANK_JETFUEL->part(mesh,"Tank","tank",pose,buffers,light,overlay);
            case EXTENSION_TANKS->part(mesh,"ExtensionTanks","tank",pose,buffers,light,overlay);
            case THRUSTERS->part(mesh,"Thrusters","thruster",pose,buffers,light,overlay);
            case THRUSTER_LARGE->part(mesh,"ThrusterLarge","thruster_large",pose,buffers,light,overlay);
            case STABILIZER->part(mesh,"Stabilizer","stabilizer",pose,buffers,light,overlay);
            case WINGS, WINGS_LMG, WINGS_HMG, WINGS_LASER, WINGS_ROCKET -> {
                for (int side : new int[]{-1, 1}) {
                    String suffix = side < 0 ? "Left" : "Right";
                    pose.pushPose();
                    pose.translate(side * folded * 12, 0, 0);
                    part(mesh, "Wing" + suffix, "wings", pose, buffers, light, overlay);
                    switch (installed) {
                        case WINGS_LMG -> part(mesh, "LMG" + suffix, "lmg", pose, buffers, light, overlay);
                        case WINGS_HMG -> part(mesh, "HMG" + suffix, "hmg", pose, buffers, light, overlay);
                        case WINGS_LASER -> part(mesh, "Laser" + suffix, "laser", pose, buffers, light, overlay);
                        case WINGS_ROCKET -> part(mesh, "Rocket" + suffix, "rocket", pose, buffers, light, overlay);
                        default -> {}
                    }
                    pose.popPose();
                }
            }
        }
    }
    private static void part(WavefrontMesh mesh, String group, String texture, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        LegacyObjRenderer.renderOnly(mesh, pose, buffers.getBuffer(RenderType.entityCutout(ResourceLocation.parse("hbm:textures/models/jetpack/jetpack_"+texture+".png"))), light, overlay, -1, LegacyObjRenderer.Convention.HFR, group);
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose(); LegacyItemTransforms.held(pose, context);
        if (stack.getItem() instanceof com.hbm.equipment.jetpack.JetpackPartItem item) {
            boolean gui = context == ItemDisplayContext.GUI;
            if (gui) {
                pose.translate(0,1,.5); pose.scale(1F/16,-1F/16,1F/16); pose.translate(8,10,0);
                pose.mulPose(Axis.XP.rotationDegrees(-30)); pose.mulPose(Axis.YP.rotationDegrees(45)); pose.scale(-1,-1,-1);
                pose.translate(5,13,0);
            } else {
                pose.translate(.5,.25,.5); pose.scale(.0625F,.0625F,.0625F); pose.translate(1,2,1);
            }
            pose.mulPose(Axis.XP.rotationDegrees(180));
            var mesh = LegacyObjModels.INSTANCE.get(Minecraft.getInstance().getResourceManager(),MODEL);
            switch (item.part) {
                case EXTENSION_TANKS -> { pose.translate(3,-2,0); pose.scale(.875F,.875F,.875F); part(mesh,"Tank","tank",pose,buffers,light,overlay); }
                case THRUSTERS -> pose.scale(.75F,.75F,.75F);
                case THRUSTER_LARGE -> { pose.translate(0,-.5,0); pose.scale(.625F,.625F,.625F); }
                case STABILIZER -> { pose.translate(1,-.5,0); pose.scale(.75F,.75F,.75F); }
                case WINGS -> { pose.translate(-1,2,0); pose.scale(.75F,.75F,.75F); }
                case WINGS_LMG, WINGS_HMG -> { pose.translate(-4.5,6,0); pose.scale(.625F,.625F,.625F); }
                case WINGS_LASER -> { pose.translate(-2.5,3,0); pose.scale(.75F,.75F,.75F); }
                case WINGS_ROCKET -> { pose.translate(-3,5,0); pose.scale(.6875F,.6875F,.6875F); }
                default -> {}
            }
            renderPart(mesh,item.part,1,pose,buffers,light,overlay);
            part(mesh,"Base","base",pose,buffers,light,overlay);
            pose.popPose();
            return;
        }
        if (context == ItemDisplayContext.GUI) {
            pose.translate(0, 1, .5); pose.scale(1F/16, -1F/16, 1F/16); pose.translate(8, 10, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-30)); pose.mulPose(Axis.YP.rotationDegrees(45)); pose.scale(-1, -1, -1);
            pose.scale(1.125F, 1.125F, 1.125F);
            pose.translate(3, -13, 0);
        } else {
            if (context == ItemDisplayContext.GROUND) { pose.translate(.5, 0, .5); pose.scale(1.5F, 1.5F, 1.5F); }
            else pose.translate(.5, .25, 0);
            pose.scale(.25F, .25F, .25F);
            if (context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) pose.mulPose(Axis.YP.rotationDegrees(90));
            pose.translate(0, -6, 1);
            pose.scale(.375F, .375F, .375F);
        }
        pose.mulPose(Axis.XP.rotationDegrees(180)); pose.translate(0, -24, 0); pose.scale(.5625F, .5625F, .5625F);
        renderPack(stack, 1, false, pose, buffers, light, overlay);
        pose.popPose();
    }
}
