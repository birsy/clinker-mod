package birsy.clinker.common.world.level.gen.system.metachunk;

public record MetaChunkPos(int x, int z, int depth) {
    public int size() { return sizeForDepth(this.depth); }
    public int minX() { return x * size(); }
    public int minZ() { return z * size(); }
    public int maxX() { return minX() + size() - 1; }
    public int maxZ() { return minZ() + size() - 1; }

    public static int sizeForDepth(int depth) { return 16 << depth; }
    public static int depthForSize(int sizeInBlocks) {
        return Math.max(1, 32 - Integer.numberOfLeadingZeros(Math.max(1, Math.ceilDiv(sizeInBlocks, 16) - 1)));
    }
    public static int toMetaChunkCoord(int block, int depth) {
        return Math.floorDiv(block, sizeForDepth(depth));
    }

    public static long key(int x, int z, int depth) {
        long xBits = (x & 0x3FFFFFFFL) << 4;
        long zBits = (z & 0x3FFFFFFFL) << 34;
        long dBits = depth & 0xFL;
        return dBits | xBits | zBits;
    }
}
