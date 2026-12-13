package com.hbm.client.jetpack;

import com.hbm.client.config.ClientEffectsConfig;
import com.hbm.equipment.jetpack.JetpackNetwork;
import com.hbm.equipment.jetpack.JetpackWings;
import com.hbm.equipment.jetpack.ModularJetpackItem;
import com.hbm.fluid.HbmFluids;
import com.hbm.item.fluid.FluidItemContent;
import com.hbm.weapon.sedna.gun.GunInventory;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = "hbm", value = Dist.CLIENT)
public final class ModularJetpackHud {
    private static final int LABEL = 0xffb0b0b0;
    private static final int GREEN = 0xff00ff00, RED = 0xffff0000, YELLOW = 0xffffff00;

    @SubscribeEvent
    public static void render(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.HOTBAR.equals(event.getName())) return;
        var mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        var pack = ModularJetpackItem.worn(mc.player);
        if (!pack.isEmpty()) draw(event.getGuiGraphics(), mc.player, pack);
    }

    private static String key(KeyMapping mapping) {
        return "[" + mapping.getTranslatedKeyMessage().getString() + "]";
    }

    static void draw(GuiGraphics gui, Player player, ItemStack pack) {
        var font = Minecraft.getInstance().font;
        var tank = ModularJetpackItem.getInstalledTank(pack);
        var magazine = JetpackWings.magazine(ModularJetpackItem.getInstalledFlightModel(pack));
        var modes = new ArrayList<ModularJetpackItem.Mode>();
        var current = ModularJetpackItem.mode(pack);
        String toggle = key(JetpackClient.TOGGLE);
        String down = key(JetpackClient.THROTTLE_DOWN), up = key(JetpackClient.THROTTLE_UP);
        String cycle = key(JetpackClient.CYCLE);
        boolean enabled = JetpackNetwork.enabled(player);
        var status = Component.translatable(enabled ? "message.hbm.jetpack.on" : "message.hbm.jetpack.off");
        var title = Component.translatable("hud.hbm.jetpack.modes");
        var speedLabel = Component.translatable("hud.hbm.jetpack.speed");
        double speed = player.position().distanceTo(new Vec3(player.xo, player.yo, player.zo)) * 20;
        String velocity = String.format(Locale.ROOT, "%.2f m/s", speed);
        int width = Math.max(120, 12 + Math.max(font.width(toggle) + font.width(status), font.width(cycle) + font.width(title)));
        width = Math.max(width, 56 + font.width(down) + font.width(up));
        width = Math.max(width, 12 + font.width(speedLabel) + font.width(velocity));
        for (var mode : ModularJetpackItem.Mode.values()) {
            if (!mode.supported(pack)) continue;
            modes.add(mode);
            width = Math.max(width, font.width(mode.displayName()) + 10);
        }
        int height = 50 + modes.size() * 10 + (tank == null ? 0 : 20) + (magazine == null ? 0 : 20);
        float scale = ClientEffectsConfig.JETPACK_SCALE.get().floatValue();
        int x = ClientEffectsConfig.JETPACK_X.get(), y = ClientEffectsConfig.JETPACK_Y.get();
        if (ClientEffectsConfig.JETPACK_RIGHT.get()) x = (int) (gui.guiWidth() / scale) - width - x;
        if (ClientEffectsConfig.JETPACK_BOTTOM.get()) y = (int) (gui.guiHeight() / scale) - height - y;
        gui.pose().pushPose();
        gui.pose().scale(scale, scale, 1);
        gui.pose().translate(x, y, 0);
        gui.fill(0, 0, width, height, 0xff404040);
        gui.renderOutline(1, 1, width-2, height-2, 0xff000000);
        gui.drawString(font, toggle, 4, 4, LABEL);
        gui.drawString(font, status, 8 + font.width(toggle), 4, enabled ? GREEN : RED);
        gui.drawString(font, down, 4, 14, LABEL);
        int bar = 8 + font.width(down);
        gui.fill(bar, 14, bar + 40, 21, 0xff000000);
        gui.fill(bar, 14, bar + (int) Math.round(ModularJetpackItem.throttle(pack) * 40), 21, 0xffffffff);
        gui.drawString(font, up, bar + 44, 14, LABEL);
        gui.drawString(font, speedLabel, 4, 24, LABEL);
        gui.drawString(font, velocity, width - 4 - font.width(velocity), 24, 0xffffffff);
        int row = 36;
        gui.fill(1, row - 2, width - 1, row - 1, 0xff000000);
        if (magazine != null) {
            gui.renderItem(magazine.getIconForHUD(pack, player), 4, row);
            int amount = magazine.getAmount(pack, new GunInventory(player));
            gui.drawString(font, magazine.reportAmmoStateForHUD(pack, player), 26, row + 4, amount > 0 ? 0xffffffff : RED);
            row += 20;
            gui.fill(1, row - 3, width - 1, row - 2, 0xff000000);
        }
        if (tank != null) {
            gui.renderItem(FluidItemContent.stack(FluidItemContent.CANISTER.get(), HbmFluids.fromName(tank.tankType)), 4, row - 1);
            int percent = (int) Math.round(ModularJetpackItem.fuelMicros(pack) / (10D * ModularJetpackItem.getMaxFuel(pack)));
            gui.drawString(font, percent + "%", 26, row + 4, percent > 25 ? GREEN : percent > 10 ? YELLOW : RED);
            row += 20;
            gui.fill(1, row - 3, width - 1, row - 2, 0xff000000);
        }
        gui.drawString(font, cycle, 4, row, LABEL);
        gui.drawString(font, title, 8 + font.width(cycle), row, 0xffff8000);
        for (var mode : modes) {
            row += 10;
            gui.drawString(font, mode.displayName(), 4, row, mode == current ? YELLOW : 0xffffffff);
        }
        gui.pose().popPose();
    }

    private ModularJetpackHud() {}
}
