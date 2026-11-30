package quoi.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import quoi.module.impl.mining.NoGemstoneDesync;

@Mixin(IronBarsBlock.class)
public abstract class NoGemstoneDesyncMixin {
    @ModifyReturnValue(method = "updateShape", at = @At("RETURN"))
    private BlockState quoi$keepGemstonePaneConnections(
            BlockState original,
            @Local(argsOnly = true) LevelReader level,
            @Local(argsOnly = true, ordinal = 1) BlockPos neighborPos,
            @Local(argsOnly = true, ordinal = 1) BlockState neighbor
    ) {
        if (neighbor.isAir()
                && NoGemstoneDesync.shouldFillDisconnectedPane(original)
                && NoGemstoneDesync.isStainedGlass(level.getBlockState(neighborPos))) {
            return NoGemstoneDesync.fillDisconnectedPane(original);
        }
        return original;
    }
}
