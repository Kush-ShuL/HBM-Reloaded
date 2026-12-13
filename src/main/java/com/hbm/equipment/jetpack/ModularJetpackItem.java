package com.hbm.equipment.jetpack;

import com.hbm.armor.ArmorModItem;
import com.hbm.armor.ArmorModStorage;
import com.hbm.fluid.FillableItem;
import com.hbm.fluid.HbmFluidType;
import com.hbm.fluid.HbmFluids;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.hbm.equipment.jetpack.JetpackPartItem.Part;

/** Upstream modular tanks, thrusters and flight models, shared by worn and installed packs. */
public final class ModularJetpackItem extends ArmorModItem implements FillableItem {
    private static final String PARTS = "jetpack_parts";
    public ModularJetpackItem() { super(ArmorModStorage.CHEST, false, true, false, false); }
    @Override public EquipmentSlot getEquipmentSlot(ItemStack stack) { return EquipmentSlot.CHEST; }
    @Override public boolean canEquip(ItemStack stack, EquipmentSlot slot, LivingEntity entity) { return slot == EquipmentSlot.CHEST; }
    public static boolean isPartInstalled(ItemStack stack, Part part) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(PARTS).getBoolean(part.id());
    }
    public static void togglePart(ItemStack stack, Part part, boolean installed) {
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        var parts=data.getCompound(PARTS);parts.putBoolean(part.id(),installed);data.put(PARTS,parts);
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
        if (!mode(stack).supported(stack)) setMode(stack, Mode.TILT_CONTROLS);
    }
    public static Part getInstalledTank(ItemStack stack) {
        for(var part:new Part[]{Part.TANK_JETFUEL,Part.TANK_KEROSENE,Part.TANK_COALGAS})if(isPartInstalled(stack,part))return part;
        return null;
    }
    public static Part getInstalledFlightModel(ItemStack stack) {
        if(isPartInstalled(stack,Part.STABILIZER))return Part.STABILIZER;
        for (var part : Part.values()) if (part.wings() && isPartInstalled(stack, part)) return part;
        return null;
    }
    public static Part getInstalledThruster(ItemStack stack) {
        if(isPartInstalled(stack,Part.THRUSTER_LARGE))return Part.THRUSTER_LARGE;
        return isPartInstalled(stack,Part.THRUSTERS)?Part.THRUSTERS:null;
    }
    // Existing packs store whole mB. Keep the fractional remainder separately for variable throttle.
    public static int fuelMicros(ItemStack stack) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.getInt("fuel") * 1000 + data.getInt("fuelRemainder");
    }
    public static int getFuel(ItemStack stack) { return fuelMicros(stack) / 1000; }
    public static void setFuel(ItemStack stack, int fuel) { setFuelMicros(stack, fuel * 1000); }
    private static void setFuelMicros(ItemStack stack, int fuel) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
            data.putInt("fuel", fuel / 1000);
            data.putInt("fuelRemainder", fuel % 1000);
        });
    }
    public static int getMaxFuel(ItemStack stack) {
        var tank = getInstalledTank(stack);
        if (tank == null) return 0;
        return tank.tankSize + (isPartInstalled(stack, Part.EXTENSION_TANKS) ? Part.EXTENSION_TANKS.tankSize : 0);
    }
    private static final int THROTTLE_STEPS = 60;
    private static int throttleSteps(ItemStack stack) {
        int reduction = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("throttleReduction");
        return Math.clamp(THROTTLE_STEPS - reduction, 0, THROTTLE_STEPS);
    }
    public static double throttle(ItemStack stack) { return (double) throttleSteps(stack) / THROTTLE_STEPS; }
    static void adjustThrottle(ItemStack stack, int direction) {
        int before = throttleSteps(stack);
        int next = Math.clamp(before + direction, 0, THROTTLE_STEPS);
        if (next != before) CustomData.update(DataComponents.CUSTOM_DATA, stack,
                tag -> tag.putInt("throttleReduction", THROTTLE_STEPS - next));
    }
    public static int fuelCostMicros(ItemStack stack) {
        var thruster = getInstalledThruster(stack);
        if (thruster == null) return 0;
        int fullCost = thruster == Part.THRUSTER_LARGE ? 2500 : 500;
        return Math.ceilDiv(fullCost * throttleSteps(stack), THROTTLE_STEPS);
    }
    public static boolean canOperate(ItemStack stack) {
        int cost = fuelCostMicros(stack);
        return cost > 0 && getInstalledTank(stack) != null && fuelMicros(stack) >= cost;
    }
    @Override public boolean acceptsFluid(HbmFluidType type,ItemStack stack) {
        var tank = getInstalledTank(stack);
        return tank != null && type == HbmFluids.fromName(tank.tankType);
    }
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var tank = getInstalledTank(stack);
        if (tank != null) {
            lines.add(Component.translatable("tooltip.hbm.jetpack.fuel",
                    HbmFluids.fromName(tank.tankType).displayName(), getFuel(stack), getMaxFuel(stack))
                    .withStyle(ChatFormatting.AQUA));
            lines.add(Component.empty());
        }
        super.appendHoverText(stack, context, lines, flag);
    }
    @Override public Component installedDescription(ItemStack stack) {
        var name = stack.getHoverName().copy().withStyle(ChatFormatting.RED);
        var tank = getInstalledTank(stack);
        if (tank == null) return name;
        return name.append(" (").append(Component.translatable("tooltip.hbm.jetpack.fuel",
                HbmFluids.fromName(tank.tankType).displayName(), getFuel(stack), getMaxFuel(stack))).append(")");
    }
    @Override public int tryFill(HbmFluidType type,int amount,ItemStack stack) {
        if(!acceptsFluid(type,stack))return amount;
        int fuel = fuelMicros(stack);
        int space = getMaxFuel(stack) - Math.ceilDiv(fuel, 1000);
        int transferred = Math.clamp(amount, 0, Math.max(space, 0));
        if (transferred > 0) setFuelMicros(stack, fuel + transferred * 1000);
        return amount - transferred;
    }
    @Override public boolean providesFluid(HbmFluidType type,ItemStack stack) { return false; }
    @Override public int tryEmpty(HbmFluidType type,int amount,ItemStack stack) { return 0; }
    @Override public HbmFluidType getFirstFluidType(ItemStack stack) { return null; }
    @Override public int getFill(ItemStack stack) { return 0; }
    @Override public void inventoryTick(ItemStack stack,Level level,Entity entity,int slot,boolean selected) {
        if(entity instanceof Player player&&player.getItemBySlot(EquipmentSlot.CHEST)==stack)armorTick(player,stack);
    }
    @Override public void modUpdate(LivingEntity entity,ItemStack armor) {
        if(!(entity instanceof Player player))return;
        var stack=ArmorModStorage.pryMod(armor,ArmorModStorage.CHEST,player.level().registryAccess());
        if (stack.getItem() == this) {
            var before = stack.get(DataComponents.CUSTOM_DATA);
            armorTick(player, stack);
            if (!java.util.Objects.equals(before, stack.get(DataComponents.CUSTOM_DATA))) ArmorModStorage.applyMod(armor, stack, player.level().registryAccess());
        }
    }

    public enum Mode {
        TILT_CONTROLS, TILT_HOVER, STABILIZER_HOVER, STABILIZER, POWERED_GLIDER, GLIDE;
        public Component displayName() {
            return Component.translatable("jetpack.hbm." + name().toLowerCase(java.util.Locale.ROOT));
        }
        public boolean supported(ItemStack stack) {
            return switch (this) {
                case STABILIZER, STABILIZER_HOVER -> getInstalledFlightModel(stack) == Part.STABILIZER;
                case POWERED_GLIDER, GLIDE -> { var part = getInstalledFlightModel(stack); yield part != null && part.wings(); }
                default -> true;
            };
        }
    }
    public static Mode mode(ItemStack stack) {
        int id = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt("mode");
        return id >= 0 && id < Mode.values().length ? Mode.values()[id] : Mode.TILT_CONTROLS;
    }
    private static void setMode(ItemStack stack, Mode mode) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("mode", mode.ordinal()));
    }
    public static boolean stabilizedMode(ItemStack stack) {
        var current = mode(stack);
        return current == Mode.STABILIZER || current == Mode.STABILIZER_HOVER;
    }
    public static boolean gliderMode(ItemStack stack) {
        var current = mode(stack);
        return current == Mode.POWERED_GLIDER || current == Mode.GLIDE;
    }
    public static ItemStack worn(Player player) {
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof ModularJetpackItem) return chest;
        if (!ArmorModStorage.hasMods(chest)) return ItemStack.EMPTY;
        var pack = ArmorModStorage.pryMod(chest, ArmorModStorage.CHEST, player.level().registryAccess());
        return pack.getItem() instanceof ModularJetpackItem ? pack : ItemStack.EMPTY;
    }
    static void cycleMode(Player player) {
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean attached = !(chest.getItem() instanceof ModularJetpackItem);
        var pack = attached ? ArmorModStorage.pryMod(chest, ArmorModStorage.CHEST, player.level().registryAccess()) : chest;
        if (!(pack.getItem() instanceof ModularJetpackItem)) {
            player.displayClientMessage(Component.translatable("message.hbm.jetpack.missing").withStyle(ChatFormatting.RED), true);
            return;
        }
        var modes = Mode.values();
        int index = mode(pack).ordinal();
        do { index = (index + 1) % modes.length; } while (!modes[index].supported(pack));
        var next = modes[index];
        setMode(pack, next);
        if (attached) ArmorModStorage.applyMod(chest, pack, player.level().registryAccess());
    }
    public static void armorTick(Player player, ItemStack stack) {
        if (player.isPassenger() || !JetpackNetwork.enabled(player)) {
            JetpackNetwork.setFlying(player, false, false);
            return;
        }
        JetpackRuntime.resetFlight(player);
        if (!player.level().isClientSide) {
            int direction = JetpackNetwork.throttleDirection(player);
            if (direction != 0) adjustThrottle(stack, direction);
        }
        var mode = mode(stack);
        var velocity = player.getDeltaMovement();
        boolean hover = mode == Mode.STABILIZER_HOVER || mode == Mode.TILT_HOVER;
        boolean wings = mode == Mode.POWERED_GLIDER || mode == Mode.GLIDE;
        boolean powered = JetpackNetwork.jump(player);
        boolean hasFuel = canOperate(stack);
        boolean thrust = switch (mode) {
            case TILT_HOVER, STABILIZER_HOVER -> hasFuel && !player.onGround();
            case STABILIZER -> hasFuel && powered;
            case TILT_CONTROLS, POWERED_GLIDER -> hasFuel && powered;
            case GLIDE -> false;
        };
        boolean gliding = wings && !player.onGround() && !player.getAbilities().flying;
        JetpackNetwork.setFlying(player, gliding, thrust);
        if (!player.level().isClientSide) {
            if (gliding && JetpackNetwork.firing(player)) JetpackWings.fire(player, stack);
            if (player.onGround() && JetpackNetwork.reloading(player)) JetpackWings.reload(player, stack);
        }
        if (thrust) {
            var thruster = getInstalledThruster(stack);
            var tank = getInstalledTank(stack);
            double speed = thruster.velocity * tank.velocity * throttle(stack);
            float pitch = player.getXRot();
            if (mode == Mode.TILT_HOVER) pitch = Math.clamp(pitch, -10F, 10F);
            var direction = mode == Mode.STABILIZER || mode == Mode.STABILIZER_HOVER ? new Vec3(0, 1, 0)
                    : heading(player, pitch + (wings ? 90 : 0));
            velocity = velocity.add(direction.x * speed, powered ? direction.y * speed : 0, direction.z * speed);
            if (hover && (!player.isShiftKeyDown() || velocity.y < -.3)) {
                double y = velocity.y;
                y = y < -1 ? y + .2 : y < -.1 ? y + .1 : Math.max(0, y);
                velocity = new Vec3(velocity.x, y, velocity.z);
                if (y == 0) {
                    var input = new Vec3(player.xxa, 0, player.zza).yRot((float)Math.toRadians(-player.getYRot()));
                    velocity = velocity.add(input.scale(.05));
                }
            }
            if (!player.level().isClientSide) setFuelMicros(stack, fuelMicros(stack) - fuelCostMicros(stack));
        }
        if (gliding) {
            var direction = player.getLookAngle();
            double speed = velocity.length(), glide = Math.clamp((speed - .2) / 2, 0, 1);
            velocity = velocity.scale(1 - glide).add(direction.scale(speed * glide));
            velocity = velocity.multiply(1 / .95, 1 / (.95 + Math.max(direction.y, 0) * .15), 1 / .95);
        }
        player.setDeltaMovement(velocity);
        if (velocity.y > -.2) player.fallDistance = 0;
    }

    public static float flightTilt(float pitch, float yaw, Vec3 movement, double speed) {
        if (movement.lengthSqr() < 1.0E-10 || speed <= 0) return 0;
        var heading = Vec3.directionFromRotation(pitch, yaw);
        double alignment = Math.clamp(heading.dot(movement.normalize()), -1, 1);
        double limit = Math.toDegrees(Math.acos(alignment)) * 3 / 128;
        double factor = limit < .01 ? 1 : Math.clamp(speed, .01, limit) / limit;
        return (float) ((-pitch - 90) * factor);
    }
    private static Vec3 heading(Player player, float pitch) {
        return Vec3.directionFromRotation(pitch - 90, player.getYRot());
    }
}
