package com.fhfelipefh.testmcp.client.mixin;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void testmcp$onKey(long window, int action, KeyEvent event, CallbackInfo callback) {
        TestMcpRuntime runtime = TestMcpRuntime.get();
        if (runtime == null) {
            return;
        }
        if (runtime.handleKey(event, action)) {
            callback.cancel();
        } else {
            runtime.humanInput();
        }
    }
}
