package wtfml.bridge.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wtfml.bridge.Bridge;
import wtfml.bridge.Link;

/** 一帧一次：`runTick` 是主循环每一帧都会走的那一步（三个 Fabric 目标的签名一致）。 */
@Mixin(Minecraft.class)
abstract class FrameMixin {
	@Inject(method = "runTick", at = @At("HEAD"))
	private void wtfml$frame(boolean renderLevel, CallbackInfo ci) {
		if (Link.enabled()) Bridge.frame();
	}
}
