package example.client.mixin;

import example.client.gui.HudRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Перемещение HUD в чате. Кнопка мыши в самой игре при открытом чате не
 * фиксируется, поэтому клики и координаты берутся прямо из экрана чата.
 * require = 0: если метод в этой версии называется иначе, игра не падает,
 * просто остаётся редактор позиций (Edit positions в настройках HUD).
 */
@Mixin(ChatScreen.class)
public class ChatScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void hud$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (HudRenderer.chatClick(event.x(), event.y(), event.button())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void hud$mouse(GuiGraphicsExtractor g, int mx, int my, float delta, CallbackInfo ci) {
        HudRenderer.chatMouse(mx, my);
    }
}
