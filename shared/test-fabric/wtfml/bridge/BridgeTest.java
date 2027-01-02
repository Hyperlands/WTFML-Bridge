package wtfml.bridge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.*;

/** 游戏类由真正的 Fabric Loader 加载，模组是编好的 jar，由 -Dfabric.addMods 带入，Mixin 真实生效。 */
class BridgeTest {
	private static Minecraft minecraft;

	@BeforeAll
	static void boot() throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		minecraft = Checks.fakeClient();
	}

	/** 原版发包代码在这个空壳连接上必抛空指针，抛了就是没被拦下。 */
	private static boolean type(String command) throws Exception {
		ClientPacketListener connection = Checks.bare(ClientPacketListener.class);
		try {
			connection.sendCommand(command);
			return true;
		} catch (NullPointerException e) {
			assertTrue(Arrays.stream(e.getStackTrace()).anyMatch(frame -> frame.getMethodName().equals("sendCommand")) && Arrays.stream(e.getStackTrace()).noneMatch(frame -> frame.getMethodName().equals("ask")), () -> "应死在原版发包代码里");
			return false;
		}
	}

	private static Options options() throws Exception {
		Options options = Checks.bare(Options.class);
		Checks.set(Options.class, options, "keyMappings", new KeyMapping[0]);
		for (int i = 0; i < 2; i++) try { options.load(); } catch (RuntimeException ignored) { } // 空壳没有设置文件，读到一半会抛
		return options;
	}

	@Test
	void 模组由addMods带入() {
		var mod = FabricLoader.getInstance().getModContainer("wtfml_bridge").orElseThrow();
		assertEquals(System.getProperty("fabric.addMods"), mod.getOrigin().getPaths().get(0).toString());
		assertEquals(System.getProperty("bridge.version"), mod.getMetadata().getVersion().getFriendlyString());
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "WTFML_BRIDGE_PORT", matches = ".+")
	void 界面文字() {
		Checks.texts(minecraft.getResourceManager());
	}

	/** 注入的方法名带加载器与模组前缀（`handler$…$wtfml_bridge$wtfml$frame`），所以只认结尾那一段。 */
	@Test
	void 帧时间Mixin已注入() {
		List<String> injected = Arrays.stream(Minecraft.class.getDeclaredMethods()).map(method -> method.getName()).filter(name -> name.contains("wtfml$")).toList();
		assertTrue(injected.stream().anyMatch(name -> name.endsWith("wtfml$frame")), "FrameMixin 应已注入 Minecraft.runTick：" + injected);
		assertTrue(injected.stream().anyMatch(name -> name.endsWith("wtfml$tick")), "原有的每刻注入还在：" + injected);
	}

	@Test
	void 中文名跟着资源重载() {
		Checks.chineseNamesFollowReload();
	}

	@Test
	void 配方() throws Exception {
		Checks.recipes();
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "WTFML_BRIDGE_PORT", matches = ".+")
	void 按键命令和通信() throws Exception {
		Checks.keysRegistered(options());
		Checks.commandCompletes();
		Checks.mismatchedJeiIsIgnored();
		Checks.wholeChain(minecraft, "fabric", BridgeTest::type);
	}

	@Test
	@DisabledIfEnvironmentVariable(named = "WTFML_BRIDGE_PORT", matches = ".+")
	void 不是启动器带起来的就什么都不做() throws Exception {
		assertEquals(0, options().keyMappings.length);
		assertFalse(type("wtf 活塞怎么做"));
		Checks.nothingRegistered();
	}
}
