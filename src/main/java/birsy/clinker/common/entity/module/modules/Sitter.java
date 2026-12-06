package birsy.clinker.common.entity.module.modules;

import birsy.clinker.common.entity.module.Module;
import birsy.clinker.common.entity.module.ModuleHolder;
import birsy.clinker.core.Clinker;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public interface Sitter<E extends LivingEntity & ModuleHolder<E> & Sitter<E>> {
    Sitter.SitterModule<E> sitModule();

    class SitterModule<E extends LivingEntity & ModuleHolder<E> & Sitter<E>> extends Module<E> {
        private final int poseCount;
        private final EntityDataAccessor<Boolean> sitData;
        private final EntityDataAccessor<Integer> sitPoseData;
        private static final AttributeModifier SPEED_MODIFIER_SITTING = new AttributeModifier(
                Clinker.resource("sitting"), -1000.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
        );

        public SitterModule(E self, EntityDataAccessor<Boolean> sitData, EntityDataAccessor<Integer> sitPoseData, int poseCount) {
            super(self);
            this.sitData = sitData;
            this.sitPoseData = sitPoseData;
            this.poseCount = poseCount;
        }

        // sometimes we can sit in a different pose. just leave this for the animation driver to handle...
        public int getSitPose() {
            return self.getEntityData().get(sitPoseData);
        }

        public boolean isSitting() {
            return self.getEntityData().get(sitData);
        }

        public void setSitting(boolean sitting) {
            self.getEntityData().set(sitData, sitting);
            if (sitting) self.getEntityData().set(sitPoseData, self.getRandom().nextInt(poseCount));

            if (sitting && self.getPose() != Pose.SITTING)
                self.setPose(Pose.SITTING);
            else if (!sitting && self.getPose() == Pose.SITTING)
                self.setPose(Pose.STANDING);

            // can't move when sitting!
            AttributeInstance speedAttribute = self.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speedAttribute != null) {
                if (sitting && !speedAttribute.hasModifier(SPEED_MODIFIER_SITTING.id()))
                    speedAttribute.addTransientModifier(SPEED_MODIFIER_SITTING);
                else speedAttribute.removeModifier(SPEED_MODIFIER_SITTING);
            }
        }

        @Override
        public void defineSyncedData(SynchedEntityData.Builder builder) {
            builder.define(sitData, false);
            builder.define(sitPoseData, 0);
        }
        @Override
        public void save(CompoundTag tag) {
            tag.putBoolean("Sitting", this.isSitting());
            tag.putInt("SitPose", this.getSitPose());
        }
        @Override
        public void load(CompoundTag tag) {
            this.setSitting(tag.getBoolean("Sitting"));
            self.getEntityData().set(sitPoseData, tag.getInt("SitPose"));
        }
        @Override
        public boolean isPushable() {
            return !this.isSitting();
        }
    }
}
