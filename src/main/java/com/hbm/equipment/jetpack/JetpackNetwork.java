package com.hbm.equipment.jetpack;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Original enableBackpack persistent flag / two source key edges, no client-supplied motion/fuel. */
public final class JetpackNetwork {
    // Entity equality compares numeric ids, shared by the integrated server and its client.
    // Keep each actual player's input separate; lifecycle hooks release these strong keys.
    private static final Map<Player, Keys> KEYS = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final class Keys {
        volatile boolean jump, toggle, fire, reload, gliding, thrust;
        volatile int throttleDirection;
    }
    private static Keys keys(Player player) { synchronized (KEYS) { return KEYS.computeIfAbsent(player, ignored -> new Keys()); } }
    public static Consumer<State> CLIENT_STATE = state -> { };
    public static BiConsumer<Integer, Integer> CLIENT_EXHAUST = (player, mode) -> { };
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath("hbm", name); }
    public record Controls(boolean jump, boolean toggle) implements CustomPacketPayload {
        public static final Type<Controls> TYPE = new Type<>(id("source_jetpack_controls"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Controls> CODEC = StreamCodec.of((out, value) -> {
            out.writeBoolean(value.jump()); out.writeBoolean(value.toggle());
        }, in -> new Controls(in.readBoolean(), in.readBoolean()));
        @Override public Type<Controls> type() { return TYPE; }
    }
    public record WingTrigger(boolean held, boolean reload, boolean up, boolean down) implements CustomPacketPayload {
        public static final Type<WingTrigger> TYPE = new Type<>(id("modular_jetpack_controls"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WingTrigger> CODEC =
                StreamCodec.of((out, value) -> {
                    out.writeBoolean(value.held());
                    out.writeBoolean(value.reload());
                    out.writeBoolean(value.up());
                    out.writeBoolean(value.down());
                }, in -> new WingTrigger(in.readBoolean(), in.readBoolean(), in.readBoolean(), in.readBoolean()));
        @Override public Type<WingTrigger> type() { return TYPE; }
    }
    public record Enabled(int playerId, boolean enabled) implements CustomPacketPayload {
        public static final Type<Enabled> TYPE = new Type<>(id("tracked_jetpack_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Enabled> CODEC = StreamCodec.of((out, value) -> {
            out.writeVarInt(value.playerId()); out.writeBoolean(value.enabled());
        }, in -> new Enabled(in.readVarInt(), in.readBoolean()));
        @Override public Type<Enabled> type() { return TYPE; }
    }
    public record Flight(int playerId, boolean gliding, boolean thrust) implements CustomPacketPayload {
        public static final Type<Flight> TYPE = new Type<>(id("modular_jetpack_flight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Flight> CODEC = StreamCodec.of((out, value) -> {
            out.writeVarInt(value.playerId()); out.writeBoolean(value.gliding()); out.writeBoolean(value.thrust());
        }, in -> new Flight(in.readVarInt(), in.readBoolean(), in.readBoolean()));
        @Override public Type<Flight> type() { return TYPE; }
    }
    public static boolean firing(Player player) { var keys = KEYS.get(player); return keys != null && keys.fire; }
    static boolean reloading(Player player) { var keys = KEYS.get(player); return keys != null && keys.reload; }
    static int throttleDirection(Player player) { var keys = KEYS.get(player); return keys == null ? 0 : keys.throttleDirection; }
    public static boolean gliding(Player player) { var keys = KEYS.get(player); return keys != null && keys.gliding; }
    public static boolean thrust(Player player) { var keys = KEYS.get(player); return keys != null && keys.thrust; }
    static void setFlying(Player player, boolean gliding, boolean thrust) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        var keys = keys(player);
        if (keys.gliding == gliding && keys.thrust == thrust) return;
        keys.gliding = gliding;
        keys.thrust = thrust;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(serverPlayer, new Flight(player.getId(),gliding,thrust));
    }
    private static void equipmentChanged(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getSlot() == net.minecraft.world.entity.EquipmentSlot.CHEST && event.getEntity() instanceof ServerPlayer player
                && ModularJetpackItem.worn(player).isEmpty()) setFlying(player, false, false);
    }
    private static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof Player target) {
            PacketDistributor.sendToPlayer(observer, new Flight(target.getId(),gliding(target),thrust(target)));
            PacketDistributor.sendToPlayer(observer, new Enabled(target.getId(), enabled(target)));
        }
    }
    public record Cycle() implements CustomPacketPayload {
        public static final Type<Cycle> TYPE = new Type<>(id("cycle_modular_jetpack"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cycle> CODEC = StreamCodec.unit(new Cycle());
        @Override public Type<Cycle> type() { return TYPE; }
    }
    public record State(boolean enabled, boolean inform) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(id("source_jetpack_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of((out, value) -> {
            out.writeBoolean(value.enabled()); out.writeBoolean(value.inform());
        }, in -> new State(in.readBoolean(), in.readBoolean()));
        @Override public Type<State> type() { return TYPE; }
    }
    public record Exhaust(int player, int mode) implements CustomPacketPayload {
        public static final Type<Exhaust> TYPE = new Type<>(id("source_jetpack_exhaust"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Exhaust> CODEC = StreamCodec.of((out, value) -> {
            out.writeInt(value.player()); out.writeByte(value.mode());
        }, in -> new Exhaust(in.readInt(), in.readUnsignedByte()));
        @Override public Type<Exhaust> type() { return TYPE; }
    }
    public static boolean enabled(Player player) { return !player.getPersistentData().contains("enableBackpack") || player.getPersistentData().getBoolean("enableBackpack"); }
    public static boolean jump(Player player) { var keys = KEYS.get(player); return keys != null && keys.jump; }
    public static void localKeys(Player player, boolean jump, boolean toggle) { var keys = keys(player); keys.jump = jump; keys.toggle = toggle; }
    public static void clearKeys(Player player) { KEYS.remove(player); }
    public static void exhaust(ServerPlayer player, int mode) {
        PacketDistributor.sendToPlayersNear(player.serverLevel(), null, player.getX(), player.getY(), player.getZ(), 100, new Exhaust(player.getId(), mode));
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent event) { if (event.getEntity() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new State(enabled(player), false)); }
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) { if (event.getEntity() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new State(enabled(player), false)); }
    public static void clonePlayer(PlayerEvent.Clone event) {
        clearKeys(event.getOriginal()); clearKeys(event.getEntity());
        event.getEntity().getPersistentData().putBoolean("enableBackpack", enabled(event.getOriginal()));
    }
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        // A held toggle is not a new press when crossing a dimension boundary.
        keys(event.getEntity()).jump = false;
        keys(event.getEntity()).fire = false;
        keys(event.getEntity()).reload = false;
        keys(event.getEntity()).throttleDirection = 0;
        if (event.getEntity() instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new State(enabled(player), false));
    }
    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) { clearKeys(event.getEntity()); }
    private static void stopped(ServerStoppedEvent event) {
        synchronized (KEYS) { KEYS.keySet().removeIf(player -> player instanceof ServerPlayer serverPlayer && serverPlayer.getServer() == event.getServer()); }
    }
    public static void register(IEventBus bus) {
        bus.addListener(JetpackNetwork::payloads);
        NeoForge.EVENT_BUS.addListener(JetpackNetwork::logout);
        NeoForge.EVENT_BUS.addListener(JetpackNetwork::stopped);
        NeoForge.EVENT_BUS.addListener(JetpackNetwork::tracking);
        NeoForge.EVENT_BUS.addListener(JetpackNetwork::equipmentChanged);
    }
    private static void payloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(WingTrigger.TYPE, WingTrigger.CODEC, (packet, context) ->
                context.enqueueWork(() -> {
                    var keys = keys(context.player());
                    keys.fire = packet.held();
                    keys.reload = packet.reload();
                    keys.throttleDirection = Boolean.compare(packet.up(), packet.down());
                }));
        registrar.playToClient(Enabled.TYPE, Enabled.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player().level().getEntity(packet.playerId()) instanceof Player target)
                target.getPersistentData().putBoolean("enableBackpack", packet.enabled());
        }));
        registrar.playToClient(Flight.TYPE, Flight.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player().level().getEntity(packet.playerId()) instanceof Player target) {
                var keys = keys(target);
                keys.gliding = packet.gliding();
                keys.thrust = packet.thrust();
            }
        }));
        registrar.playToServer(Cycle.TYPE, Cycle.CODEC, (packet, context) ->
                context.enqueueWork(() -> ModularJetpackItem.cycleMode(context.player())));
        registrar.playToServer(Controls.TYPE, Controls.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            var keys = keys(player);
            if (packet.toggle() && !keys.toggle) {
                boolean enabled = !enabled(player); player.getPersistentData().putBoolean("enableBackpack", enabled);
                PacketDistributor.sendToPlayer(player, new State(enabled, true));
                PacketDistributor.sendToPlayersTrackingEntity(player, new Enabled(player.getId(), enabled));
            }
            keys.jump = packet.jump(); keys.toggle = packet.toggle();
        }));
        registrar.playToClient(State.TYPE, State.CODEC, (packet, context) -> context.enqueueWork(() -> CLIENT_STATE.accept(packet)));
        registrar.playToClient(Exhaust.TYPE, Exhaust.CODEC, (packet, context) -> context.enqueueWork(() -> CLIENT_EXHAUST.accept(packet.player(), packet.mode())));
    }
    private JetpackNetwork() { }
}
