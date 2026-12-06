package birsy.clinker.common.entity.ai.behaviors;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.RandomPos;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetRandomWalkTarget;
import net.tslat.smartbrainlib.util.RandomUtil;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiFunction;

public class SetUnbiasedRandomWalkTarget<E extends PathfinderMob> extends SetRandomWalkTarget<E> {
    protected BiFunction<E, BlockPos, Double> scoringFunction = (mob, pos) -> {
        PathType pathType = WalkNodeEvaluator.getPathTypeStatic(mob, pos);
        double malus = mob.getPathfindingMalus(pathType);
        if (malus < 0) return Double.NEGATIVE_INFINITY;
        return -malus - (0.25 * Math.abs(pos.getY() - mob.getBlockY()));
    };

    public SetUnbiasedRandomWalkTarget<E> scoredBy(BiFunction<E, BlockPos, Double> function) {
        this.scoringFunction = function;
        return this;
    }

    @Override
    protected @Nullable Vec3 getTargetPos(E mob) {
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        int xzRadius = (int) this.radius.xzRadius(), yRadius = (int) this.radius.yRadius();
        int xzSqrRadius = xzRadius * xzRadius;

        return RandomPos.generateRandomPos(() -> {
            // find pos within circular radius
            boolean found = false;
            for (int i = 0; i < 8; i++) {
                int offsetX = mob.getRandom().nextIntBetweenInclusive(-xzRadius, xzRadius),
                    offsetZ = mob.getRandom().nextIntBetweenInclusive(-xzRadius, xzRadius);
                if (offsetX * offsetX + offsetZ * offsetZ <= xzSqrRadius) {
                    found = true;
                    mPos.set(mob.getX() + offsetX, mob.getY(), mob.getZ() + offsetZ);
                    break;
                }
            }
            if (!found) return null;
            if (!mob.level().hasChunkAt(mPos)) return null;

            // vertical scan with fancy reservoir sampling!!
            int mobHeight = Math.max(1, Mth.ceil(mob.getBbHeight()));
            int top = mob.getBlockY() + yRadius, bottom = mob.getBlockY() - yRadius;
            int airBlocks = 0, chosenY = 0, count = 0;
            for (int y = top + mobHeight - 1; y >= bottom - 1; y--) {
                mPos.setY(y);
                if (mob.level().getBlockState(mPos).isSolid()) {
                    if (y < top && airBlocks >= mobHeight && RandomUtil.oneInNChance(++count)) chosenY = y + 1;
                    airBlocks = 0;
                } else {
                    airBlocks++;
                }
            }
            if (count == 0) return null;
            return mPos.setY(chosenY).immutable();
        }, pos -> scoringFunction.apply(mob, pos));
    }
}
