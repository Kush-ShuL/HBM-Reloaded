package com.hbm.block.dungeonspawner;

import com.hbm.block.skeletonholder.SkeletonHolderEntity;
import com.hbm.entity.mob.undead.UndeadSoldierContent;
import com.hbm.hazard.HbmHazards;
import com.hbm.item.secret.FlatSecretContent;
import com.hbm.machine.pedestal.PedestalBlockEntity;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.ExplosionEffectWeapon;
import com.hbm.machine.pedestal.PedestalContent;
import com.hbm.registry.HbmContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class DungeonSpawnerEntity extends BlockEntity {
    public enum SpawnerType { SPIRE, ALTAR }
    public int phase=0,timer=0;
    public SpawnerType type=SpawnerType.SPIRE;
    public DungeonSpawnerEntity(BlockPos pos,BlockState state){super(DungeonSpawnerContent.ENTITY.get(),pos,state);}

    public void tickServer() {
        if (!(level instanceof ServerLevel server)) return;
        int previous = phase;
        if (type == SpawnerType.ALTAR) {
            tickAltar(server);
        } else {
            tickSpire(server);
        }
        if (phase != previous) {
            timer = 0;
            setChanged();
        } else {
            timer++;
        }
    }

    private void tickAltar(ServerLevel server) {
        var pedestal = server.getBlockEntity(worldPosition.above()) instanceof PedestalBlockEntity p ? p : null;
        if (phase == 1 && pedestal != null) {
            pedestal.setItem(FlatSecretContent.stack(server.random.nextBoolean() ? 4 : 3, 1));
            phase++;
        } else if (phase == 3) {
            if (pedestal != null) {
                pedestal.setItem(ItemStack.EMPTY);
                var center = worldPosition.above(2).getCenter();
                new ExplosionVNT(server, center.x, center.y, center.z, 3F)
                        .setSFX(new ExplosionEffectWeapon(5, 1F, 0.5F)).explode();
                summonRing(server, 5);
            }
            server.setBlock(worldPosition, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (server.getDifficulty() != Difficulty.PEACEFUL && (phase == 0 || phase == 2)) {
            double range = phase == 0 ? 100 : 25;
            var bounds = new AABB(worldPosition.above(2)).inflate(range, phase == 0 ? 20 : 15, range);
            if (!server.getEntitiesOfClass(Player.class, bounds).isEmpty()) phase++;
        }
    }

    private void tickSpire(ServerLevel server) {
        if ((phase == 1 || phase == 2) && timer == 0) summonRing(server, 10);
        if (phase > 2) {
            if (server.getBlockEntity(worldPosition.above(18)) instanceof SkeletonHolderEntity holder) {
                ItemStack reward;
                if (server.random.nextInt(5) == 0) {
                    reward = FlatSecretContent.stack(3, 1);
                } else {
                    reward = new ItemStack(PedestalContent.TABLET.get());
                    reward.set(HbmHazards.LEGACY_METADATA.get(), 1);
                }
                holder.setItem(reward);
            }
            server.setBlock(worldPosition, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (server.getDifficulty() == Difficulty.PEACEFUL || server.getGameTime() % 20 != 0) return;
        int x = worldPosition.getX(), y = worldPosition.getY(), z = worldPosition.getZ();
        if (phase == 0) {
            if (!server.getEntitiesOfClass(Player.class, new AABB(x-20,y-10,z-20,x+21,y+8,z+21)).isEmpty()) phase++;
        } else if (timer >= 60 && server.getEntitiesOfClass(com.hbm.entity.mob.undead.UndeadSoldier.class,
                new AABB(x-50,y-20,z-50,x+51,y+18,z+51)).isEmpty()) {
            phase++;
        }
    }

    private void summonRing(ServerLevel server, int radius) {
        var center = worldPosition.getCenter();
        for (int i = 0; i < 10; i++) {
            var mob = UndeadSoldierContent.SOLDIER.get().create(server);
            if (mob == null) continue;
            double angle = Math.toRadians(i * 36);
            double x = center.x + radius * Math.cos(angle), z = center.z - radius * Math.sin(angle);
            for (int offset = -3; offset <= 3; offset++) {
                mob.moveTo(x, worldPosition.getY() + offset, z, i * 36F, 0);
                if (mob.sourceCanSpawnHere()) {
                    mob.finalizeSpawn(server, server.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.SPAWNER, null);
                    server.addFreshEntity(mob);
                    break;
                }
            }
        }
    }

    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider lookup){super.saveAdditional(tag,lookup);tag.putInt("phase",phase);tag.putByte("type",(byte)type.ordinal());}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider lookup){
        super.loadAdditional(tag,lookup);phase=tag.getInt("phase");
        var values=SpawnerType.values();type=values[Math.abs(tag.getByte("type")%values.length)];
        // No timer field is read: a fresh entity naturally starts at zero, just
        // as in the original, while loading into an existing entity leaves it alone.
    }
}
