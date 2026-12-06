package birsy.clinker.common.entity.gnomad.gnomind.behaviors;

import birsy.clinker.common.entity.gnomad.BaseGnomadEntity;
import birsy.clinker.core.registry.entity.ClinkerMemoryModules;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.tslat.smartbrainlib.api.core.behaviour.ExtendedBehaviour;
import net.tslat.smartbrainlib.object.MemoryTest;
import net.tslat.smartbrainlib.util.BrainUtils;

import java.util.List;

public class FaceRelaxationPoint<E extends BaseGnomadEntity<E>> extends ExtendedBehaviour<E> {
    private static final MemoryTest MEMORY_REQUIREMENTS = MemoryTest.builder(1)
            .hasMemory(ClinkerMemoryModules.RELAXATION_POSITION.get());

    public FaceRelaxationPoint() {
        this.noTimeout();
    }

    @Override
    protected List<Pair<MemoryModuleType<?>, MemoryStatus>> getMemoryRequirements() {
        return MEMORY_REQUIREMENTS;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, E entity) {
        return entity.sitModule().isSitting();
    }

    @Override
    protected void tick(E entity) {
        super.tick(entity);
        GlobalPos pos = BrainUtils.getMemory(entity, ClinkerMemoryModules.RELAXATION_POSITION.get());
        if (pos == null) return;
        entity.getBodyRotationControl().lookTargetController.lookAt(1000, pos.pos().getX(), pos.pos().getY(), pos.pos().getZ(), 0.2F, 0.1F);
    }

    @Override
    protected boolean shouldKeepRunning(E entity) {
        GlobalPos pos = BrainUtils.getMemory(entity, ClinkerMemoryModules.RELAXATION_POSITION.get());
        return pos != null && pos.dimension() == entity.level().dimension() && entity.sitModule().isSitting();
    }
}
