package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

/** Бьёт игрока, на которого наведён прицел, когда оружие заряжено. */
public class TriggerBot extends Module {
    private final AutoSwap autoSwap;

    public TriggerBot(AutoSwap autoSwap) {
        super("TriggerBot");
        this.autoSwap = autoSwap;
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        if (!(mc.hitResult instanceof EntityHitResult hit)) return;
        if (!(hit.getEntity() instanceof Player target) || !target.isAlive()) return;
        if (mc.player.getAttackStrengthScale(0f) < 0.95f) return;

        if (autoSwap.isEnabled()) autoSwap.swapToBest(mc);
        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND,
            mc.player.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), true);
    }
}
