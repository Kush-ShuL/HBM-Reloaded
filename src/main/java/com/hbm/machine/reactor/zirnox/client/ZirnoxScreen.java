package com.hbm.machine.reactor.zirnox.client;
import com.hbm.client.gui.LegacyContainerScreen;
import com.hbm.fluid.FluidTank;
import com.hbm.machine.reactor.zirnox.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
/** Reactor controls, coolant levels and rod status. */
public final class ZirnoxScreen extends LegacyContainerScreen<ZirnoxMenu> {
    private static final ResourceLocation UTILITY=ZirnoxRenderer.id("textures/gui/gui_utility.png");
    public ZirnoxScreen(ZirnoxMenu menu,Inventory inventory,Component title){super(menu,inventory,title,ZirnoxRenderer.id("textures/gui/reactors/gui_zirnox.png"),230,251);}
    private ZirnoxBlockEntity machine(){return minecraft!=null&&minecraft.level!=null&&minecraft.level.getBlockEntity(menu.position()) instanceof ZirnoxBlockEntity be?be:null;}
    @Override protected void renderLabels(GuiGraphics graphics,int x,int y){graphics.drawString(font,playerInventoryTitle,35,157,4210752,false);}
    @Override protected void renderBg(GuiGraphics graphics,float partial,int x,int y){super.renderBg(graphics,partial,x,y);var reactor=machine();if(reactor==null)return;drawTank(graphics,reactor.steam,56);drawTank(graphics,reactor.water,74);ZirnoxGauges.radial(graphics,leftPos+162,topPos+112,(double)reactor.carbonDioxide.getFill()/reactor.carbonDioxide.getMaxFill());ZirnoxGauges.radial(graphics,leftPos+198,topPos+14,(double)reactor.heat/100000);ZirnoxGauges.radial(graphics,leftPos+198,topPos+34,(double)reactor.pressure/100000);graphics.flush();if(reactor.isOn){for(int cx=0;cx<4;cx++)for(int cy=0;cy<4;cy++)drawLegacyRegion(graphics,9+36*cx,9+36*cy,230,16,18,18);for(int cx=0;cx<3;cx++)for(int cy=0;cy<3;cy++)drawLegacyRegion(graphics,27+36*cx,27+36*cy,230,16,18,18);drawLegacyRegion(graphics,156,6,230,34,18,18);drawLegacyRegion(graphics,157,26,230,0,16,16);}icon(graphics,36,8,0);icon(graphics,52,24,0);if(reactor.water.getFill()<=0)icon(graphics,68,8,16);if(reactor.carbonDioxide.getFill()<=4000)icon(graphics,84,8,16);}
    private void drawTank(GuiGraphics graphics, FluidTank tank, int y) {
        int width = tank.getFill() * 52 / tank.getMaxFill();
        int tint = tank.getTankType().getTint();
        graphics.setColor((tint>>16&255)/255F, (tint>>8&255)/255F, (tint&255)/255F, 1);
        for (int x = 0; x < width; x += 16)
            graphics.blit(tank.getTankType().getTexture(), leftPos+154+x, topPos+y, 0, 0, Math.min(16,width-x), 16, 16, 16);
        graphics.setColor(1,1,1,1);
    }
    private void icon(GuiGraphics graphics,int y,int u,int v){graphics.blit(UTILITY,leftPos-16,topPos+y,u,v,16,16);}
    @Override public void render(GuiGraphics graphics,int x,int y,float partial){super.render(graphics,x,y,partial);var reactor=machine();if(reactor==null)return;tank(graphics,reactor.steam,x,y,154,56,52,16);tank(graphics,reactor.carbonDioxide,x,y,153,103,18,18);tank(graphics,reactor.water,x,y,154,74,52,16);if(legacyInfoHovered(x,y,189,5,18,18))graphics.renderComponentTooltip(font,List.of(Component.translatable("gui.hbm.zirnox.temperature"),Component.literal("   "+Math.round(reactor.heat*.00001*780+20)+"°C")),x,y);if(legacyInfoHovered(x,y,189,25,18,18))graphics.renderComponentTooltip(font,List.of(Component.translatable("gui.hbm.zirnox.pressure"),Component.literal("   "+Math.round(reactor.pressure*.00001*30)+" bar")),x,y);info(graphics,x,y,36,"coolant");info(graphics,x,y,52,"pressure");if(reactor.water.getFill()<=0)info(graphics,x,y,68,"warning1");if(reactor.carbonDioxide.getFill()<4000)info(graphics,x,y,84,"warning2");}
    private void tank(GuiGraphics graphics,FluidTank tank,int x,int y,int left,int top,int width,int height){if(legacyInfoHovered(x,y,left,top,width,height))graphics.renderComponentTooltip(font,List.of(tank.getTankType().displayName(),Component.literal(tank.getFill()+" / "+tank.getMaxFill()+" mB")),x,y);}
    private void info(GuiGraphics graphics,int x,int y,int atY,String key){if(legacyInfoHovered(x,y,-16,atY,16,16))graphics.renderComponentTooltip(font,Arrays.stream(Component.translatable("desc.gui.zirnox."+key).getString().split("\\$")).<Component>map(Component::literal).toList(),x,y);}
    @Override public boolean mouseClicked(double x,double y,int button){boolean result=super.mouseClicked(x,y,button);boolean control=legacyInfoHovered(x,y,157,26,16,16),vent=legacyInfoHovered(x,y,189,103,36,36);if(control||vent){PacketDistributor.sendToServer(new ZirnoxControl(menu.containerId,control,vent));minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(ZirnoxRenderer.id("block.rbmk_az5_cover")),vent ? .5F : machine()!=null && machine().isOn ? .75F : 1F));return true;}return result;}
}
