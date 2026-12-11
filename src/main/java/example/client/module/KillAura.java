package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Атакует ближайшего игрока в радиусе, когда кулдаун оружия восстановился. */
public class KillAura extends Module {
    public double range = 3.5;
    private final AutoSwap autoSwap;

    public KillAura(AutoSwap autoSwap) {
        super("KillAura");
        this.autoSwap = autoSwap;
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (mc.player.getAttackStrengthScale(0f) < 0.95f) return;

        Player target = null;
        double best = range * range;
        for (Player p : mc.level.players()) {
            if (p == mc.player || !p.isAlive()) continue;
            double d = mc.player.distanceToSqr(p);
            if (d < best) { best = d; target = p; }
        }
        if (target == null) return;

        if (autoSwap.isEnabled()) autoSwap.swapToBest(mc);

        Vec3 diff = target.getEyePosition().subtract(mc.player.getEyePosition());
        double flat = Math.sqrt(diff.x * diff.x + diff.z * diff.z);
        mc.player.setYRot((float) (Math.toDegrees(Math.atan2(diff.z, diff.x)) - 90.0));
        mc.player.setXRot((float) -Math.toDegrees(Math.atan2(diff.y, flat)));

        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }
}
