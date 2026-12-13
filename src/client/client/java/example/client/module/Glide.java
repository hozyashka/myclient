package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Медленное падение: ограничивает скорость падения в воздухе. */
public class Glide extends Module {
    private final NumSetting fallSpeed = num("Fall speed", 0.05, 0.01, 0.2, 0.01);

    public Glide() { super("Glide"); }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null || me.onGround() || me.isInWater() || me.onClimbable()) return;
        Vec3 v = me.getDeltaMovement();
        if (v.y < -fallSpeed.value) {
            me.setDeltaMovement(v.x, -fallSpeed.value, v.z);
        }
    }
}
