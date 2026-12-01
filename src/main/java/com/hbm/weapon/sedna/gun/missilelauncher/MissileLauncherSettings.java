package com.hbm.weapon.sedna.gun.missilelauncher;
import java.util.function.Supplier;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
public final class MissileLauncherSettings {
    private static final ModConfigSpec.Builder BUILDER=new ModConfigSpec.Builder();
    private static final ModConfigSpec.DoubleValue VALUE=BUILDER.defineInRange(java.util.List.of("damage","missileLauncher"),50D,0D,(double)Float.MAX_VALUE);
    private static final ModConfigSpec.DoubleValue LASER_VALUE=BUILDER.defineInRange(java.util.List.of("damage","laser"),75D,0D,(double)Float.MAX_VALUE);
    public static final Supplier<Float> LASER_DAMAGE=()->LASER_VALUE.get().floatValue();
    public static final Supplier<Float> DAMAGE=()->VALUE.get().floatValue();
    private MissileLauncherSettings(){}
    public static void register(ModContainer container){container.registerConfig(ModConfig.Type.SERVER,BUILDER.build(),"hbm-sedna-missile-launcher.toml");}
}
