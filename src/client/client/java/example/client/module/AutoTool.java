package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** При ломании блока выбирает в хотбаре самый быстрый инструмент. */
public class AutoTool extends Module {
    public AutoTool() { super("AutoTool"); }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) return;
        if (!mc.options.keyAttack.isDown()) return;
        if (!(mc.hitResult instanceof BlockHitResult hit)) return;

        BlockState state = mc.level.getBlockState(hit.getBlockPos());
        if (state.isAir()) return;

        Inventory inv = mc.player.getInventory();
        int best = inv.getSelectedSlot();
        float bestSpeed = inv.getItem(best).getDestroySpeed(state);
        for (int i = 0; i < 9; i++) {
            float s = inv.getItem(i).getDestroySpeed(state);
            if (s > bestSpeed + 0.01f) {
                bestSpeed = s;
                best = i;
            }
        }
        inv.setSelectedSlot(best);
    }
}
