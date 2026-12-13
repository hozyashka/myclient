package example.client.module;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Выбирает в хотбаре предмет с максимальным уроном. Вызывается из KillAura. */
public class AutoSwap extends Module {
    public AutoSwap() { super("AutoSwap"); }

    public void swapToBest(Minecraft mc) {
        var inv = mc.player.getInventory();
        int best = inv.getSelectedSlot();
        double bestScore = score(inv.getItem(best));
        for (int i = 0; i < 9; i++) {
            double s = score(inv.getItem(i));
            if (s > bestScore) { bestScore = s; best = i; }
        }
        inv.setSelectedSlot(best);
    }

    private static double score(ItemStack stack) {
        double d = 0;
        ItemAttributeModifiers mods = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
            if (e.attribute().is(Attributes.ATTACK_DAMAGE) && e.slot().test(EquipmentSlot.MAINHAND)) {
                d += e.modifier().amount();
            }
        }
        return d;
    }
}
