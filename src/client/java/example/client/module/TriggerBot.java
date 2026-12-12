package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/**
 * Бьёт игрока, на которого наведён прицел. Как и KillAura: только критами
 * и ровно один удар за прыжок.
 */
public class TriggerBot extends Module {
    private final AutoSwap autoSwap;
    private boolean hitThisJump;

    public TriggerBot(AutoSwap autoSwap) {
        super("TriggerBot");
        this.autoSwap = autoSwap;
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        LocalPlayer me = mc.player;

        // Приземлились: в следующем прыжке снова можно ударить один раз
        if (me.onGround()) hitThisJump = false;

        if (!(mc.hitResult instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof Player target) || !target.isAlive()) return;
        if (me.getAttackStrengthScale(0f) < 0.95f) return;
        if (hitThisJump || !canCrit(me)) return;

        if (autoSwap.isEnabled()) autoSwap.swapToBest(mc);
        mc.gameMode.attack(me, target);
        me.swing(InteractionHand.MAIN_HAND,
            me.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
        hitThisJump = true;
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
}
