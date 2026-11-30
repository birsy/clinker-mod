package birsy.clinker.common.world.level.gen.content.synthesizers;

import birsy.clinker.common.world.level.gen.system.sampling.field.InterpolatingFieldResolution;
import birsy.clinker.common.world.level.gen.system.sampling.noise.FNLNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.VoronoiNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.noise.WhiteNoiseProvider;
import birsy.clinker.common.world.level.gen.system.sampling.synthesizer.Synthesizer;
import birsy.clinker.core.util.noise.FastNoiseLite;
import net.minecraft.util.Mth;

public class UtilitySynthesizers {
    public static final Synthesizer ROCKY_CLIFF_Y = Synthesizer.builder("rocky_cliff_y")
            .withNoises(VoronoiNoiseProvider.create("rocky_cliff", 0.5F, 3))
            .build(InterpolatingFieldResolution.VERY_COARSE_XZ_FINE_Y,
                    ctx -> {
                        double x = ctx.x() / 32.0, z = ctx.z() / 32.0;
                        return ctx.noise(0).sampleSet(x, ctx.y() / 12.0, z)[1] * 12.0F;
                    }
            );
    public static final Synthesizer ROCKY_CLIFF_PILLAR = Synthesizer.builder("rocky_cliff_pillar")
            .withNoises(FNLNoiseProvider.create("rocky_cliff_pillar"))
            .build(InterpolatingFieldResolution.COARSE_2D,
                    ctx -> {
                        float freq = 24.0F;
                        return Mth.clampedMap(
                                ctx.noise(0).sample(ctx.x() / freq, ctx.z() / freq),
                                0F, 0.8F,
                                0, 1
                        );
                    }
            );

    public static final Synthesizer HEIGHT_OFFSET = Synthesizer.builder("height_offset")
            .withNoises(FNLNoiseProvider.create("offset", 1, 2))
            .build(InterpolatingFieldResolution.COARSE_2D,
                    ctx -> {
                        double freq = 32.0;
                        return ctx.noise(0).sample(ctx.x() / freq, ctx.z() / freq);
                    }
            );

    public static final Synthesizer SURFACE_OFFSET = Synthesizer.builder("surface_offset")
            .withNoises(FNLNoiseProvider.create("surface_offset_0"), FNLNoiseProvider.create("surface_offset_1"), WhiteNoiseProvider.create("surface_offset_2"))
            .build(InterpolatingFieldResolution.COARSE_XZ_FINE_Y,
                    ctx -> {
                        float noise = 0, total = 0;

                        double freq = 48.0;
                        float scale = 10F;
                        noise += ctx.noise(0).sample(ctx.x() / freq, ctx.y() / (freq * 1.5F), ctx.z() / freq) * scale;
                        total += scale;

                        freq = 24.0;
                        scale = 6F;
                        noise += ctx.noise(1).sample(ctx.x() / freq, ctx.y() / (freq * 1.5F), ctx.z() / freq) * scale;
                        total += scale;

                        return noise / total;
                    }
            );
    public static final Synthesizer SURFACE_OFFSET_SCALE = Synthesizer.builder("surface_offset_scale")
            .withNoises(FNLNoiseProvider.create("surface_offset_scale"))
            .build(InterpolatingFieldResolution.COARSE_2D,
                    ctx -> {
                        double freq = 64.0;
                        return ctx.noise(0).sample(ctx.x() / freq, ctx.z() / freq) * 0.5F + 0.5F;
                    }
            );

    public static final Synthesizer VORONOI_EDGE_DISTANCE_24 = Synthesizer.builder("voronoi_edge_distance_24")
            .withNoises(VoronoiNoiseProvider.create("crackle_24", 0.5F, 2))
            .build(InterpolatingFieldResolution.COARSE_2D,
                    ctx -> {
                        double freq = 24.0;
                        float[] sample = ctx.noise(0).sampleSet(ctx.x() / freq, ctx.z() / freq);
                        return (sample[4] - sample[3]) * (float) freq;
                    }
            );
    public static final Synthesizer VORONOI_EDGE_DISTANCE_96 = Synthesizer.builder("voronoi_edge_distance_96")
            .withNoises(VoronoiNoiseProvider.create("crackle_96", 1.0F, 2), FNLNoiseProvider.create("crackle_96", 1, 2))
            .build(InterpolatingFieldResolution.COARSE_2D,
                    ctx -> {
                        double freq = 96.0;
                        double x = ctx.x() / freq, z = ctx.z() / freq;
                        double offset = ctx.noise(1).sample(x, z) * 0.2;
                        float[] sample = ctx.noise(0).sampleSet(x + offset, z + offset);
                        return (sample[4] - sample[3]) * (float) freq;
                    }
            );

    public static final Synthesizer ROUGH_NOISE_192_2D = Synthesizer.builder("rough_noise_192_2d")
            .withNoises(FNLNoiseProvider.create("rough_noise_192_2d", 1.0F / 192.0F, 3))
            .build(InterpolatingFieldResolution.COARSE_2D, ctx -> ctx.noise(0).sample(ctx.x(), ctx.z()));

    public static final Synthesizer[] BASIC_NOISE_2D = basicNoiseArray(3.0F, 8, true);
    public static final Synthesizer[] BASIC_NOISE_3D = basicNoiseArray(3.0F, 8, false);

    private static Synthesizer basicNoise(float frequency, boolean twoDimensional) {
        InterpolatingFieldResolution[] potentialResolutions = twoDimensional ?
                new InterpolatingFieldResolution[]{InterpolatingFieldResolution.DIRECT_2D, InterpolatingFieldResolution.FINE_2D, InterpolatingFieldResolution.COARSE_2D, InterpolatingFieldResolution.VERY_COARSE_2D} :
                new InterpolatingFieldResolution[]{InterpolatingFieldResolution.DIRECT, InterpolatingFieldResolution.FINE, InterpolatingFieldResolution.COARSE, InterpolatingFieldResolution.VERY_COARSE};
        InterpolatingFieldResolution resolution = potentialResolutions[potentialResolutions.length - 1];

        // choose the appropriate resolution.
        for (int i = 1; i < potentialResolutions.length; i++) {
            InterpolatingFieldResolution potentialResolution = potentialResolutions[i];
            int cellSize = 1 << potentialResolution.xzScale();
            if (cellSize > frequency) {
                resolution = potentialResolutions[i - 1];
                break;
            }
        }

        String name = "basic_noise_f" + frequency + (twoDimensional ? "_2d" : "");
        return Synthesizer.builder(name).withNoises(
                FNLNoiseProvider.create(name, () -> {
                    FastNoiseLite fnl = new FastNoiseLite();
                    fnl.SetNoiseType(FastNoiseLite.NoiseType.OpenSimplex2S);
                    fnl.SetFractalType(FastNoiseLite.FractalType.None);
                    fnl.SetFrequency(frequency);
                    return fnl;
                })
            ).build(resolution,
                    twoDimensional ?
                            ctx -> ctx.noise(0).sample(ctx.x(), ctx.z()) :
                            ctx -> ctx.noise(0).sample(ctx.x(), ctx.y(), ctx.z())
            );
    }
    private static Synthesizer[] basicNoiseArray(float startingFrequency, int maxScale, boolean twoDimensional) {
        Synthesizer[] array = new Synthesizer[maxScale + 1];
        for (int i = 0; i < array.length; i++) {
            float freq = 1 << i;
            array[i] = basicNoise(startingFrequency * freq, twoDimensional);
        }
        return array;
    }
}
