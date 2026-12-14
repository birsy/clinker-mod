package birsy.clinker.common.world.level.gen.content.worldfeature;

import birsy.clinker.common.world.level.gen.system.biome.placement.BiomeCache2d;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeature;
import birsy.clinker.common.world.level.gen.system.worldfeature.WorldFeatureGenerationContext;
import birsy.clinker.common.world.level.gen.system.worldfeature.capabilities.ModifiesBiome;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingField;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.core.registry.ClinkerTags;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public abstract class CaveBiomeWorldFeature<W extends CaveBiomeWorldFeature<W,T>, T extends WorldFeature.Type<W,T>>
        extends CylindricalBoundsWorldFeature<W,T> implements ModifiesBiome {
    protected static final int XZ_NOISE_OFFSET = 30, Y_NOISE_OFFSET = 10;
    protected static final Synthesizer
            BIOME_OFFSET_X = Synthesizer.builder("biome_offset_x")
                    .withNoises(FNLNoiseProvider.create("biome_offset_x", 1 / 50F, 3))
                    .build(InterpolatingFieldResolution.COARSE_2D, ctx -> ctx.noise(0).sample(ctx.x(), ctx.z()) * XZ_NOISE_OFFSET),
            BIOME_OFFSET_Z = Synthesizer.builder("biome_offset_z")
                    .withNoises(FNLNoiseProvider.create("biome_offset_z", 1 / 50F, 3))
                    .build(InterpolatingFieldResolution.COARSE_2D, ctx -> ctx.noise(0).sample(ctx.x(), ctx.z()) * XZ_NOISE_OFFSET),
            BIOME_OFFSET_Y = Synthesizer.builder("biome_offset_y")
                    .withNoises(FNLNoiseProvider.create("biome_offset_y", 1 / 50F, 3))
                    .build(InterpolatingFieldResolution.COARSE_2D, ctx -> ctx.noise(0).sample(ctx.x(), ctx.z()) * Y_NOISE_OFFSET);
    final ResourceKey<Biome> biome;
    final int minHeight, maxHeight;

    public CaveBiomeWorldFeature(ResourceKey<Biome> biome, int depth, int centerX, int centerZ, int minHeight, int maxHeight, int radius) {
        super(depth, centerX, (minHeight + maxHeight) / 2, centerZ, radius, XZ_NOISE_OFFSET);
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
        this.biome = biome;
    }

    @Override
    public void modifyBiomes(ChunkAccess chunk, BiomeCache2d surfaceBiomeCache, WorldFeatureGenerationContext context) {
        int minX = context.chunkPos().getMinBlockX(),
            minZ = context.chunkPos().getMinBlockZ();
        int sectionStart = Math.max(chunk.getMinSection(), Math.floorDiv(minHeight - Y_NOISE_OFFSET, SectionPos.SECTION_SIZE)),
            sectionEnd = Math.min(chunk.getMaxSection() - 1, Math.floorDiv(maxHeight + Y_NOISE_OFFSET, SectionPos.SECTION_SIZE));

        Holder<Biome> biome = ServerLifecycleHooks.getCurrentServer().registryAccess().holderOrThrow(this.biome);

        InterpolatingField xNoiseField = context.cache().sampleThisChunk(BIOME_OFFSET_X, 0),
                zNoiseField = context.cache().sampleThisChunk(BIOME_OFFSET_Z, 0),
                yNoiseField = context.cache().sampleThisChunk(BIOME_OFFSET_Y, 0);

        for (int section = sectionStart; section <= sectionEnd; section++) {
            LevelChunkSection levelchunksection = chunk.getSection(chunk.getSectionIndexFromSectionY(section));
            PalettedContainer<Holder<Biome>> biomes = (PalettedContainer<Holder<Biome>>) levelchunksection.getBiomes();

            for (int qY = 0; qY < 4; qY++) {
                int y = qY * QuartPos.SIZE + section * SectionPos.SECTION_SIZE;
                if (y < minHeight - Y_NOISE_OFFSET || y > maxHeight + Y_NOISE_OFFSET) continue;

                for (int qZ = 0; qZ < 4; qZ++) {
                    int lZ = QuartPos.toBlock(qZ), z = lZ + minZ;
                    int dZ = z - centerZ;
                    if (Math.abs(dZ) > radius + XZ_NOISE_OFFSET) continue;

                    for (int qX = 0; qX < 4; qX++) {
                        int lX = QuartPos.toBlock(qX), x = lX + minX;
                        int dX = x - centerX;

                        if (Math.abs(dX) > radius + XZ_NOISE_OFFSET) continue;

                        int warpedY = y + (int) yNoiseField.retrieve(lX, 0, lZ);
                        if (warpedY < minHeight || warpedY > maxHeight) continue;

                        int warpedDX = dX + (int) xNoiseField.retrieve(lX, 0, lZ),
                            warpedDZ = dZ + (int) zNoiseField.retrieve(lX, 0, lZ);
                        if (warpedDX * warpedDX + warpedDZ * warpedDZ > sqrRadius) continue;

                        Holder<Biome> currentBiome = biomes.get(qX, qY, qZ);
                        if (!currentBiome.is(ClinkerTags.Biomes.OTHERSHORE_CAVE_BIOME_REPLACEABLE)) continue;

                        biomes.getAndSetUnchecked(qX, qY, qZ, biome);
                    }
                }
            }
            levelchunksection.biomes = biomes;
        }
    }
}
