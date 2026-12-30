# WTFML Companion

<img src="shared/icon/icon.png" width="128" alt="WTFML Companion icon">

The client-side mod behind "In-game questions" in the [WTFML launcher](https://hyperlands.github.io/wtfml/). Type `/wtf <question>` in game; the mod passes the question and live game data to the launcher, which answers it and shows the answer.

## Usage

- The WTFML launcher is required. Without it the mod does nothing.
- In the launcher, turn on **In-game questions** under **Settings › Agent**. The launcher can supply the mod itself, or you can put the jar in `mods` yourself.
- The mod only connects to the launcher on `127.0.0.1`. The launcher sends your question and game context to the model service you configured.
- Fabric API is not needed. JEI is optional and adds more recipes.

## Supported versions

| Loader | Minecraft |
| --- | --- |
| Fabric | 26.2, 1.21.1, 1.20.1 |
| NeoForge | 1.21.1 |
| Forge | 1.20.1 |

## Building

With JDK 25 in `JAVA_HOME`, and JDK 17 and 21 also installed where Gradle can find them (used by the NeoForge and Forge build plugin):

```
./gradlew build checkRelease
```

The jars and `index.json` are written to `build/release/`. See [docs/DEVELOPING.md](docs/DEVELOPING.md) (in Chinese).

## License

[GPL-3.0](LICENSE)

---

## 中文

[WTFML 启动器](https://hyperlands.github.io/wtfml/)「游戏内提问」功能的客户端模组。在游戏中输入 `/wtf <问题>`，模组把问题和游戏里的实时数据交给启动器，由启动器作答并显示。

### 使用

- 需要配合 WTFML 启动器使用，单独安装不起作用。
- 在启动器「设置 › 智能体」中打开「游戏内提问」。模组可由启动器附带，也可自行放入 `mods`。
- 模组只连接本机 `127.0.0.1` 上的启动器。问题与现场信息由启动器发给你配置的模型服务。
- 不需要 Fabric API。JEI 可选，装了能查到更多配方。

### 支持的版本

| 加载器 | Minecraft |
| --- | --- |
| Fabric | 26.2、1.21.1、1.20.1 |
| NeoForge | 1.21.1 |
| Forge | 1.20.1 |

### 构建

`JAVA_HOME` 指向 JDK 25，另装 Gradle 能找到的 JDK 17 和 21（NeoForge 和 Forge 的构建插件要用），运行 `./gradlew build checkRelease`，产物在 `build/release/`。开发文档见 [docs/DEVELOPING.md](docs/DEVELOPING.md)。

### 许可证

[GPL-3.0](LICENSE)
