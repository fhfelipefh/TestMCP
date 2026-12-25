package com.fhfelipefh.testmcp.client.mixin;

import com.fhfelipefh.testmcp.client.TestMcpRuntime;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Inject(method = "onButton", at = @At("HEAD"))
    private void testmcp$onButton(long window, MouseButtonInfo info, int action, CallbackInfo callback) {
        testmcp$interrupt();
    }

    @Inject(method = "onScroll", at = @At("HEAD"))
    private void testmcp$onScroll(long window, double horizontal, double vertical, CallbackInfo callback) {
        testmcp$interrupt();
    }

    private static void testmcp$interrupt() {
        TestMcpRuntime runtime = TestMcpRuntime.get();
        if (runtime != null) {
            runtime.humanInput();
        }
    }
}
