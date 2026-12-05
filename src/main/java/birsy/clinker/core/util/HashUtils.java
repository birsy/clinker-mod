package birsy.clinker.core.util;

public class HashUtils {
    // converts some random integer into a unit float using evil bit hacks
    public static float bitsToUnitFloat(int h) {
        int floatBits = (h & 0x7FFFFF) | 0x40000000;
        return Float.intBitsToFloat(floatBits) - 3.0f;
    }

    // converts some *portion* of a random integer into a unit float using more evil bit hacks
    public static float bandToUnitFloat(int h, int shift, int bits) {
        int mask = (1 << bits) - 1;
        int v = (h >>> shift) & mask;
        return v * (2f / mask) - 1f;
    }

    public static int hash1dInt(long seed, int x) {
        int h = (int) seed;
        int k = (int) (seed >>> 32);

        h ^= x * 0x1bf52cf3;

        h ^= k;
        h = (h ^ (h >>> 16)) * 0x85ebca6b;
        h = (h ^ (h >>> 13)) * 0xc2b2ae35;
        h ^= h >>> 16;

        return h;
    }

    public static int hash2dInt(long seed, int x, int y) {
        int h = (int) seed;
        int k = (int) (seed >>> 32);

        h ^= x * 0x1bf52cf3;
        k ^= y * 0x2b415a74;

        h ^= k;
        h = (h ^ (h >>> 16)) * 0x85ebca6b;
        h = (h ^ (h >>> 13)) * 0xc2b2ae35;
        h ^= h >>> 16;

        return h;
    }

    public static int hash3dInt(long seed, int x, int y, int z) {
        int h = (int) seed;
        int k = (int) (seed >>> 32);

        h ^= x * 0x1bf52cf3;
        k ^= y * 0x2b415a74;
        h ^= z * 0x4f3d1b82;

        h ^= k;
        h = (h ^ (h >>> 16)) * 0x85ebca6b;
        h = (h ^ (h >>> 13)) * 0xc2b2ae35;
        h ^= h >>> 16;

        return h;
    }

    public static float hash1dFloat(long seed, int x) {
        return bitsToUnitFloat(hash1dInt(seed, x));
    }

    public static float hash2dFloat(long seed, int x, int y) {
        return bitsToUnitFloat(hash2dInt(seed, x, y));
    }

    public static float hash3dFloat(long seed, int x, int y, int z) {
        return bitsToUnitFloat(hash3dInt(seed, x, y, z));
    }
}
