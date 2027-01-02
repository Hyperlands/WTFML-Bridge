package wtfml.bridge;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "wtfml_bridge", dist = Dist.CLIENT)
public final class NeoForgeEntry {
	private static boolean clicking;

	public NeoForgeEntry(IEventBus bus) {
		if (!Link.enabled()) return;
		bus.addListener(RegisterKeyMappingsEvent.class, event -> Bridge.KEYS.forEach(key -> {
			key.setKeyConflictContext(KeyConflictContext.IN_GAME);
			event.register(key);
		}));
		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> {
			clicking = false; // 点击被别的模组取消时没有 Post，在这里兜住
			Bridge.tick(Minecraft.getInstance());
		});
		// 一帧一次：帧时间量的是相邻两帧的间隔
		NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> Bridge.frame());
		// NeoForge 会把点击聊天链接触发的命令也交给客户端命令。那是服务器写的内容，点击期间不认，照常发给服务器
		NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Pre.class, event -> clicking = true);
		NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Post.class, event -> clicking = false);
		NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class,
				event -> event.getDispatcher().register(Bridge.<CommandSourceStack>command().requires(source -> !clicking)));
	}
}
