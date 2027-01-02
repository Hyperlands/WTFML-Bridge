package wtfml.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Arrays;

/**
 * 帧时间：每帧把「这一帧花了多久」记进环形缓冲，查询时按窗口（默认 10 秒）算统计。
 *
 * 记的是相邻两次 {@link #frame()} 之间的纳秒数，不依赖游戏自己的帧率计数；一帧一记，
 * 所以「超过 50 毫秒的帧」这种卡顿数得出来。各加载器怎么拿到「一帧一次」的回调在
 * {@code Bridge.frame()} 的调用处（Fabric 用 Mixin，Forge / NeoForge 用各自的渲染事件）。
 */
final class Perf {
	/** 缓冲够放两分钟 60 帧；查询最多看 60 秒，再多也不需要。 */
	private static final int CAPACITY = 8192;
	static final int DEFAULT_WINDOW_SECONDS = 10;
	static final int MAX_WINDOW_SECONDS = 60;
	/** 一帧超过 50 毫秒算一次卡顿（与启动器那一侧的口径一致）。 */
	private static final long STUTTER_NANOS = 50_000_000L;
	private static final long SECOND_NANOS = 1_000_000_000L;

	/** 每帧的结束时刻与时长，都按写入顺序循环。 */
	private static final long[] ends = new long[CAPACITY];
	private static final long[] durations = new long[CAPACITY];
	private static int head = 0;
	private static int size = 0;
	private static long last = 0;

	private Perf() { }

	/** 每帧调用一次（渲染线程）。第一帧只记时刻，不产生时长。 */
	static void frame() {
		long now = System.nanoTime();
		if (last != 0) {
			ends[head] = now;
			durations[head] = now - last;
			head = (head + 1) % CAPACITY;
			if (size < CAPACITY) size++;
		}
		last = now;
	}

	/** 丢掉已记的帧（换世界、重连之后调用，避免把上一段的帧算进来）。 */
	static void reset() {
		head = 0;
		size = 0;
		last = 0;
	}

	/** 窗口内的帧统计；一帧都没有时返回 null。 */
	static JsonObject window(int seconds) {
		if (size == 0) return null;
		int window = Math.max(1, Math.min(MAX_WINDOW_SECONDS, seconds));
		long newest = ends[(head - 1 + CAPACITY) % CAPACITY];
		long from = newest - window * SECOND_NANOS;
		long[] kept = new long[size];
		long[] keptEnds = new long[size];
		int count = 0;
		for (int i = 0; i < size; i++) {
			int index = (head - size + i + CAPACITY) % CAPACITY; // 从最旧到最新
			if (ends[index] < from) continue;
			kept[count] = durations[index];
			keptEnds[count] = ends[index];
			count++;
		}
		if (count == 0) return null;

		long sum = 0;
		long max = 0;
		int stutter = 0;
		for (int i = 0; i < count; i++) {
			sum += kept[i];
			if (kept[i] > max) max = kept[i];
			if (kept[i] > STUTTER_NANOS) stutter++;
		}
		long[] sorted = Arrays.copyOf(kept, count);
		Arrays.sort(sorted);
		double avgNanos = sum / (double) count;
		double p95Nanos = sorted[Math.max(0, Math.min(count - 1, (int) Math.ceil(count * 0.95) - 1))];

		JsonObject json = new JsonObject();
		json.addProperty("windowSeconds", window);
		json.addProperty("frames", count);
		json.addProperty("observedSeconds", round(millis(keptEnds[count - 1] - keptEnds[0]) / 1000.0, 2));
		JsonObject frameMs = new JsonObject();
		frameMs.addProperty("avg", round(millis(avgNanos), 2));
		frameMs.addProperty("p95", round(millis(p95Nanos), 2));
		frameMs.addProperty("max", round(millis(max), 2));
		json.add("frameMs", frameMs);
		JsonObject fps = new JsonObject();
		fps.addProperty("avg", round(1_000_000_000.0 / avgNanos, 1));
		json.add("fps", fps);
		JsonObject stutters = new JsonObject();
		stutters.addProperty("over50ms", stutter);
		json.add("stutter", stutters);

		// 按秒分格：每格给这一秒里的帧数、平均与最长帧时间，fps 由平均帧时间换算
		JsonArray series = new JsonArray();
		long start = keptEnds[0];
		long bucketSum = 0;
		long bucketMax = 0;
		int bucketFrames = 0;
		int bucketIndex = 0;
		for (int i = 0; i < count; i++) {
			int index = (int) ((keptEnds[i] - start) / SECOND_NANOS);
			if (index != bucketIndex) {
				series.add(bucket(bucketIndex, bucketFrames, bucketSum, bucketMax));
				bucketIndex = index;
				bucketSum = 0;
				bucketMax = 0;
				bucketFrames = 0;
				if (series.size() >= MAX_WINDOW_SECONDS) break;
			}
			bucketSum += kept[i];
			if (kept[i] > bucketMax) bucketMax = kept[i];
			bucketFrames++;
		}
		if (bucketFrames > 0 && series.size() < MAX_WINDOW_SECONDS) {
			series.add(bucket(bucketIndex, bucketFrames, bucketSum, bucketMax));
		}
		json.add("series", series);
		return json;
	}

	private static JsonObject bucket(int second, int frames, long sum, long max) {
		JsonObject json = new JsonObject();
		json.addProperty("second", second);
		json.addProperty("frames", frames);
		json.addProperty("frameMsAvg", round(millis(sum / (double) frames), 2));
		json.addProperty("frameMsMax", round(millis(max), 2));
		return json;
	}

	private static double millis(double nanos) {
		return nanos / 1_000_000.0;
	}

	private static double round(double value, int digits) {
		double scale = Math.pow(10, digits);
		return Math.round(value * scale) / scale;
	}

	/** 堆内存（MB），与版本无关。 */
	static JsonObject memory() {
		Runtime runtime = Runtime.getRuntime();
		long used = runtime.totalMemory() - runtime.freeMemory();
		JsonObject json = new JsonObject();
		json.addProperty("heapUsedMb", used / (1024 * 1024));
		json.addProperty("heapCommittedMb", runtime.totalMemory() / (1024 * 1024));
		json.addProperty("heapMaxMb", runtime.maxMemory() / (1024 * 1024));
		return json;
	}

	/** 显卡与驱动（渲染线程上问 GL；这个线程没有上下文时返回 null）。 */
	static JsonObject renderer() {
		try {
			// 没有当前 GL 上下文时问 GL 不是抛异常，是 JVM 直接崩（原生方法里 abort）。
			// LWJGL 自己用这份能力表判「这个线程有没有上下文」，先问它。
			if (org.lwjgl.opengl.GL.getCapabilities() == null) return null;
			String vendor = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VENDOR);
			String renderer = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER);
			String version = org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_VERSION);
			if (renderer == null || renderer.isEmpty()) return null;
			JsonObject json = new JsonObject();
			json.addProperty("vendor", String.valueOf(vendor));
			json.addProperty("renderer", renderer);
			json.addProperty("version", String.valueOf(version));
			return json;
		} catch (Throwable e) {
			return null; // 没有 GL 上下文（标题界面之前、测试环境）：这一格不给
		}
	}
}
