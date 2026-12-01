package com.hbm.item.singularity;

import com.hbm.bomb.nuclear.NuclearConfig;
import com.hbm.entity.effect.EntityBlackHole;
import com.hbm.entity.effect.EntityRagingVortex;
import com.hbm.entity.effect.EntityVortex;
import com.hbm.explosion.ExplosionChaos;
import com.hbm.explosion.vanillant.ExplosionVNT;
import com.hbm.explosion.vanillant.standard.EntityProcessorCrossSmooth;
import com.hbm.explosion.vanillant.standard.ExplosionEffectWeapon;
import com.hbm.explosion.vanillant.standard.PlayerProcessorStandard;
import com.hbm.registry.HbmContent;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;

public final class SourceSingularityItem extends Item {
    public enum Kind { PROTO, STANDARD, BLACK_HOLE, SPARK, XEN, BETA }
    public final Kind kind;

    public SourceSingularityItem(Kind kind) {
        super(kind == Kind.XEN || kind == Kind.BETA ? new Properties().stacksTo(1)
                : new Properties().stacksTo(1).craftRemainder(HbmContent.item("nuclear_waste")));
        this.kind = kind;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        var level = entity.level();
        if (kind == Kind.BETA) {
            entity.discard();
            return true;
        }
        if (!entity.onGround() || level.isClientSide) return false;
        if (kind == Kind.XEN) {
            if (NuclearConfig.DROP_CRYSTAL.get()) {
                int x = (int) entity.getX(), y = (int) entity.getY(), z = (int) entity.getZ();
                ExplosionChaos.floater(level, x, y, z, 25, 75);
                ExplosionChaos.move(level, x, y, z, 25, 0, 75, 0);
            }
        } else {
            if (!NuclearConfig.DROP_SINGULARITY.get()) return false;
            if (kind == Kind.PROTO) {
                new ExplosionVNT(level, entity.getX(), entity.getY(), entity.getZ(), 5F)
                        .setEntityProcessor(new EntityProcessorCrossSmooth(0.5, 250).setupPiercing(15F, 0.5F))
                        .setPlayerProcessor(new PlayerProcessorStandard())
                        .setSFX(new ExplosionEffectWeapon(5, 1F, 0.5F)).explode();
            } else {
                EntityBlackHole hole = switch (kind) {
                    case BLACK_HOLE -> new EntityBlackHole(level, 1.5F);
                    case SPARK -> new EntityRagingVortex(level, 3.5F);
                    default -> new EntityVortex(level, 1.5F);
                };
                hole.setPos(entity.position());
                level.addFreshEntity(hole);
            }
        }
        entity.discard();
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.literal("[").append(Component.translatable("trait.drop")).append("]").withStyle(ChatFormatting.RED));
    }
}
