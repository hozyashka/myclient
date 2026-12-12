package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Бьёт игроков только критами, ровно один удар за прыжок.
 * NORMAL: ближайший игрок вокруг, плавный поворот головы к цели.
 * FOV: бьёт тех, кто попал в круг вокруг прицела, вообще без поворотов
 * (ни на сервер, ни визуально).
 */
public class KillAura extends Module {
    public enum Mode { NORMAL, FOV }

    // --- Настройки (меняются в меню по ПКМ) ---
    public Mode mode = Mode.NORMAL;
    /** Дальность битья, блоки: 1..7. */
    public double range = 3.5;
    /** Угол конуса в режиме FOV, градусы: 10..360. */
    public float fov = 90f;
    /** Показывать ли круг FOV вокруг прицела. */
    public boolean showFov = true;

    /** Максимальный поворот за тик, градусы (режим NORMAL). */
    public float maxYawStep = 25f;
    public float maxPitchStep = 15f;
    /** Допустимая ошибка наведения перед ударом, градусы (режим NORMAL). */
    public float aimTolerance = 8f;

    private final AutoSwap autoSwap;
    private boolean rotating;
    private boolean hitThisJump;
    private float sentYaw, sentPitch;

    // Визуальный поворот модели игрока
    private boolean visualInit;
    private float renderYaw;

    public KillAura(AutoSwap autoSwap) {
        super("KillAura");
        this.autoSwap = autoSwap;
    }

    @Override
    protected void onDisable() {
        stopRotating(Minecraft.getInstance());
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        LocalPlayer me = mc.player;

        // Приземлились: в следующем прыжке снова можно ударить один раз
        if (me.onGround()) hitThisJump = false;

        Player target = findTarget(mc);
        if (target == null) {
            stopRotating(mc);
            return;
        }

        if (mode == Mode.NORMAL) {
            if (!aimAt(mc, me, target)) return;
        } else {
            // FOV: никаких поворотов
            stopRotating(mc);
        }

        if (me.getAttackStrengthScale(0f) < 0.95f) return;
        if (hitThisJump || !canCrit(me)) return;

        if (autoSwap.isEnabled()) autoSwap.swapToBest(mc);
        mc.gameMode.attack(me, target);
        me.swing(InteractionHand.MAIN_HAND,
            me.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
        hitThisJump = true;
    }

    /** Плавно наводится на цель. Возвращает true, когда прицел почти совпал. */
    private boolean aimAt(Minecraft mc, LocalPlayer me, Player target) {
        if (!rotating) {
            sentYaw = me.getYRot();
            sentPitch = me.getXRot();
            rotating = true;
        }

        Vec3 diff = target.getEyePosition().subtract(me.getEyePosition());
        double flat = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        float wantYaw = (float) (Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0);
        float wantPitch = (float) -Math.toDegrees(Math.atan2(diff.y, flat));

        float dYaw = Mth.wrapDegrees(wantYaw - sentYaw);
        float dPitch = wantPitch - sentPitch;
        sentYaw += Mth.clamp(dYaw * 0.6f, -maxYawStep, maxYawStep);
        sentPitch = Mth.clamp(
            sentPitch + Mth.clamp(dPitch * 0.6f, -maxPitchStep, maxPitchStep), -90f, 90f);

        sendRotation(mc, sentYaw, sentPitch);
        applyVisual(me, sentYaw);

        return Math.abs(Mth.wrapDegrees(wantYaw - sentYaw)) < aimTolerance
                && Math.abs(wantPitch - sentPitch) < aimTolerance;
    }

    /** Условия критического удара в ванильной игре. */
    private static boolean canCrit(LocalPlayer p) {
        return p.fallDistance > 0.0
                && !p.onGround()
                && !p.onClimbable()
                && !p.isInWater()
                && !p.isPassenger()
                && !p.isSprinting();
    }

    private Player findTarget(Minecraft mc) {
        LocalPlayer me = mc.player;
        Player target = null;
        double best = range * range;
        for (Player p : mc.level.players()) {
            if (p == me || !p.isAlive()) continue;
            double d = me.distanceToSqr(p);
            if (d >= best) continue;
            if (mode == Mode.FOV && !inFov(me, p)) continue;
            best = d;
            target = p;
        }
        return target;
    }

    /** Цель внутри конуса вокруг прицела (угол между взглядом и направлением на цель)? */
    private boolean inFov(LocalPlayer me, Player p) {
        Vec3 center = p.position().add(0.0, p.getBbHeight() / 2.0, 0.0);
        Vec3 dir = center.subtract(me.getEyePosition()).normalize();
        double dot = Math.max(-1.0, Math.min(1.0, me.getLookAngle().dot(dir)));
        return Math.toDegrees(Math.acos(dot)) <= fov / 2.0;
    }

    /** Поворачивает голову и тело модели игрока, не трогая камеру. */
    private void applyVisual(LocalPlayer p, float yaw) {
        if (!visualInit) {
            renderYaw = p.yHeadRot;
            visualInit = true;
        }
        float next = renderYaw + Mth.wrapDegrees(yaw - renderYaw);
        p.yHeadRotO = renderYaw;
        p.yBodyRotO = renderYaw;
        p.yHeadRot = next;
        p.yBodyRot = next;
        renderYaw = next;
    }

    private void stopRotating(Minecraft mc) {
        if (!rotating) return;
        rotating = false;
        visualInit = false;
        if (mc.player != null) {
            sendRotation(mc, mc.player.getYRot(), mc.player.getXRot());
            mc.player.yHeadRot = mc.player.getYRot();
        }
    }

    private static void sendRotation(Minecraft mc, float yaw, float pitch) {
        if (mc.getConnection() == null || mc.player == null) return;
        mc.getConnection().send(new ServerboundMovePlayerPacket.Rot(
            yaw, pitch, mc.player.onGround(), mc.player.horizontalCollision));
    }
}
