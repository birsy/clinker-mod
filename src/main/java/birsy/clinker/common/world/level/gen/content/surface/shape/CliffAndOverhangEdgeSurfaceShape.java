package birsy.clinker.common.world.level.gen.content.surface.shape;

import birsy.clinker.common.world.level.gen.OthershoreGenerationConstants;
import birsy.clinker.common.world.level.gen.content.synthesizers.UtilitySynthesizers;
import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.common.world.level.gen.system.surface.shape.SurfaceShape;
import birsy.clinker.core.Clinker;
import net.minecraft.util.Mth;

public abstract class CliffAndOverhangEdgeSurfaceShape extends SurfaceShape {
    final int cliffBaseHeight, cliffOutset;
    final int overhangBaseHeight, overhangOutset;
    final int overhangDepth;

    /*
    *   surface
    * ->base     ____
    *   height        \_
    *                   \_
    *   cliff             \
    * ->base               | cliff outset
    *   height            /
    *                   /
    *   overhang       |
    * ->base           |
    *   height        /
    *                | overhang outset
    *                |_______________
    */
    protected CliffAndOverhangEdgeSurfaceShape(int surfaceHeight, int lowerSurfaceBound, int upperSurfaceBound,
                                               int cliffBaseHeight, int cliffOutset,
                                               int overhangBaseHeight, int overhangOutset) {
        super(surfaceHeight, lowerSurfaceBound, upperSurfaceBound);
        this.cliffBaseHeight = cliffBaseHeight;
        this.cliffOutset = cliffOutset;
        this.overhangBaseHeight = overhangBaseHeight;
        this.overhangOutset = overhangOutset;
        this.overhangDepth = cliffOutset - overhangOutset;
        if (this.overhangBaseHeight > this.cliffBaseHeight || this.cliffBaseHeight > this.baseHeight)
            throw new IllegalArgumentException("invalid base heights! must be in ascending order: {" +
                    this.overhangBaseHeight + ", " + this.cliffBaseHeight + ", " + this.baseHeight + "}");
    }

    protected CliffAndOverhangEdgeSurfaceShape(int surfaceHeight, int lowerSurfaceBound, int upperSurfaceBound, int cliffBaseHeight) {
        this(surfaceHeight, lowerSurfaceBound, upperSurfaceBound,
                cliffBaseHeight, 28,
                Math.min(cliffBaseHeight - 1, OthershoreGenerationConstants.SEA_FLOOR_HEIGHT), 28 - 20);
    }


    protected abstract Synthesizer createSurfaceSynthesizer(Synthesizer biomeSdfSynthesizer);

    protected Synthesizer createCliffSynthesizer(Synthesizer biomeSdfSynthesizer) {
        return Synthesizer.builder("cliffs_surface_shape")
                .withDependencies(biomeSdfSynthesizer, UtilitySynthesizers.ROCKY_CLIFF_Y, UtilitySynthesizers.ROCKY_CLIFF_PILLAR)
                .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y,
                        ctx -> {
                            float stratifiedY = ctx.dependentValue(1);
                            float pillars = ctx.dependentValue(2) * overhangDepth;
                            float extent = ctx.y() < cliffBaseHeight ?
                                    Mth.clampedMap(Mth.lerp(0.5F, ctx.y(), stratifiedY), overhangBaseHeight, cliffBaseHeight, overhangOutset + pillars, cliffOutset) :
                                    Mth.clampedMap(stratifiedY, cliffBaseHeight, baseHeight, cliffOutset, 0);
                            return ctx.dependentValue(0) - extent;
                        }
                );
    }

    @Override
    protected Synthesizer create(Synthesizer biomeSdfSynthesizer, boolean surfaceContainedInChunk) {
        Synthesizer cliffSynthesizer = createCliffSynthesizer(biomeSdfSynthesizer);
        if (surfaceContainedInChunk) {
            return Synthesizer.builder("cliff_combiner_with_surface")
                    .withDependencies(cliffSynthesizer, createSurfaceSynthesizer(biomeSdfSynthesizer))
                    .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y,
                            ctx -> {
                                float surfaceDist = ctx.dependentValue(1);
                                float cliffDist = ctx.dependentValue(0);
                                return Math.max(surfaceDist, cliffDist);
                            }
                    );
        } else {
            return Synthesizer.builder("cliff_combiner_with_surface_placeholder")
                    .withDependencies(cliffSynthesizer)
                    .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y,
                            ctx -> {
                                float surfaceDist = ctx.y() - baseHeight;
                                float cliffDist = ctx.dependentValue(0);
                                return Math.max(surfaceDist, cliffDist);
                            }
                    );
        }
    }
}
