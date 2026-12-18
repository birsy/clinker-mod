package birsy.clinker.client.particle;

import birsy.clinker.core.util.noise.Basic1dNoise;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public class DistantStarParticle extends SingleQuadParticle {
    private static final Basic1dNoise NOISE = new Basic1dNoise(RandomSource.create(1337), 512);
    private final int seed;
    private final float baseAlpha;

    protected DistantStarParticle(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        this.hasPhysics = false;
        this.quadSize = 6.0F * level.getRandom().nextFloat() * level.getRandom().nextFloat();
        this.lifetime = 1000;
        this.seed = level.getRandom().nextInt(512);
        this.baseAlpha = level.getRandom().nextFloat();
        this.setColor(level.getRandom().nextFloat(), level.getRandom().nextFloat() * level.getRandom().nextFloat(), level.getRandom().nextFloat());
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        this.yd = NOISE.sample(this.lifetime / 100.0 + seed) * 0.1;
        this.xd = NOISE.sample(this.lifetime / 200.0 + seed + 100) * 0.05;
        this.zd = NOISE.sample(-this.lifetime / 200.0 + seed + 200) * 0.05;
        this.move(this.xd, this.yd, this.zd);
    }

    @Override
    public void render(VertexConsumer buffer, Camera renderInfo, float partialTicks) {
        float time = this.age + partialTicks;
        float alpha = Mth.clampedMap(time, 0, 100, 0, 1);
        alpha *= Mth.clampedMap(time, lifetime - 100, lifetime, 1, 0);
        this.setAlpha(alpha * baseAlpha);
        super.render(buffer, renderInfo, partialTicks);
    }

    @Override protected float getU0() { return 0; }
    @Override protected float getU1() { return 1; }
    @Override protected float getV0() { return 0; }
    @Override protected float getV1() { return 1; }

    @Override
    public ParticleRenderType getRenderType() {
        return ClinkerParticleRenderTypes.DISTANT_STAR;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        public Provider() {}

        public Particle createParticle(SimpleParticleType pType, ClientLevel pLevel, double pX, double pY, double pZ, double pXSpeed, double pZSpeed, double size) {
            return new DistantStarParticle(pLevel, pX, pY, pZ);
        }
    }
}
