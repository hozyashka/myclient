package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Движение по нажатым клавишам относительно взгляда. */
final class MoveUtil {
    private MoveUtil() {}

    static boolean hasInput(Minecraft mc) {
        return mc.options.keyUp.isDown() || mc.options.keyDown.isDown()
            || mc.options.keyLeft.isDown() || mc.options.keyRight.isDown();
    }

    /** Задаёт горизонтальную скорость (блоков за тик). Вертикаль не меняется. false - нет ввода. */
    static boolean horizontal(LocalPlayer me, Minecraft mc, double speed) {
        double f = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        double s = (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0);
        if (f == 0 && s == 0) return false;

        double yaw = Math.toRadians(me.getYRot());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        double dx = -sin * f + cos * s;
        double dz = cos * f + sin * s;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-4) return false;

        Vec3 v = me.getDeltaMovement();
        me.setDeltaMovement(dx / len * speed, v.y, dz / len * speed);
        return true;
    }
}
