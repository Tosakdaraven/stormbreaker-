package com.tosak.stormbreaker.client;

import com.tosak.stormbreaker.StormbreakerMod;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;

/** Poses de voo e de disparo dos raios, via Player Animator. */
public class ThorPose implements IAnimation {
    private final AbstractClientPlayer player;
    private float fly, flyO, fast, fastO, beam, beamO, delta;

    public ThorPose(AbstractClientPlayer player) {
        this.player = player;
    }

    private boolean flying() {
        return ClientState.isFlying(player.getId()) && ClientState.hasAxe(player.getId())
                && (player.getMainHandItem().is(StormbreakerMod.AXE.get())
                || player.getOffhandItem().is(StormbreakerMod.AXE.get()));
    }

    private boolean beaming() {
        return player.isUsingItem() && player.getUseItem().is(StormbreakerMod.AXE.get());
    }

    @Override
    public boolean isActive() {
        return flying() || beaming() || fly > 0.001F || beam > 0.001F;
    }

    @Override
    public void tick() {
        flyO = fly;
        fastO = fast;
        beamO = beam;
        double dx = player.getX() - player.xo, dz = player.getZ() - player.zo;
        boolean moving = flying() && dx * dx + dz * dz > 0.08;
        fly = Mth.approach(fly, flying() ? 1F : 0F, 0.2F);
        fast = Mth.approach(fast, moving ? 1F : 0F, 0.15F);
        beam = Mth.approach(beam, beaming() ? 1F : 0F, 0.34F);
    }

    @Override
    public void setupAnim(float tickDelta) {
        delta = tickDelta;
    }

    /** Braço que segura o machado. */
    private String axeArm() {
        InteractionHand hand = beaming() ? player.getUsedItemHand()
                : player.getMainHandItem().is(StormbreakerMod.AXE.get()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        return arm == HumanoidArm.RIGHT ? "rightArm" : "leftArm";
    }

    @Override
    public Vec3f get3DTransform(String part, TransformType type, float tickDelta, Vec3f value) {
        if (type != TransformType.ROTATION) return value;
        float f = Mth.lerp(delta, flyO, fly);
        float s = Mth.lerp(delta, fastO, fast);
        float b = Mth.lerp(delta, beamO, beam);
        float pitch = player.getViewXRot(delta) * Mth.DEG_TO_RAD;
        float yaw = Mth.wrapDegrees(player.getViewYRot(delta) - Mth.lerp(delta, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;

        if (part.equals("body")) {
            return mix(value, new Vec3f(-1.25F * s, value.getY(), value.getZ()), f);
        }
        if (part.equals(axeArm())) {
            Vec3f out = mix(value, new Vec3f(Mth.lerp(s, -0.4F, -3.05F), 0F, 0F), f);
            return mix(out, new Vec3f(-Mth.HALF_PI + pitch, yaw, 0F), b);
        }
        if (part.equals("head")) {
            return mix(value, new Vec3f(value.getX() - 1.0F * s, value.getY(), value.getZ()), f);
        }
        if (part.equals("rightLeg") || part.equals("leftLeg")) {
            return mix(value, new Vec3f(0.12F, 0F, 0F), f);
        }
        return value;
    }

    private static Vec3f mix(Vec3f a, Vec3f b, float t) {
        return new Vec3f(Mth.lerp(t, a.getX(), b.getX()), Mth.lerp(t, a.getY(), b.getY()), Mth.lerp(t, a.getZ(), b.getZ()));
    }
}
