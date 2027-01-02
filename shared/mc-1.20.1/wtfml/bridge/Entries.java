package wtfml.bridge;

import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;

/** 1.20.1：配方自己带着 id。 */
final class Entries {

	/** 以玩家为中心、渲染距离内的方块实体数；没有玩家时回 -1。 */
	static int blockEntities(Minecraft minecraft, ClientLevel level) {
		LocalPlayer player = minecraft.player;
		if (player == null) return -1;
		int radius = minecraft.options == null ? 12 : Math.max(2, Math.min(32, minecraft.options.renderDistance().get()));
		int centerX = player.getBlockX() >> 4;
		int centerZ = player.getBlockZ() >> 4;
		int count = 0;
		for (int x = centerX - radius; x <= centerX + radius; x++) {
			for (int z = centerZ - radius; z <= centerZ + radius; z++) {
				LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
				if (chunk != null) count += chunk.getBlockEntities().size();
			}
		}
		return count;
	}

	static Recipe<?> recipe(Recipe<?> entry) {
		return entry;
	}

	static String id(Recipe<?> entry) {
		return entry.getId().toString();
	}

	/** 这个版本的配方转不回 JSON，没有格子信息又没装 JEI 时拿不到。 */
	static JsonObject raw(Recipe<?> recipe, Item item, boolean use, RegistryAccess registries) {
		return null;
	}
}
