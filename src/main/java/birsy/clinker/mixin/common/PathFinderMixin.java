package birsy.clinker.mixin.common;

import net.minecraft.core.BlockPos;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.pathfinder.*;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mixin(PathFinder.class)
public class PathFinderMixin {
    @Shadow @Final private BinaryHeap openSet;
    @Unique private final List<Node> clinker$debugClosedNodes = new ArrayList<>();

    @Inject(
            method = "findPath(Lnet/minecraft/util/profiling/ProfilerFiller;Lnet/minecraft/world/level/pathfinder/Node;Ljava/util/Map;FIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("HEAD")
    )
    private void clinker$clearDebugClosed(CallbackInfoReturnable<Path> cir) {
        this.clinker$debugClosedNodes.clear();
    }

    @Redirect(
            method = "findPath(Lnet/minecraft/util/profiling/ProfilerFiller;Lnet/minecraft/world/level/pathfinder/Node;Ljava/util/Map;FIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At(
                    value = "FIELD", target = "Lnet/minecraft/world/level/pathfinder/Node;closed:Z",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private void clinker$recordClosed(Node node, boolean value) {
        node.closed = value;
        if (value) this.clinker$debugClosedNodes.add(node);
    }

    @Inject(
            method = "findPath(Lnet/minecraft/util/profiling/ProfilerFiller;Lnet/minecraft/world/level/pathfinder/Node;Ljava/util/Map;FIF)Lnet/minecraft/world/level/pathfinder/Path;",
            at = @At("RETURN")
    )
    private void clinker$attachDebugData(ProfilerFiller profiler, Node start, Map<Target, BlockPos> targetPos,
                                 float maxRange, int accuracy, float searchDepthMultiplier,
                                 CallbackInfoReturnable<Path> cir) {
        Path path = cir.getReturnValue();
        if (path != null) {
            path.setDebug(
                    this.openSet.getHeap(),
                    this.clinker$debugClosedNodes.toArray(new Node[0]),
                    targetPos.keySet()
            );
        }
        this.clinker$debugClosedNodes.clear();
    }
}
