package birsy.clinker.common.entity.ai;

import birsy.clinker.common.entity.GroundLocomotionEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.List;

public class GroundMoveControl extends MoveControl {
    private final Vector3f desiredLocomotion = new Vector3f();
    private final GroundLocomotionEntity<?> entity;
    public double acceleration = 0.1, turnSpeed = 0;

    public GroundMoveControl(GroundLocomotionEntity<?> entity) {
        super(entity);
        this.entity = entity;
    }

    public boolean isStrafing() {
        return operation == Operation.STRAFE;
    }

    @Override
    public void tick() {
        float baseSpeed = (float) (this.getSpeedModifier() *
                entity.getAttributeValue(Attributes.MOVEMENT_SPEED) *
                entity.speedModifier);

        switch (operation) {
            case MOVE_TO -> moveTo(baseSpeed);
            case STRAFE -> strafe(baseSpeed);
            case WAIT -> desiredLocomotion.set(0);
        }

        // test if we should try to jump
        if (operation != Operation.WAIT && entity.horizontalCollision && entity.onGround()) {
            Vec3 locomotion = new Vec3(desiredLocomotion.x(), 0, desiredLocomotion.z());
            Vec3 desiredDelta = operation == Operation.MOVE_TO ?
                    new Vec3(wantedX, wantedY, wantedZ).subtract(entity.position()) :
                    locomotion.scale(3);

            Vec3 stepUpDelta = deltaWithClearance(entity.maxUpStep(), locomotion);
            Vec3 jumpDelta = deltaWithClearance(estimateJumpHeight(), locomotion);

            // we dont really care about vertical movement
            stepUpDelta = stepUpDelta.multiply(1, 0, 1);
            jumpDelta = jumpDelta.multiply(1, 0, 1);

            if (jumpDelta.distanceToSqr(desiredDelta) < stepUpDelta.distanceToSqr(desiredDelta)) {
                entity.getJumpControl().jump();
            }
        }

        // stop strafing if we're not strafing
        if (operation != Operation.STRAFE) {
            strafeForwards = 0;
            strafeRight = 0;
        }

        if (operation == Operation.MOVE_TO && (turnSpeed > 0 && turnSpeed < 1F)) {
            double currentSpeed = Mth.length(entity.locomotionVector.x, entity.locomotionVector.z),
                   desiredSpeed = Mth.length(desiredLocomotion.x, desiredLocomotion.z);
            double speed = Mth.approach((float) currentSpeed, (float) desiredSpeed, (float) acceleration);
            double currentAngle = Mth.atan2(entity.locomotionVector.x, entity.locomotionVector.z) * Mth.RAD_TO_DEG,
                   desiredAngle = Mth.atan2(desiredLocomotion.x, desiredLocomotion.z) * Mth.RAD_TO_DEG;
            double angle = Mth.rotLerp(
                    (float) (turnSpeed * Math.clamp(speed / Math.max(baseSpeed, 0.001), 0, 1)),
                    (float) currentAngle, (float) desiredAngle);
            if (speed <= 0.005) angle = desiredAngle;
            if (desiredSpeed < 0.005) angle = currentAngle;
            angle = angle * Mth.DEG_TO_RAD;
            entity.locomotionVector.set(Math.sin(angle) * speed, 0, Math.cos(angle) * speed);
        } else {
            Vector3f diff = new Vector3f(desiredLocomotion).sub(entity.locomotionVector.x, 0, entity.locomotionVector.z);
            if (diff.lengthSquared() > acceleration * acceleration) diff.normalize((float) acceleration);
            entity.locomotionVector.add(diff);
        }
    }

    private Vec3 deltaWithClearance(double height, Vec3 delta) {
        Vec3 upDelta = Entity.collideBoundingBox(entity, new Vec3(0, height, 0), entity.getBoundingBox(), entity.level(), List.of());
        return Entity.collideBoundingBox(entity, delta, entity.getBoundingBox().move(upDelta), entity.level(), List.of())
                .add(upDelta);
    }

    private double estimateJumpHeight() {
        double jumpPower = entity.getJumpPower(1F);
        double gravity = entity.getGravity();
        if (jumpPower <= 0 || gravity <= 0) return 0;

        double height = 0;
        while (jumpPower > 0) {
            height += jumpPower;
            jumpPower = (jumpPower - gravity) * 0.98;
        }
        return height;
    }

    private void moveTo(float speed) {
        double deltaX = wantedX - entity.getX(), deltaZ = wantedZ - entity.getZ();
        double lateralDistance = Math.max(Math.abs(deltaX), Math.abs(deltaZ));
        if (lateralDistance <= entity.getBbWidth() * 0.2F) {
            operation = Operation.WAIT;
            return;
        }
        desiredLocomotion.set(deltaX, 0, deltaZ);
        desiredLocomotion.normalize().mul((float) Math.min(speed, Mth.length(deltaX, 0, deltaZ)));
    }

    private void strafe(float speed) {
        Vector3fc forward = entity.getBodyFacingDirection(1.0F);
        desiredLocomotion.set(
                (-forward.z() * strafeRight + forward.x() * strafeForwards) * speed, 0,
                (forward.x() * strafeRight + forward.z() * strafeForwards) * speed
        );
    }
}
