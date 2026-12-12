package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Полёт: WASD - движение, пробел - вверх, Shift - вниз. */
public class Fly extends Module {
    private final NumSetting speed = num("Speed", 1.0, 0.2, 5.0, 0.1);

    public Fly() { super("Fly"); }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer me = mc.player;
        if (me == null) return;

        double vy = 0.0;
        if (mc.options.keyJump.isDown()) vy = 0.2 * speed.value;
        else if (mc.options.keyShift.isDown()) vy = -0.2 * speed.value;

        Vec3 v = me.getDeltaMovement();
        me.setDeltaMovement(v.x, vy, v.z);
        if (!MoveUtil.horizontal(me, mc, 0.28 * speed.value)) {
            me.setDeltaMovement(0.0, vy, 0.0);
        }
        me.fallDistance = 0.0;
    }
}
