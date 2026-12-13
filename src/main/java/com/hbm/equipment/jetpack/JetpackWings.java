package com.hbm.equipment.jetpack;

import com.hbm.entity.projectile.EntityBulletBaseMK4;
import com.hbm.entity.projectile.EntityBulletBeamBase;
import com.hbm.equipment.jetpack.JetpackPartItem.Part;
import com.hbm.registry.HbmSounds;
import com.hbm.weapon.sedna.BulletConfig;
import com.hbm.weapon.sedna.gun.GunInventory;
import com.hbm.weapon.sedna.gun.GunStackData;
import com.hbm.weapon.sedna.gun.energy.EnergyBullets;
import com.hbm.weapon.sedna.gun.mags.IMagazine;
import com.hbm.weapon.sedna.gun.mags.MagazineBelt;
import com.hbm.weapon.sedna.gun.mags.MagazineFullReload;
import com.hbm.weapon.sedna.gun.missilelauncher.MissileLauncherBullets;
import com.hbm.weapon.sedna.gun.rifle.RifleBallistics;
import com.hbm.weapon.sedna.gun.stinger.ItemGunStinger;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public final class JetpackWings {
    private static final IMagazine<BulletConfig> LIGHT = new MagazineBelt().addConfigs(
            RifleBallistics.r556_sp, RifleBallistics.r556_fmj, RifleBallistics.r556_jhp, RifleBallistics.r556_ap);
    private static final IMagazine<BulletConfig> HEAVY = new MagazineBelt().addConfigs(
            RifleBallistics.bmg50_sp, RifleBallistics.bmg50_fmj, RifleBallistics.bmg50_jhp,
            RifleBallistics.bmg50_ap, RifleBallistics.bmg50_du, RifleBallistics.bmg50_he);
    private static final IMagazine<BulletConfig> LASER = new MagazineBelt().addConfigs(
            EnergyBullets.energy_las, EnergyBullets.energy_las_overcharge, EnergyBullets.energy_las_ir);
    private static final IMagazine<BulletConfig> ROCKETS = new MagazineFullReload(0, 24).addConfigs(MissileLauncherBullets.ROCKETS);

    public static IMagazine<BulletConfig> magazine(Part part) {
        return switch (part) {
            case WINGS_LMG -> LIGHT;
            case WINGS_HMG -> HEAVY;
            case WINGS_LASER -> LASER;
            case WINGS_ROCKET -> ROCKETS;
            case null, default -> null;
        };
    }

    static void reload(Player player, ItemStack pack) {
        if (ModularJetpackItem.getInstalledFlightModel(pack) != Part.WINGS_ROCKET) return;
        var inventory = new GunInventory(player);
        if (!ROCKETS.canReload(pack, inventory)) return;
        ROCKETS.reloadAction(pack, inventory);
        player.level().playSound(null, player.blockPosition(), HbmSounds.get("weapon.reload.insertcanister"),
                SoundSource.PLAYERS, 1, 1);
    }

    static void fire(Player player, ItemStack pack) {
        var part = ModularJetpackItem.getInstalledFlightModel(pack);
        var magazine = magazine(part);
        long now = player.level().getGameTime();
        if (magazine == null || GunStackData.data(pack).getLong("nextWingShot") > now) return;
        var inventory = new GunInventory(player);
        int available = magazine.getAmount(pack, inventory);
        if (available <= 0) return;
        var config = magazine.getType(pack, inventory);
        if (config == null) return;

        float yaw = player.getYRot();
        float pitch = 90 + ModularJetpackItem.flightTilt(player.getXRot(), yaw,
                player.getDeltaMovement(), player.getDeltaMovement().length());
        var offset = new Vec3(part == Part.WINGS_LASER ? 1 : 1.5, 0, 0).yRot(-(float)Math.toRadians(yaw));
        int used = 1;
        int cooldown;
        String sound;
        switch (part) {
            case WINGS_LMG -> {
                used = Math.min(2, available);
                launch(player, config, offset.scale(-1), yaw, pitch, 5, .01F, false);
                if (used == 2) launch(player, config, offset, yaw, pitch, 5, .01F, false);
                sound = "weapon.fire.jetpacklmg";
                cooldown = 10;
            }
            case WINGS_HMG -> {
                int fired = GunStackData.data(pack).getInt("shotsfired");
                launch(player, config, fired % 2 == 0 ? offset : offset.scale(-1), yaw, pitch, 15, .005F, false);
                GunStackData.update(pack, tag -> tag.putInt("shotsfired", fired + 1));
                sound = "weapon.fire.jetpackhmg";
                cooldown = 5;
            }
            case WINGS_LASER -> {
                for (int side : new int[]{-1, 1}) {
                    var beam = new EntityBulletBeamBase(player, config, 25);
                    beam.moveTo(player.getX() + side * offset.x, player.getY() + .75, player.getZ() + side * offset.z,
                            yaw - (float) player.getRandom().nextGaussian() * 1.5F,
                            -pitch - (float) player.getRandom().nextGaussian() * 1.5F);
                    beam.directionFromRotations();
                    beam.performHitscanExternal(250);
                    player.level().addFreshEntity(beam);
                }
                sound = "weapon.fire.laserpistol";
                cooldown = 3;
            }
            case WINGS_ROCKET -> {
                launch(player, config, available % 2 == 0 ? offset : offset.scale(-1), yaw, pitch, 30, 0, true);
                sound = "weapon.rocketflame";
                cooldown = 10;
            }
            default -> { return; }
        }
        magazine.useUpAmmo(pack, inventory, used);
        player.level().playSound(null, player.blockPosition(), HbmSounds.get(sound), SoundSource.PLAYERS,
                5, .9F + player.getRandom().nextFloat() * .2F);
        GunStackData.update(pack, tag -> tag.putLong("nextWingShot", now + cooldown));
    }

    private static void launch(Player player, BulletConfig config, Vec3 offset, float yaw, float pitch,
                               float damage, float spread, boolean homing) {
        var shot = new EntityBulletBaseMK4(player.level(), config, damage, spread,
                (float) Math.toRadians(yaw), (float) Math.toRadians(pitch));
        shot.setThrower(player);
        shot.setPos(player.getX() + offset.x, player.getY() + .75, player.getZ() + offset.z);
        if (homing) {
            shot.accel = 4;
            int target = ItemGunStinger.getLockonTarget(player, 150, 30);
            if (target != -1) shot.lockonTarget = player.level().getEntity(target);
        }
        player.level().addFreshEntity(shot);
    }

    private JetpackWings() {}
}
