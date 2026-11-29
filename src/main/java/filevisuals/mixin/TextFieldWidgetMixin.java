package filevisuals.mixin;

import filevisuals.Streamer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Меняется только то, что нарисовано в поле чата. Сам текст и отправка не меняются.
@Mixin(TextFieldWidget.class)
public class TextFieldWidgetMixin {
    @Inject(method = "format", at = @At("HEAD"), cancellable = true)
    private void filevisuals$hidePassword(String part, int firstIndex, CallbackInfoReturnable<OrderedText> cir) {
        if (!(MinecraftClient.getInstance().currentScreen instanceof ChatScreen)) return;
        String shown = Streamer.mask(((TextFieldWidget) (Object) this).getText(), part, firstIndex);
        if (shown != null) cir.setReturnValue(OrderedText.styledForwardsVisitedString(shown, Style.EMPTY));
    }
}
