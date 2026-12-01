package com.hbm.armor.rpa;
import com.hbm.satellite.SatelliteFrequency;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
public final class OrbitalAssemblyItem extends Item implements SatelliteFrequency {
 public OrbitalAssemblyItem(){super(new Properties().stacksTo(1));}
 @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flags){lines.add(Component.translatable("satchip.frequency").append(": "+getFreq(stack)).withStyle(ChatFormatting.AQUA));}
}
