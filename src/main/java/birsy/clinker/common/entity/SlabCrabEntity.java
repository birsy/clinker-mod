package birsy.clinker.common.entity;

import birsy.clinker.client.entity.slabcrab.SlabCrabAnimator;
import birsy.clinker.client.entity.slabcrab.SlabCrabSkeleton;
import birsy.clinker.common.entity.ai.behaviors.LocomotorLookAtTarget;
import foundry.veil.api.client.necromancer.SkeletonParent;
import foundry.veil.api.client.necromancer.animation.Animator;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.SmartBrainProvider;
import net.tslat.smartbrainlib.api.core.behaviour.FirstApplicableBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.OneRandomBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Idle;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.MoveToWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetRandomWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetPlayerLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetRandomLookTarget;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.HurtBySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyPlayersSensor;

import java.util.List;

public class SlabCrabEntity extends GroundLocomotionEntity<SlabCrabEntity> implements SmartBrainOwner<SlabCrabEntity>, SkeletonParent<SlabCrabEntity, SlabCrabSkeleton> {

    public SlabCrabEntity(EntityType<? extends GroundLocomotionEntity<SlabCrabEntity>> entityType, Level level) {
        super(entityType, level);
        this.getMoveControl().turnSpeed = 0.01F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.MOVEMENT_SPEED, 0.1F);
    }

    // ai
    @Override
    protected Brain.Provider<?> brainProvider() {
        return new SmartBrainProvider<>(this);
    }

    @Override
    protected void customServerAiStep() {
        tickBrain(this);
        super.customServerAiStep();
    }

    @Override
    protected float getDefaultBodyYaw() {
        if (Mth.length(this.locomotionVector.x, locomotionVector.z) > 0.05F) {
            float angleToTarget = (float) Mth.atan2(-locomotionVector.x, locomotionVector.z) * Mth.RAD_TO_DEG;
            float angleDifference = Mth.degreesDifference(this.getSyncedBodyRotation(), angleToTarget + 90);
            return Math.abs(angleDifference) < 90 ?
                    angleToTarget + 90 :
                    angleToTarget - 90;
        }
        return this.getSyncedBodyRotation();
    }

    @Override
    protected float getDefaultBodyTurnSpeed() {
        if (locomotionVector != null && (locomotionVector.x != 0 || locomotionVector.z != 0)) return 0.5F;
        return 0.05F;
    }

    @Override
    public List<ExtendedSensor<SlabCrabEntity>> getSensors() {
        return ObjectArrayList.of(
                new NearbyLivingEntitySensor<>(),
                new NearbyPlayersSensor<>(),
                new HurtBySensor<>()
        );
    }

    @Override
    public BrainActivityGroup<SlabCrabEntity> getCoreTasks() {
        return BrainActivityGroup.coreTasks(
                new LocomotorLookAtTarget<>(),
                new MoveToWalkTarget<>()
        );
    }

    @Override
    public BrainActivityGroup<SlabCrabEntity> getIdleTasks() {
        return BrainActivityGroup.idleTasks(
                new FirstApplicableBehaviour<AiTestEntity>(
                        new SetPlayerLookTarget<>(),
                        new SetRandomLookTarget<>()
                ),
                new OneRandomBehaviour<>(
                        new SetRandomWalkTarget<>(),
                        new Idle<>().runFor(mob -> mob.getRandom().nextInt(30, 60))
                )
        );
    }

    // make them act like a solid
    @Override public boolean canBeCollidedWith() {
        return this.isAlive();
    }
    @Override public void push(Entity entity) {}

    SlabCrabSkeleton skeleton;
    SlabCrabAnimator animator;
    @Override public void setSkeleton(SlabCrabSkeleton skeleton) { this.skeleton = skeleton; }
    @Override public SlabCrabSkeleton getSkeleton() { return this.skeleton; }
    @Override public void setAnimator(Animator<SlabCrabEntity, SlabCrabSkeleton> animator) { this.animator = (SlabCrabAnimator) animator; }
    @Override public SlabCrabAnimator getAnimator() { return animator; }
}
