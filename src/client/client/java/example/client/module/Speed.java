package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** Ускоряет бег. Множитель относительно скорости спринта. */
public class Speed extends Module {
    private final NumSetting multiplier = num("Multiplier", 1.3, 1.0, 3.0, 0.1);

    public Speed() { super("Speed"); }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null || me.isInWater() || me.onClimbable()) return;
        MoveUtil.horizontal(me, mc, 0.28 * multiplier.value);
    }
}
