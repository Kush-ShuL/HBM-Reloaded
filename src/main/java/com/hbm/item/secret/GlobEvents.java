package com.hbm.item.secret;

import com.hbm.hazard.HbmHazards;
import com.hbm.registry.HbmSounds;
import com.hbm.weapon.sedna.gun.ItemGunBaseNT;
import com.hbm.weapon.sedna.gun.missilelauncher.MissileLauncherContent;
import com.hbm.weapon.sedna.gun.pistols.PistolGuns;
import com.hbm.weapon.sedna.gun.rifle762.Rifle762Guns;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

@EventBusSubscriber(modid = "hbm")
public final class GlobEvents {
    @SubscribeEvent
    public static void detonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (var entity : event.getAffectedEntities()) {
            if (entity instanceof ItemEntity item && item.isAlive() && item.getItem().getItem() instanceof ItemGunBaseNT gun
                    && gun.quality == ItemGunBaseNT.WeaponQuality.LEGENDARY) {
                level.addFreshEntity(new ItemEntity(level, item.getX(), item.getY(), item.getZ(), FlatSecretContent.stack(5, 1)));
                item.discard();
            }
        }
    }

    @SubscribeEvent
    public static void pickup(ItemEntityPickupEvent.Pre event) {
        var item = event.getItemEntity();
        var player = event.getPlayer();
        if (!item.isAlive() || !item.getItem().is(FlatSecretContent.COMPONENTS.get(5).get()) || event.canPickup().isFalse()) return;
        if (!event.canPickup().isTrue() && (item.hasPickUpDelay() || item.getTarget() != null && !item.getTarget().equals(player.getUUID()))) return;
        var root = player.getPersistentData();
        var data = root.getCompound(Player.PERSISTED_NBT_TAG);
        long before = data.getLong("globsCollected"), after = before + item.getItem().getCount();
        data.putLong("globsCollected", after);
        root.put(Player.PERSISTED_NBT_TAG, data);
        if (before < 10 && after >= 10) {
            var reward = new ItemStack(switch (Identity.VALUE % 3) {
                case 0 -> PistolGuns.gun_henry_counter;
                case 2 -> Rifle762Guns.gun_minigun_hell;
                default -> MissileLauncherContent.LASER.get();
            });
            reward.set(HbmHazards.LEGACY_METADATA.get(), 666);
            if (!player.getInventory().add(reward)) player.drop(reward, false);
            player.inventoryMenu.broadcastChanges();
        }
        event.setCanPickup(TriState.FALSE);
        player.level().playSound(null, item.getX(), item.getY(), item.getZ(), HbmSounds.get("item.pinUnlock"), SoundSource.PLAYERS, 1F, 1F);
        item.discard();
    }

    private static final class Identity {
        static final int VALUE = load();
        private static int load() {
            var file = FMLPaths.CONFIGDIR.get().resolve("identity");
            try {
                if (Files.isRegularFile(file)) {
                    try {
                        int previous = Integer.parseInt(Files.readString(file).trim());
                        if (previous != -1) return Math.clamp(previous, 0, 65535);
                    } catch (NumberFormatException ignored) {
                        // Regenerate malformed legacy IDs.
                    }
                }
                int id = ThreadLocalRandom.current().nextInt(65536);
                Files.writeString(file, Integer.toString(id));
                return id;
            } catch (IOException e) {
                return 666;
            }
        }
    }
    private GlobEvents() {}
}
