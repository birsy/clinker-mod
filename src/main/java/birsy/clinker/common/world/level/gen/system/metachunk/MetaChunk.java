package birsy.clinker.common.world.level.gen.system.metachunk;

import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureSet;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.util.Lazy;

import java.util.Collections;
import java.util.Set;

public class MetaChunk {
    final MetaChunkPos pos;
    final Set<WorldFeature<?,?>> worldFeatures;
    Lazy<WorldFeatureSet> compiledWorldFeatures;

    public MetaChunk(MetaChunkPos pos, Set<WorldFeature<?,?>> worldFeatures) {
        this.pos = pos;
        this.worldFeatures = Collections.unmodifiableSet(worldFeatures);
        this.compiledWorldFeatures = Lazy.of(() -> new WorldFeatureSet(worldFeatures));
    }

    public int size() { return pos.size(); }
    public int minX() { return pos.minX(); }
    public int minZ() { return pos.maxX(); }
    public int maxX() { return pos.minZ(); }
    public int maxZ() { return pos.maxX(); }
}