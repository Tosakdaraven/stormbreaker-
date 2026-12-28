package com.tosak.stormbreaker.client;

import com.tosak.stormbreaker.StormbreakerMod;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;

/** Poses de voo e de disparo dos raios, via Player Animator. */
public class ThorPose implements IAnimation {
    private final AbstractClientPlayer player;
    private static final int SPIN_TICKS = 14;
    private float fly, flyO, pull, pullO, tilt, tiltO, beam, beamO, delta;
    private int spin;
    private float spinArm, spinArmO;
    private boolean wasFlying;
    private double lastX = Double.NaN, lastY, lastZ;

    public ThorPose(AbstractClientPlayer player) {
        this.player = player;
    }

    private boolean flying() {
        boolean inAir = player instanceof LocalPlayer ? player.getAbilities().flying : ClientState.isFlying(player.getId());
        return inAir && ClientState.hasAxe(player.getId())
                && (StormbreakerMod.isWeapon(player.getMainHandItem())
                || StormbreakerMod.isWeapon(player.getOffhandItem()));
    }

    private boolean beaming() {
        return player.isUsingItem() && player.getUseItem().is(StormbreakerMod.AXE.get());
    }

    private boolean spinning() {
        return player.isUsingItem() && player.getUseItem().is(StormbreakerMod.MJOLNIR.get());
    }

    @Override
    public boolean isActive() {
        return ClientState.slamTime(player.getId()) >= 0 || flying() || beaming() || spinning() || spinArm > 0.001F || fly > 0.001F || beam > 0.001F;
    }

    @Override
    public void tick() {
        flyO = fly;
        pullO = pull;
        tiltO = tilt;
        beamO = beam;
        spinArmO = spinArm;
        spinArm = Mth.approach(spinArm, spinning() ? 1F : 0F, 0.34F);
        boolean flying = flying();
        if (flying && !wasFlying) spin = SPIN_TICKS;
        else if (spin > 0) spin--;
        wasFlying = flying;

        // o Player Animator atualiza no começo do tick, quando xo == x; por isso comparamos com o tick anterior
        if (Double.isNaN(lastX)) { lastX = player.getX(); lastY = player.getY(); lastZ = player.getZ(); }
        double dx = player.getX() - lastX, dy = player.getY() - lastY, dz = player.getZ() - lastZ;
        lastX = player.getX();
        lastY = player.getY();
        lastZ = player.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        // só deita quando vai para a frente; de lado ou de ré continua em pé
        float view = player.getYRot() * Mth.DEG_TO_RAD;
        boolean forward = -dx * Mth.sin(view) + dz * Mth.cos(view) > flat * 0.7;
        boolean moving = flying && (flat > 0.15 && forward || dy > 0.1);
        // subindo: corpo em pé; avançando: corpo deitado atrás do machado
        float lean = moving ? (float) Mth.clamp(Math.atan2(flat, Math.max(dy, 0) + 0.02), 0.0, 1.5) : 0F;
        fly = Mth.approach(fly, flying ? 1F : 0F, 0.2F);
        pull = Mth.approach(pull, moving ? 1F : 0F, 0.15F);
        tilt = Mth.approach(tilt, lean, 0.2F);
        beam = Mth.approach(beam, beaming() ? 1F : 0F, 0.34F);
    }

    @Override
    public void setupAnim(float tickDelta) {
        delta = tickDelta;
    }

