package birsy.clinker.common.world.level.gen.content.surface.shape;

import birsy.clinker.common.world.level.gen.content.synthesizers.UtilitySynthesizers;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.SynthesizerContext;
import net.minecraft.util.Mth;

public class AshDunesSurfaceShape extends CliffAndOverhangEdgeSurfaceShape {
    public AshDunesSurfaceShape(int baseHeight, int expectedBorderHeight) {
        super(baseHeight, baseHeight - 10, baseHeight + 15, expectedBorderHeight);
    }

    @Override
    protected Synthesizer createSurfaceSynthesizer(Synthesizer biomeSdfSynthesizer) {
        return initSurfaceSynthesizer("ash_dunes_surface_shape")
                .withNoises(FNLNoiseProvider.create("cliffs"))
                .withDependencies(UtilitySynthesizers.BASIC_NOISE_2D[4], UtilitySynthesizers.BASIC_NOISE_2D[6],
                                  UtilitySynthesizers.ROUGH_NOISE_192_2D, UtilitySynthesizers.ROCKY_CLIFF_Y,
                                  biomeSdfSynthesizer)
                .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y, this::surface);
    }

    float surface(SynthesizerContext ctx) {
        float y = ctx.y();
        float duneNoise = ctx.dependentValue(0),
                erosion = ctx.dependentValue(1),
                cliffs = ctx.dependentValue(2),
                rockyY = ctx.dependentValue(3),
                biomeDist = ctx.dependentValue(4);

        float duneHeight = (1F - Mth.abs(duneNoise)) * 2F - 1F;

        float heightmap = Mth.clampedMap(
                cliffs * 192F,
                0.0F, 5F, 0, 1
        );
        erosion = erosion * 0.5F + 0.5F;
        heightmap = Mth.lerp(erosion, heightmap, 0.5F);
        heightmap = baseHeight + heightmap * 10;

        // lerp towards our base height near the edges...
        heightmap = Math.min(heightmap, Mth.clampedMap(biomeDist, -24.0F, 0F, heightmap, baseHeight));

        rockyY = Mth.lerp((duneNoise * 0.5F + 0.5F) * 0.7F, y, rockyY);
        return rockyY - heightmap - duneHeight * 5;
    }
}
