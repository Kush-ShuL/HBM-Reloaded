package com.hbm.weapon.sedna.gun.missilelauncher;
import com.hbm.weapon.sedna.BulletConfig;
import com.hbm.weapon.sedna.gun.GunAmmo;
import com.hbm.entity.projectile.EntityBulletBeamBase;
import com.hbm.damage.DamageResistanceHandler.DamageClass;
import com.hbm.bomb.nuclear.NuclearPlasmaBlastEffects;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.EntityProcessorCrossSmooth;
import com.hbm.explosion.vanillant.standard.PlayerProcessorStandard;
import com.hbm.registry.HbmSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import com.hbm.weapon.sedna.gun.panzerschreck.PanzerschreckBullets;
/** XFactoryRocket.makeML is a plain clone. Reuse the true five shared warhead callbacks, not QD steering. */
public final class MissileLauncherBullets {
 public static final BulletConfig[] ROCKETS=initialize();
 public static final BulletConfig LASER = new BulletConfig("hbm:rocket_ml/laser")
     .setItem(new GunAmmo(() -> Items.REDSTONE, 1, 0)).setupDamageClass(DamageClass.SUBATOMIC)
     .setBeam().setSpread(0F).setLife(5).setRenderRotations(false).setDoesPenetrate(true)
     .setOnBeamImpact(MissileLauncherBullets::laserImpact).setCorrupted(true);

 private static void laserImpact(EntityBulletBeamBase beam, HitResult hit) {
  var pos = hit.getLocation();
  if (hit instanceof BlockHitResult block) pos = pos.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(.5));
  var level = beam.level();
  new ExplosionVNT(level, pos.x, pos.y, pos.z, 1F, beam.getThrower())
      .setEntityProcessor(new EntityProcessorCrossSmooth(1, beam.damage).setDamageClass(beam.config.dmgClass))
      .setPlayerProcessor(new PlayerProcessorStandard()).explode();
  level.playSound(null, pos.x, pos.y, pos.z, HbmSounds.get("entity.ufoBlast"), SoundSource.NEUTRAL, 5F, .6F + level.random.nextFloat() * .2F);
  float yaw = level.random.nextFloat() * 180F;
  for (int i = 0; i < 3; i++) NuclearPlasmaBlastEffects.send(level, pos.x, pos.y, pos.z, 1F, .25F, 0F, 2F, -60F + 60F*i, yaw, 100);
 }
 private MissileLauncherBullets(){}
 private static BulletConfig[] initialize(){
  var result=new BulletConfig[5];String[] names={"he","heat","demo","inc","phosphorus"};
  for(int i=0;i<result.length;i++){
   var source=PanzerschreckBullets.ROCKETS[i];
   result[i]=new BulletConfig("hbm:rocket_ml/"+names[i]).setLife(source.expires).setSelfDamageDelay(source.selfDamageDelay)
    .setVel(source.velocity).setGrav(source.gravity).setOnEntityHit(source.onEntityHit).setOnRicochet(source.onRicochet)
    .setOnUpdate(source.onUpdate).setItem(source.ammo).setDamage(source.damageMult).setOnImpact(source.onImpact);
  }
  return result;
 }
}