    /** Braço que segura o machado. */
    private String axeArm() {
        InteractionHand hand = beaming() || spinning() ? player.getUsedItemHand()
                : StormbreakerMod.isWeapon(player.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        return arm == HumanoidArm.RIGHT ? "rightArm" : "leftArm";
    }

    @Override
    public Vec3f get3DTransform(String part, TransformType type, float tickDelta, Vec3f value) {
        long slam = ClientState.slamTime(player.getId());
        if (slam >= 0) return slamPose(part, type, value, slam);
        if (type != TransformType.ROTATION) return value;
        float f = Mth.lerp(delta, flyO, fly);
        float p = Mth.lerp(delta, pullO, pull);
        float t = Mth.lerp(delta, tiltO, tilt);
        float b = Mth.lerp(delta, beamO, beam);
        float pitch = player.getViewXRot(delta) * Mth.DEG_TO_RAD;
        float yaw = Mth.wrapDegrees(player.getViewYRot(delta) - Mth.lerp(delta, player.yBodyRotO, player.yBodyRot)) * Mth.DEG_TO_RAD;
        float wave = Mth.sin((player.tickCount + delta) * 0.35F);
        String arm = axeArm();

        if (part.equals("body")) {
            return mix(value, new Vec3f(-t, value.getY(), value.getZ()), f);
        }
        if (part.equals(arm)) {
            Vec3f target = new Vec3f(Mth.lerp(p, -0.5F, -3.1F), 0F, 0F);
            if (spin > 0) { // decolagem: gira o machado antes de ser puxado
                target = new Vec3f(-(SPIN_TICKS - spin + delta) * 0.9F, 0F, 0F);
            }
            Vec3f out = mix(mix(value, target, f), new Vec3f(-Mth.HALF_PI + pitch, yaw, 0F), b);
            float side = arm.equals("rightArm") ? 1F : -1F; // braço ao lado do corpo para girar o martelo
            return mix(out, new Vec3f(-0.75F, 0F, 0.35F * side), Mth.lerp(delta, spinArmO, spinArm));
        }
        if (part.equals("rightArm") || part.equals("leftArm")) {
            float side = part.equals("rightArm") ? 1F : -1F;
            return mix(value, new Vec3f(0.35F * p, 0F, (0.18F + 0.04F * wave) * side), f);
        }
        if (part.equals("head")) {
            return mix(value, new Vec3f(value.getX() - 0.8F * t, value.getY(), value.getZ()), f);
        }
        if (part.equals("rightLeg") || part.equals("leftLeg")) {
            float side = part.equals("rightLeg") ? 1F : -1F;
            return mix(value, new Vec3f(0.12F + 0.1F * wave * side * (1F - p * 0.6F), 0F, 0.03F * side), f);
        }
        return value;
    }

    /** Ergue a arma com as duas mãos e bate no chão. */
    private Vec3f slamPose(String part, TransformType type, Vec3f value, long ms) {
        float raise = Mth.clamp(ms / 300F, 0F, 1F);
        float hit = Mth.clamp((ms - 350) / 150F, 0F, 1F);
        float out = Mth.clamp((ClientState.SLAM_MILLIS - ms) / 200F, 0F, 1F);
        if (type == TransformType.POSITION) {
            return part.equals("body") ? new Vec3f(value.getX(), value.getY() + (0.35F * raise - 0.7F * hit) * out,
                    value.getZ()) : value;
        }
        if (type != TransformType.ROTATION) return value;
        if (part.equals("rightArm") || part.equals("leftArm")) {
            float side = part.equals("rightArm") ? 1F : -1F;
            return mix(value, new Vec3f(Mth.lerp(hit, -3.0F * raise, -0.6F), -0.2F * side, 0F), out);
        }
        if (part.equals("body")) return mix(value, new Vec3f(Mth.lerp(hit, 0.2F * raise, -0.7F), 0F, 0F), out);
        if (part.equals("head")) return mix(value, new Vec3f(Mth.lerp(hit, -0.3F * raise, 0.4F), 0F, 0F), out);
        if (part.equals("rightLeg")) return mix(value, new Vec3f(-0.8F * hit, 0F, 0F), out);
        if (part.equals("leftLeg")) return mix(value, new Vec3f(0.6F * hit, 0F, 0F), out);
        return value;
    }

    private static Vec3f mix(Vec3f a, Vec3f b, float t) {
        return new Vec3f(Mth.lerp(t, a.getX(), b.getX()), Mth.lerp(t, a.getY(), b.getY()), Mth.lerp(t, a.getZ(), b.getZ()));
    }
}
