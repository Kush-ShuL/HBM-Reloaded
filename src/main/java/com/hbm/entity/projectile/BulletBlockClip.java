package com.hbm.entity.projectile;

import com.hbm.block.meteordeco.MetalFenceBlock;
import com.hbm.machine.reactor.zirnox.SteelGrateBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BulletBlockClip extends ClipContext {
    private static final VoxelShape POST = Shapes.box(.375, 0, .375, .625, 1, .625);

    private BulletBlockClip(Entity bullet, Vec3 start, Vec3 end) {
        super(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bullet);
    }

    static BlockHitResult clip(Entity bullet, Vec3 start, Vec3 end) {
        return bullet.level().clip(new BulletBlockClip(bullet, start, end));
    }

    @Override
    public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.is(Blocks.IRON_BARS) || state.getBlock() instanceof SteelGrateBlock) return Shapes.empty();
        if (state.getBlock() instanceof MetalFenceBlock fence)
            return MetalFenceBlock.hasPost(fence.refresh(state, level, pos)) ? POST : Shapes.empty();
        if (state.getBlock() instanceof FenceBlock) return POST;
        return super.getBlockShape(state, level, pos);
    }
}
