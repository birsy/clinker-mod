package birsy.clinker.datagen.providers;

import birsy.clinker.core.Clinker;
import birsy.clinker.core.registry.ClinkerTags;
import birsy.clinker.core.registry.worldgen.ClinkerBiomes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

public class ClinkerBiomeTagProvider extends TagsProvider<Biome> {
    public ClinkerBiomeTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, Registries.BIOME, lookupProvider, Clinker.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(ClinkerTags.Biomes.HAS_TOWN_RUINS).replace(false)
                .add(ClinkerBiomes.ASH_DUNES, ClinkerBiomes.ASH_STEPPE);
        tag(ClinkerTags.Biomes.OTHERSHORE_CAVE_BIOME_REPLACEABLE).replace(false)
                .add(ClinkerBiomes.UNDERGROUND);
        tag(ClinkerTags.Biomes.AVOID_PLAYER_SPAWN).replace(false)
                .addTags(BiomeTags.IS_OCEAN, BiomeTags.IS_RIVER)
                .addTags(Tags.Biomes.IS_AQUATIC, Tags.Biomes.IS_AQUATIC_ICY)
                .add(ClinkerBiomes.UNDERGROUND,
                     ClinkerBiomes.AQUIFER,
                     ClinkerBiomes.BRINE_SWAMP,
                     ClinkerBiomes.TEMPLATE_SEA
                );
    }
}
