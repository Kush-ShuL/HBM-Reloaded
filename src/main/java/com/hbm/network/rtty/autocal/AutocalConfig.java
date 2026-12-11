package com.hbm.network.rtty.autocal;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
/** Server-side radio and script settings. */
public final class AutocalConfig {
 public static final ModConfigSpec SPEC;public static final ModConfigSpec.ConfigValue<Integer> AUTOCAL_MAX_CLOCK,MAX_BUFFER_LENGTH,MAX_STACK_SIZE;public static final ModConfigSpec.BooleanValue ROR_ALLOW_PING;
 private static boolean registered;
 static{var builder=new ModConfigSpec.Builder();AUTOCAL_MAX_CLOCK=builder.define(java.util.List.of("execution","maxClock"),20);MAX_BUFFER_LENGTH=builder.define(java.util.List.of("memory","maxBufferLength"),256);MAX_STACK_SIZE=builder.define(java.util.List.of("memory","maxStackSize"),256);ROR_ALLOW_PING=builder.define("ROR_ALLOW_PING",true);SPEC=builder.build();}
 public static void register(){if(!registered){registered=true;ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.SERVER,SPEC,"hbm-autocal-server.toml");}}private AutocalConfig(){}
}
