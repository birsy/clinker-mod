package birsy.clinker.common.world.level.gen.system.sampling.noise;

import birsy.clinker.core.util.noise.OpenSimplex2;
import net.minecraft.util.RandomSource;

import java.lang.reflect.Array;
import java.util.Arrays;

public class OpenSimplex2NoiseProvider {
    public static NoiseProvider create(String name) {
        return create(name, 1.0, 1.0);
    }
    public static NoiseProvider create(String name, double frequency) {
        return create(name, frequency, frequency);
    }
    public static NoiseProvider create(String name, double horizontalFrequency, double verticalFrequency) {
        if (horizontalFrequency == 1 && verticalFrequency == 1)
            return new NoiseProvider.MemoizedNoiseProvider(name, OpenSimplex2NoiseSampler::new);
        return new NoiseProvider.MemoizedNoiseProvider(
                name, random -> new ScaledOpenSimplex2NoiseSampler(random, horizontalFrequency, verticalFrequency)
        );
    }

    public static NoiseProvider createFbm(String name, double frequency, int octaves) {
        return createFbm(name, frequency, octaves, 0.5F, 2);
    }
    public static NoiseProvider createFbm(String name, double frequency, int octaves, float persistence, double lacunarity) {
        return new NoiseProvider.MemoizedNoiseProvider(
                name, random -> new FbmOpenSimplex2NoiseSampler(random, frequency, octaves, persistence, lacunarity)
        );
    }

    private record OpenSimplex2NoiseSampler(long seed, float[] output) implements NoiseSampler {
        OpenSimplex2NoiseSampler(RandomSource noiseRandom) {
            this(noiseRandom.nextLong(), new float[3]);
        }
        @Override
        public float sample(double x, double y, double z) {
            return OpenSimplex2.noise3_ImproveXZ(seed, x, y, z);
        }
        @Override
        public float sample(double x, double z) {
            return OpenSimplex2.noise2(seed, x, z);
        }

        @Override
        public float[] sampleSet(double x, double y, double z) {
            return OpenSimplex2.noise3x3_ImproveXZ(seed, x, y, z, output);
        }
    }

    private record ScaledOpenSimplex2NoiseSampler(long seed, double horizontalFrequency, double verticalFrequency, float[] output) implements NoiseSampler {
        ScaledOpenSimplex2NoiseSampler(RandomSource noiseRandom, double horizontalFrequency, double verticalFrequency) {
            this(noiseRandom.nextLong(), horizontalFrequency, verticalFrequency, new float[3]);
        }
        @Override
        public float sample(double x, double y, double z) {
            return OpenSimplex2.noise3_ImproveXZ(seed, x * horizontalFrequency, y * verticalFrequency, z * horizontalFrequency);
        }
        @Override
        public float sample(double x, double z) {
            return OpenSimplex2.noise2(seed, x * horizontalFrequency, z * horizontalFrequency);
        }
        @Override
        public float[] sampleSet(double x, double y, double z) {
            return OpenSimplex2.noise3x3_ImproveXZ(seed, x * horizontalFrequency, y * verticalFrequency, z * horizontalFrequency, output);
        }
    }

    private record FbmOpenSimplex2NoiseSampler(long seed, double frequency, int octaves, float persistence, double lacunarity, float normalizationFactor, float[] output) implements NoiseSampler {
        FbmOpenSimplex2NoiseSampler(RandomSource noiseRandom, double frequency, int octaves, float persistence, double lacunarity) {
            this(noiseRandom.nextLong(), frequency, octaves, persistence, lacunarity, computeNormalizationFactor(octaves, persistence), new float[3]);
        }
        @Override
        public float sample(double x, double y, double z) {
            float sample = 0, strength = normalizationFactor;
            double scale = frequency;
            for (int i = 0; i < octaves; i++) {
                // shift the seed for every octave
                sample += OpenSimplex2.noise3_ImproveXZ(Long.rotateLeft(seed, i), x * scale, y * scale, z * scale) * strength;
                strength *= persistence;
                scale *= lacunarity;
            }
            return sample;
        }
        @Override
        public float sample(double x, double z) {
            float sample = 0, strength = normalizationFactor;
            double scale = frequency;
            for (int i = 0; i < octaves; i++) {
                // shift the seed for every octave
                sample += OpenSimplex2.noise2(Long.rotateLeft(seed, i), x * scale, z * scale) * strength;
                strength *= persistence;
                scale *= lacunarity;
            }
            return sample;
        }
        @Override
        public float[] sampleSet(double x, double y, double z) {
            float a = 0F, b = 0F, c = 0F;
            float strength = normalizationFactor;
            double scale = frequency;
            for (int i = 0; i < octaves; i++) {
                OpenSimplex2.noise3x3_ImproveXZ(Long.rotateLeft(seed, i), x * scale, y * scale, z * scale, output);
                a += output[0] * strength;
                b += output[1] * strength;
                c += output[2] * strength;
                strength *= persistence;
                scale *= lacunarity;
            }
            output[0] = a;
            output[1] = b;
            output[2] = c;
            return output;
        }
        private static float computeNormalizationFactor(int octaves, float persistence) {
            if (octaves == 0) return 1F;
            if (Math.abs(persistence - 1.0f) < 0.001F) return 1.0f / octaves;
            return (float) ((1.0 - (double) persistence) / (1.0 - Math.pow(persistence, octaves)));
        }
    }
}
