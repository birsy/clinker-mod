package birsy.clinker.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.core.particles.SimpleParticleType;

public class DistantStarParticle extends SingleQuadParticle {
    protected DistantStarParticle(ClientLevel level, double x, double y, double z) {
        super(level, x, y, z);
        this.quadSize = 16.0F;
        this.lifetime = 1000;
        this.setColor(level.getRandom().nextBoolean() ? 0F : 1F, level.getRandom().nextFloat(), level.getRandom().nextFloat());
        this.setAlpha(level.getRandom().nextFloat());
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) this.remove();
        //this.move(this.xd, this.yd, this.zd);
        this.quadSize = 5F;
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
