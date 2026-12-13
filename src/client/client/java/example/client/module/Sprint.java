package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Автоспринт при движении вперёд. Спринт мешает критам (в ванили крит без спринта). */
public class Sprint extends Module {
    public Sprint() { super("Sprint"); }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null) return;
        if (mc.options.keyUp.isDown() && !me.isUsingItem() && !me.horizontalCollision
                && !me.isShiftKeyDown() && me.getFoodData().getFoodLevel() > 6) {
            me.setSprinting(true);
        }
    }
}
