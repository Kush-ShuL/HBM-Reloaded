package com.hbm.machine.trackingradar;

import api.hbm.redstoneoverradio.IRORInteractive;
import com.hbm.bomb.nuclear.SatelliteBursts;
import com.hbm.energy.*;
import com.hbm.multiblock.MuffledMachine;
import com.hbm.registry.HbmSounds;
import com.hbm.satellite.SatelliteRayEvents;
import com.hbm.world.structure.templates.radio.RTTYSystem;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import com.hbm.item.battery.HbmBattery;
import com.hbm.multiblock.DummyableBlock;
import com.hbm.satellite.SatelliteSavedData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.*;

/** Upstream tracking radar multiblock, menu and client deployment animation. */
public final class TrackingRadarContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("hbm");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("hbm");
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "hbm");
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "hbm");
    public static final DeferredBlock<TrackingRadarBlock> BLOCK = BLOCKS.register("machine_tracking_radar", TrackingRadarBlock::new);
    public static final DeferredItem<BlockItem> ITEM = ITEMS.register("machine_tracking_radar", () -> new BlockItem(BLOCK.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadarEntity>> ENTITY = ENTITIES.register("tracking_radar", () -> BlockEntityType.Builder.of(RadarEntity::new, BLOCK.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<TrackingRadarMenu>> MENU = MENUS.register("tracking_radar",
            () -> new MenuType<>((IContainerFactory<TrackingRadarMenu>) TrackingRadarMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final class RadarEntity extends BaseContainerBlockEntity implements MuffledMachine, EnergyReceiver, SidedEnergyConnector,
            api.hbm.redstoneoverradio.IRORValueProvider, api.hbm.redstoneoverradio.IRORInteractive {
        public static final float SPEED=.25F, ACTIVE_ROT=-15F, ACTIVE_LIFT=-45F, INACTIVE_ROT=0F, INACTIVE_LIFT=-85F;
        public static final long CAPACITY=100_000_000;
        private final LinkedHashMap<BlockPos,PowerNode> nodes=new LinkedHashMap<>();
        private NonNullList<ItemStack> items=NonNullList.withSize(1,ItemStack.EMPTY);
        private long power;
        private int mode = -1;
        private boolean active, muffled;
        private int dataStream;
        private final BlockPos[] stations = new BlockPos[2];
        private final int[] signalTicks = new int[2];
        private double progress;
        private List<TrackingRadarMenu.Contact> contacts = List.of();
        private final List<int[]> knownSatellites = new ArrayList<>();
        public float rot=INACTIVE_ROT,prevRot=INACTIVE_ROT,lift=INACTIVE_LIFT,prevLift=INACTIVE_LIFT;
        public RadarEntity(BlockPos pos, BlockState state) { super(ENTITY.get(), pos, state); }
        public void serverTick(ServerLevel level){
            for(var pos:com.hbm.machine.refinery.RefineryBlockEntity.portPositions(worldPosition)){
                if(!level.hasChunkAt(pos)||!level.getBlockState(pos).is(BLOCK.get())||!DummyableBlock.isPort(level.getBlockState(pos))){
                    var node=nodes.remove(pos);
                    if(node!=null)HbmEnergy.nodespace(level).destroyNode(node);
                    continue;
                }
                var node=nodes.get(pos);
                if(node==null||node.isExpired()){
                    var sides=com.hbm.machine.refinery.RefineryBlockEntity.portSides(worldPosition,pos);
                    node=new PowerNode(pos).setConnections(java.util.Arrays.stream(sides)
                            .map(side->new NodeConnection(pos.relative(side),side)).toArray(NodeConnection[]::new));
                    HbmEnergy.nodespace(level).createNode(node);nodes.put(pos,node);
                }
                if(node.hasValidNet())node.addReceiver(this);
            }
            var stack=getItem(0);
            if(stack.getItem() instanceof com.hbm.item.battery.CreativeBatteryItem&&power<CAPACITY)setPower(CAPACITY);
            else if(stack.getItem() instanceof HbmBattery battery&&power<CAPACITY){
                long amount=Math.min(CAPACITY-power,Math.min(battery.getDischargeRate(stack),battery.getCharge(stack)));
                if(amount>0){battery.dischargeBattery(stack,amount);setPower(power+amount);}
            }
            tickTracking(level);
        }

        private void tickTracking(ServerLevel server) {
            boolean previous = active;
            active = mode >= 0 && power >= 1_000_000 && server.canSeeSky(worldPosition.above(10));
            if (active != previous) syncContacts();
            if (active) {
                setPower(power - 1_000_000);
                long time = server.getGameTime();
                if (time % 20 == 0) {
                    SatelliteRayEvents.reportEvent(server, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                            SatelliteRayEvents.RayEvent.INFO_RADIO, 300);
                    SatelliteBursts.reportEvent(server, 60, SatelliteBursts.BurstIntensity.MEDIUM, worldPosition.getX(), worldPosition.getZ());
                    if (mode > 0) dataStream = server.random.nextInt();
                }
                if (mode == 0 && signalTicks[0] > 0 && signalTicks[1] > 0 && stations[0] != null && stations[1] != null) {
                    double separation = Math.min(horizontalDistance(worldPosition, stations[0]),
                            Math.min(horizontalDistance(worldPosition, stations[1]), horizontalDistance(stations[0], stations[1])));
                    progress += Math.min(1000, separation) / 300000;
                    if (progress >= 1) {
                        progress -= 1;
                        discover(server);
                    }
                }
                if (!muffled && (time + worldPosition.getX() + worldPosition.getZ()) % 60 == 0) {
                    server.playSound(null, worldPosition, HbmSounds.get("block.sonarPing"), SoundSource.BLOCKS, 2, 1.25F);
                }
            }
            for (int i = 0; i < signalTicks.length; i++) if (signalTicks[i] > 0) signalTicks[i]--;
            if (!knownSatellites.isEmpty() && server.getGameTime() % 20 == 0) {
                var satellites = SatelliteSavedData.getData(server);
                if (knownSatellites.removeIf(entry -> !satellites.isFreqTaken(entry[0]))) syncContacts();
            }
        }
        private static double horizontalDistance(BlockPos a, BlockPos b) {
            return Math.hypot((double)a.getX() - b.getX(), (double)a.getZ() - b.getZ());
        }
        private void discover(ServerLevel server) {
            var satellites = SatelliteSavedData.getData(server).sats;
            if (satellites.isEmpty()) return;
            var entry = new ArrayList<>(satellites.entrySet()).get(server.random.nextInt(satellites.size()));
            var satellite = entry.getValue();
            if (!satellite.isTrackable() || knownSatellites.stream().anyMatch(s -> s[0] == entry.getKey())) return;
            knownSatellites.add(new int[]{entry.getKey(), satellite.posX, satellite.posY, satellite.posZ});
            syncContacts();
        }
        private void syncContacts() {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
        @Override public boolean isMuffled() { return muffled; }
        @Override public void setMuffled(boolean value) { muffled = value; setChanged(); }
        @Override public boolean isLoaded(){return !isRemoved()&&level!=null;}
        @Override public long getPower(){return power;}
        @Override public long getMaxPower(){return CAPACITY;}
        @Override public void setPower(long value){power=Math.clamp(value,0,CAPACITY);setChanged();}
        @Override public int getContainerSize(){return 1;}
        @Override protected NonNullList<ItemStack> getItems(){return items;}
        @Override protected void setItems(NonNullList<ItemStack> items){this.items=items;}
        @Override public boolean canPlaceItem(int slot,ItemStack stack){return slot==0&&stack.getItem() instanceof HbmBattery;}
        @Override protected Component getDefaultName(){return Component.translatable("block.hbm.machine_tracking_radar");}
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) {
            return new TrackingRadarMenu(id, inv, this);
        }
        @Override
        public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
            buffer.writeBlockPos(worldPosition);
        }
        List<TrackingRadarMenu.Contact> contacts() { return contacts; }
        int scaledProgress() { return (int)Math.round(progress * 10000); }
        int signal(int index) { return signalTicks[index]; }
        @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
            var tag = new CompoundTag();
            tag.putBoolean("active", active);
            var rows = new net.minecraft.nbt.ListTag();
            if (level instanceof ServerLevel server && !knownSatellites.isEmpty()) {
                var satellites = SatelliteSavedData.getData(server);
                for (int[] s : knownSatellites) {
                    var satellite = satellites.getSatFromFreq(s[0]);
                    if (satellite != null) rows.add(new net.minecraft.nbt.IntArrayTag(new int[]{satellite.getID(), s[1], s[2], s[3]}));
                }
            }
            tag.put("contacts", rows);
            return tag;
        }
        @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
        @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider lookup) {
            handleUpdateTag(packet.getTag(), lookup);
        }
        @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider lookup) {
            active = tag.getBoolean("active");
            var rows = tag.getList("contacts", net.minecraft.nbt.Tag.TAG_INT_ARRAY);
            var result = new ArrayList<TrackingRadarMenu.Contact>(rows.size());
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getIntArray(i);
                if (row.length == 4) result.add(new TrackingRadarMenu.Contact(row[0], row[1], row[2], row[3]));
            }
            contacts = List.copyOf(result);
        }
        int mode() { return mode; }
        boolean toggleMode(int selected) {
            if (selected < 0 || selected > 2) return false;
            mode = mode == selected ? -1 : selected;
            setChanged();
            return true;
        }
        @Override public String[] getFunctionInfo() {
            return new String[]{PREFIX_VALUE + (mode > 0 ? "datastream" : "detectioncount"),
                    PREFIX_FUNCTION + "sec!x:y:z:data", PREFIX_FUNCTION + "tert!x:y:z:data",
                    PREFIX_FUNCTION + "getdata!index:returnfreq", PREFIX_FUNCTION + "clear"};
        }
        @Override public String provideRORValue(String name) {
            if (mode > 0 && (PREFIX_VALUE + "datastream").equals(name)) {
                return (mode == 1 ? "sec!" : "tert!") + worldPosition.getX() + ":" + worldPosition.getY() + ":" + worldPosition.getZ() + ":" + dataStream;
            }
            return mode == 0 && (PREFIX_VALUE + "detectioncount").equals(name) ? Integer.toString(knownSatellites.size()) : null;
        }
        @Override public String runRORFunction(String name, String[] args) {
            if (!(level instanceof ServerLevel server)) return null;
            switch (name) {
                case PREFIX_FUNCTION + "sec", PREFIX_FUNCTION + "tert" -> {
                    if (args.length != 4 || mode != 0) return null;
                    int index = name.equals(PREFIX_FUNCTION + "sec") ? 0 : 1;
                    var pos = new BlockPos(IRORInteractive.parseInt(args[0]), IRORInteractive.parseInt(args[1]), IRORInteractive.parseInt(args[2]));
                    if (server.hasChunkAt(pos) && server.getBlockEntity(pos) instanceof RadarEntity radar && radar.active
                            && radar.mode == index + 1 && radar.dataStream == IRORInteractive.parseInt(args[3])) {
                        stations[index] = pos;
                        signalTicks[index] = 20;
                        setChanged();
                    }
                }
                case PREFIX_FUNCTION + "getdata" -> {
                    if (args.length != 2) return null;
                    int index = IRORInteractive.parseInt(args[0]) - 1;
                    if (index >= 0 && index < knownSatellites.size()) {
                        int[] s = knownSatellites.get(index);
                        RTTYSystem.broadcast(server, args[1], s[1] + "-" + s[2] + "-" + s[3]);
                    }
                }
                case PREFIX_FUNCTION + "clear" -> { knownSatellites.clear(); syncContacts(); }
            }
            return null;
        }
        @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){
            super.saveAdditional(tag,lookup);net.minecraft.world.ContainerHelper.saveAllItems(tag,items,lookup);tag.putLong("power",power);
            tag.putInt("mode", mode);
            tag.putDouble("progress", progress);
            tag.putBoolean("muffled", muffled);
            tag.putInt("dataStream", dataStream);
            for (int i = 0; i < 2; i++) {
                String key = i == 0 ? "lastSecondary" : "lastTertiary";
                tag.putInt(key + "Timer", signalTicks[i]);
                if (stations[i] != null) tag.putIntArray(key, new int[]{stations[i].getX(), stations[i].getY(), stations[i].getZ()});
            }
            tag.putInt("satCount", knownSatellites.size());
            for (int i = 0; i < knownSatellites.size(); i++) tag.putIntArray("s" + i, knownSatellites.get(i));
        }
        @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){
            super.loadAdditional(tag,lookup);items=NonNullList.withSize(1,ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(tag,items,lookup);power=Math.clamp(tag.getLong("power"),0,CAPACITY);
            progress = tag.getDouble("progress");
            muffled = tag.getBoolean("muffled");
            dataStream = tag.getInt("dataStream");
            for (int i = 0; i < 2; i++) {
                String key = i == 0 ? "lastSecondary" : "lastTertiary";
                signalTicks[i] = tag.getInt(key + "Timer");
                int[] coords = tag.getIntArray(key);
                stations[i] = coords.length == 3 ? new BlockPos(coords[0], coords[1], coords[2]) : null;
            }
            mode = tag.contains("mode") ? Math.clamp(tag.getInt("mode"), -1, 2) : -1;
            knownSatellites.clear();
            for (int i = 0; i < tag.getInt("satCount"); i++) {
                int[] entry = tag.getIntArray("s" + i);
                if (entry.length == 4) knownSatellites.add(entry);
            }
        }
        @Override public void setRemoved(){removeNodes();super.setRemoved();}
        @Override public void onChunkUnloaded(){removeNodes();super.onChunkUnloaded();}
        private void removeNodes(){
            if(level instanceof ServerLevel server)nodes.values().forEach(HbmEnergy.nodespace(server)::destroyNode);
            nodes.clear();
        }
        public void clientTick(){
            prevRot=rot;prevLift=lift;
            rot=net.minecraft.util.Mth.approach(rot,active ? ACTIVE_ROT : INACTIVE_ROT,SPEED);
            lift=net.minecraft.util.Mth.approach(lift,active ? ACTIVE_LIFT : INACTIVE_LIFT,SPEED);
        }
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); MENUS.register(bus); }
    public static List<ItemStack> creativeStacks(String tab) { return "missile".equals(tab) ? List.of(new ItemStack(ITEM.get())) : List.of(); }
    private TrackingRadarContent() { }
}
