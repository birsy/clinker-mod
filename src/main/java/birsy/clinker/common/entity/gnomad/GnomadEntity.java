package birsy.clinker.common.entity.gnomad;

import birsy.clinker.client.entity.gnomad.basic.GnomadAnimator;
import birsy.clinker.client.entity.gnomad.basic.GnomadSkeleton;
import birsy.clinker.common.entity.ai.behaviors.SetUnbiasedRandomWalkTarget;
import birsy.clinker.common.entity.ai.behaviors.PostSquadTask;
import birsy.clinker.common.entity.gnomad.gnomind.behaviors.sets.RelaxWithSquadBehaviorSet;
import birsy.clinker.common.entity.gnomad.gnomind.behaviors.sets.SharedGnomadBehaviorSets;
import birsy.clinker.common.entity.gnomad.gnomind.behaviors.StayNearSquadCenter;
import birsy.clinker.common.entity.gnomad.gnomind.squadtasks.ResupplyTask;
import birsy.clinker.common.entity.module.modules.SuppliesHolder;
import birsy.clinker.core.registry.ClinkerItems;
import foundry.veil.api.client.necromancer.SkeletonParent;
import foundry.veil.api.client.necromancer.animation.Animator;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.behaviour.FirstApplicableBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.OneRandomBehaviour;
import net.tslat.smartbrainlib.api.core.behaviour.custom.attack.AnimatableRangedAttack;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Idle;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Panic;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public class GnomadEntity extends BaseGnomadEntity<GnomadEntity>
        implements SuppliesHolder<GnomadEntity>, RangedAttackMob, SkeletonParent<GnomadEntity, GnomadSkeleton> {

    protected final SuppliesModule<GnomadEntity> suppliesModule;

    public GnomadEntity(EntityType<? extends GnomadEntity> entityType, Level level) {
        super(entityType, level);
        this.suppliesModule = this.modules().add(
                new SuppliesModule<>(this, 10)
        );
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (pose == Pose.SITTING)
            return super.getDefaultDimensions(pose)
                .scale(1, 0.8F);
        return super.getDefaultDimensions(pose);
    }

    @Override
    public SuppliesModule suppliesModule() {
        return this.suppliesModule;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        this.suppliesModule.supplies = this.suppliesModule.maxSupplies;
        this.setLeftHanded(this.getRandom().nextBoolean());
        this.setItemInHand(InteractionHand.MAIN_HAND,
                this.getRandom().nextBoolean() ?
                        ClinkerItems.LEAD_AXE.toStack() :
                        ClinkerItems.LEAD_SWORD.toStack()
        );
        return super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
    }

    @Override
    public BrainActivityGroup<GnomadEntity> getIdleTasks() {
        return BrainActivityGroup.idleTasks(
                SharedGnomadBehaviorSets.reactToLiveOrdnance(),
                new PostSquadTask<GnomadEntity, ResupplyTask>(ResupplyTask.class, ResupplyTask::new)
                        .startCondition(mob -> mob.suppliesModule.outOfSupplies())
                        .cooldownFor(e -> 100),
                new AnimatableRangedAttack<GnomadEntity>
                        (0)
                        .startCondition(mob -> !mob.suppliesModule.outOfSupplies()),
                SharedGnomadBehaviorSets.<GnomadEntity>setIdleLookTargets(),
                RelaxWithSquadBehaviorSet.<GnomadEntity>tryInitiate(600, 300),
                new FirstApplicableBehaviour<>(
                        new Panic<GnomadEntity>()
                                .panicIf((entity, source) -> entity.getLastDamageSource() != null),
                        new StayNearSquadCenter<GnomadEntity>()
                                .maximumDistance(10.0F)
                                .speedModifier(0.5F),
                        new OneRandomBehaviour<GnomadEntity>(
                                new SetUnbiasedRandomWalkTarget<>().speedModifier(0.5F),
                                new Idle<>().runFor(mob -> mob.getRandom().nextInt(30, 120))
                        )
                )
        );
    }

    @Override
    protected Set<BrainActivityGroup<? extends GnomadEntity>> createAdditionalActivities() {
        return Set.of(
                RelaxWithSquadBehaviorSet.createActivity(200, 600)
        );
    }

    // just throw snowballs at them :P
    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
        if (target.isSpectator() || !target.isAlive()) return;
        if (target instanceof Player player && player.getAbilities().invulnerable) return;
        if (!this.suppliesModule().tryConsumeSupplies()) return;
        Snowball snowball = new Snowball(this.level(), this);
        double d0 = target.getEyeY() - 1.1F;
        double d1 = target.getX() - this.getX();
        double d2 = d0 - snowball.getY();
        double d3 = target.getZ() - this.getZ();
        double d4 = Math.sqrt(d1 * d1 + d3 * d3) * 0.2F;
        snowball.shoot(d1, d2 + d4, d3, 1.6F, 12.0F);
        this.playSound(SoundEvents.SNOW_GOLEM_SHOOT, 0.2F, 0.4F / (this.getRandom().nextFloat() * 0.4F + 0.8F));
        this.level().addFreshEntity(snowball);
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        super.playStepSound(pos, state);
    }
    @Override
    protected float nextStep() {
        return this.moveDist + 0.6F;
    }

    private GnomadSkeleton skeleton;
    private GnomadAnimator animator;
    @Override public void setSkeleton(@Nullable GnomadSkeleton skeleton) { this.skeleton = skeleton; }
    @Override public void setAnimator(@Nullable Animator<GnomadEntity, GnomadSkeleton> animator) { this.animator = (GnomadAnimator) animator; }
    @Override public @Nullable GnomadSkeleton getSkeleton() { return skeleton; }
    @Override public @Nullable GnomadAnimator getAnimator() { return animator; }
}
