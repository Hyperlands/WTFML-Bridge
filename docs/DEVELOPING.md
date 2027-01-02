# 开发文档

写给改这个模组、给它加版本，或者改启动器那一侧通信的人。模组让玩家在游戏里用 `/wtf <问题>` 提问，并把游戏里的真实数据交给启动器；作答和显示都在启动器。

首批五个目标：Fabric 26.2、1.21.1、1.20.1，NeoForge 1.21.1，Forge 1.20.1。编好的 jar 不提交进仓库，由 GitHub Release 发布。启动器在 [Hyperlands/WTFML](https://github.com/Hyperlands/WTFML)。

## 构建

```powershell
$env:JAVA_HOME = '<JDK 25 的目录>'
.\gradlew.bat build checkRelease
```

- `build` 编全部目标并跑测试，`checkRelease` 收齐发布件并核对清单。只编不测用 `releaseFiles`。
- 发布件在 `build/release/`：五个 jar 和 `index.json`。各目标的中间产物在 `build/<目标>/`。
- 一个 JDK 25 编全部目标，各目标按自己的 Java 版本输出（17、21、25）。
- 另需装 JDK 17 和 21：ModDevGradle 处理游戏文件时要用。Gradle 找不到时，用 `-Porg.gradle.java.installations.paths=<JDK 17 的目录>,<JDK 21 的目录>` 指给它。
- Gradle 由 wrapper 下载，堆上限 1 GB，各目标依次编。下载缓存跟随 `GRADLE_USER_HOME`。
- 同样的源码重编得到逐字节相同的 jar。jar 变了而源码没变，先查依赖版本和换行符（`.gitattributes` 已固定为 LF）。
- jar 文件名是 `wtfml-bridge-<加载器>-<Minecraft 版本>-<模组版本>.jar`。模组版本在 `gradle.properties`。

## 发布

改 `gradle.properties` 的 `version` 并提交，打 `v<版本>` 标签后推送。CI（`.github/workflows/build.yml`）核对标签与版本一致，构建、测试通过后建 GitHub Release，上传五个 jar 和 `index.json`。

`index.json` 是启动器下载模组用的清单，`files` 的键是 `<加载器>-<Minecraft 版本>`：

```json
{"protocol":1,"version":"1.0.1","files":{"fabric-1.21.1":{"name":"wtfml-bridge-fabric-1.21.1-1.0.1.jar","sha256":"…","size":43638}}}
```

启动器从最新 Release 取清单和 jar，按清单的 SHA-256 核对。新模组必须兼容旧启动器：通信约定保持 v1；要做不兼容的改动，先让启动器认得新的 `protocol`。

## 目录

| 路径 | 内容 |
| --- | --- |
| `shared/core/` | `Link`：连接、令牌、重连。只用 Java 8 和 Gson |
| `shared/game/` | `Bridge`（命令、按键、消息分发）、`GameData`（取数）、`JeiRecipes`、`Perf`（帧时间窗口与统计），全部目标共用，按 Java 17 写 |
| `shared/mc-26.2/`、`shared/mc-1.x/` | `Version`（各版本写法不同的部分，主要是取配方）和 `JeiSource`（JEI 入口） |
| `shared/mc-1.20.1/`、`shared/mc-1.21.1/` | `Entries`：两个版本的配方包装不同 |
| `shared/fabric/`、`shared/fabric-1.x/`、`shared/fabric-res/` | Fabric 的 Mixin、`Loader` 和元数据 |
| `shared/lang/` | 界面文字，中英各一份 |
| `shared/icon/` | 模组图标，全部目标共用 |
| `shared/test*/` | 测试，见下文 |
| `fabric-*/`、`neoforge-*/`、`forge-*/` | 各目标的 `build.gradle`；NeoForge 和 Forge 另有入口类与元数据 |

`Version`、`Loader`、`Entries`、`JeiSource` 在各目录里同名，每个目标只编进其中一份，由 `build.gradle` 里的 `code` 列表决定。

## 约定

- 没有 `WTFML_BRIDGE_PORT` 和 `WTFML_BRIDGE_TOKEN` 环境变量时什么都不做。`KeyMapping` 一构造就会登记，所以碰 `Bridge` 之前先判断 `Link.enabled()`。
- Mixin 注入失败只记日志，不拦游戏启动（`required` 为 false、`defaultRequire` 为 0）。出问题最多是没有这个功能。注入有没有生效由测试逐项验。
- 一帧一次的回调各加载器各走各的：Fabric 用 `FrameMixin`（注入 `Minecraft.runTick`，三个目标的签名一致），Forge 1.20.1 用 `TickEvent.RenderTickEvent` 的 START 相，NeoForge 1.21.1 用 `RenderFrameEvent.Pre`。
- **没有当前 GL 上下文时不要问 GL**：`glGetString` 之类在原生方法里直接让 JVM 崩，不是抛异常，`catch (Throwable)` 接不住。先用 `GL.getCapabilities() == null` 判这个线程有没有上下文。
- 不依赖 Fabric API。写了依赖，没装它的玩家会进不去游戏。
- `/wtf` 只认玩家自己输入的，发包前拦下。点击聊天链接或告示牌触发的命令由服务器写，照常发给服务器。NeoForge 会把聊天链接也交给客户端命令，入口类在鼠标点击期间不认 `/wtf`。
- Fabric 1.20.1 和 1.21.1 的按键分组要写进 `CATEGORY_SORT_ORDER`，漏了会在打开按键设置时崩溃。
- Forge 1.20.1 的 jar 要有 `pack.mcmeta`，漏了界面文字读不到，进游戏还会弹资源包损坏的警告。
- 默认配方要解析一千多个文件，在后台线程读，读完回主线程作答；每次连服读一次。
- JEI 只在它自己来加载 `JeiSource` 时才碰到。接口对不上时抛的是 `LinkageError`，接住后当作没有 JEI。

## 启动器怎么带上

启动器附带模组时不放进玩家的 `mods` 目录。玩家也可以自己装进 `mods`，这时启动器不再附带，只传端口和令牌。

| 加载器 | 参数 |
| --- | --- |
| Fabric | JVM 参数 `-Dfabric.addMods=<jar>`；已有同名参数时并成一条，用分号隔开 |
| Forge 1.20.1、NeoForge 1.21.1 | 游戏参数 `--fml.mavenRoots <根> --fml.mods wtfml:<文件名去掉 .jar>:<哈希>` |

附带时用同一份 jar，放在 `<根>/wtfml/<文件名去掉 .jar>/<哈希>/<文件名去掉 .jar>-<哈希>.jar`，`<哈希>` 是 jar 内容哈希的前 8 位。

Forge 1.20.1 连服时会把模组名单报给服务器，Fabric 和 NeoForge 不报。

## 通信约定 v1

启动器监听 `127.0.0.1` 的随机端口，每次启动游戏发一个令牌，端口和令牌由上面两个环境变量传给游戏。模组主动连，断了每 5 秒重连。一行一条 UTF-8 JSON，单行上限 1 MiB；不认识的 `type` 和字段忽略。

模组发给启动器：

| `type` | 字段 |
| --- | --- |
| `hello` | 首条。`protocol`（1）、`token`、`mod`、`minecraft`、`loader`（`fabric` / `forge` / `neoforge`）、`loaderVersion`、`keys` |
| `keys` | 玩家改键或换语言后发，刚启动语言表载好时也会补发一次。`keys` 含 `ask`、`prev`、`next`，值是游戏里显示的键名 |
| `ask` | `text`、`context`（`dimension`、`heldItem`、`offhandItem`，没有就不写） |
| `action` | `action`：`prev` / `next` |
| `result` | `id`、`ok`，成功给 `data`，失败给 `error` |

启动器发给模组：

| `type` | 字段 |
| --- | --- |
| `welcome` | `protocol`。模组收到之后才发玩家的内容 |
| `query` | `id`、`name`、`args`，见下 |
| `message` | `text`，在聊天栏显示一行本地提示 |

查询有四种，`limit` 最大 100：

- `context`：无参。除现场外还有版本、加载器、`multiplayer`、`language`、`jei`、`mods`。
- `items`：`text`、`limit`（默认 20）。按中文名、屏幕上的名字或 ID 找，完全相同的排前面。
- `recipes`：`item`、`mode`（`make` 怎么做，`use` 能做什么）、`limit`（默认 10）。返回 `recipes` 和 `complete`。给盔甲上纹饰只算纹饰模板的用途，不算材料和盔甲的；装了 JEI 时由 JEI 补在最后。铁砧上的修理和附魔不算做法。
- `perf`：`seconds`（窗口秒数，1–60，默认 10）。返回这一段时间的帧时间与几项现场设置，见下。

`perf` 的字段：

| 字段 | 说明 |
| --- | --- |
| `supported`、`sampling` | 恒为 `true` 与 `frame`：帧时间是一帧一帧记的 |
| `windowSeconds`、`frames`、`observedSeconds` | 请求的窗口、窗口内的帧数、实际覆盖的秒数 |
| `frameMs` | `avg` / `p95` / `max`，单位毫秒 |
| `fps` | `avg`，由平均帧时间换算 |
| `stutter.over50ms` | 超过 50 毫秒的帧数 |
| `series` | 按秒分格：`second`、`frames`、`frameMsAvg`、`frameMsMax`，最多 60 格 |
| `fpsCounter` | 游戏自己那个平滑过的帧率计数 |
| `renderer` | `vendor` / `renderer` / `version`（GL 上下文问出来的）；没有上下文时不给这一格 |
| `settings` | `renderDistance`、`simulationDistance`、`maxFps`、`vsync`、`graphics`、`particles` |
| `world` | `dimension`、`entities`、`chunks`、`blockEntities`；没进世界时不给这一格 |
| `memory` | `heapUsedMb`、`heapCommittedMb`、`heapMaxMb` |

不认识的查询名照旧回 `ok: false` 与一句原因，旧启动器与新模组、新启动器与旧模组都互相兼容。

药水、附魔书这类靠附加数据区分的物品共用一个 ID，`items` 找不到「力量药水」，`recipes` 也只按默认的那一种查。酿造只有装了 JEI 才查得到，从材料的 `use` 查，如 `minecraft:nether_wart`。

物品写成 `id`、`name`（玩家屏幕上的名字）、`zh`（中文名，游戏不是中文时才有）、`count`。来自 JEI 的配方数量为 1 时不写 `count`。每条配方：

| 字段 | 说明 |
| --- | --- |
| `id`、`type` | `type` 在 26.2 是展示类型，熔炉类一律 `minecraft:furnace`；1.21.1 和 1.20.1 是配方类型，如 `minecraft:smelting`。区分工作站看 `station` |
| `slots` | 逐格从左到右、从上到下，每格是可选物品的列表，最多 16 种，空格是空列表 |
| `width`、`height` | 只有有序合成才有。来自 JEI 的合成总是 3×3 |
| `result`、`results` | 产物。`results` 只有 JEI 给出多个产物时才有 |
| `station` | 工作站的名字。没装 JEI 时，1.21.1 和 1.20.1 的模组机器配方没有这一项 |
| `source` | 来自 JEI 时是 `jei`；`default` 是游戏或模组自带的默认配方，服务器可能改过 |
| `raw` | 取不出格子时给的原始 JSON，此时没有 `slots`。1.20.1 没有这一项 |

`complete` 为 false 表示服务器没把配方全给客户端。26.2 多人只发已解锁的配方，总是 false；这时从游戏和模组的 jar 里读默认配方来补：`make` 只在服务器和 JEI 都没给出时补；`use` 总是补，接在已有的后面，产物已经在结果里的跳过。1.21.1 和 1.20.1 会全部同步，只有一条都没收到时才是 false。

## 测试

`gradlew build` 包含测试。测试不开窗口，分带环境变量和不带两趟。`shared/test/` 的 `Checks` 五个目标共用。

- Fabric：JUnit 由真正的加载器启动，模组是编好的 jar，用 `-Dfabric.addMods` 带入。
- NeoForge 和 Forge：自带的 JUnit 环境按服务端加载，所以改在数据生成进程里跑，它按客户端加载模组。用的是编译输出目录，不是 jar。

覆盖模组加载、中英文字、中文名随资源重载更新、按键登记与排序、命令拦截与放行、改过的配方、26.2 只收到部分配方时用默认配方补、1.21.1 与 1.20.1 的配方经网络编解码后仍完整、通信全程和断线重连。

## 加一个版本

1. 在 `settings.gradle` 登记，照相近的目标建目录和 `build.gradle`，写 Minecraft、Java、加载器和 JEI 的版本。
2. 先直接用相近版本的 `shared/mc-*` 编一遍，只为编不过的地方新建目录。
3. 在 `shared/test-<版本>/` 写 `Worlds`：怎么加载数据包。
4. 跑 `gradlew build checkRelease`。清单按目标目录名自动收录，启动器按「加载器-版本」直接挑，不用登记。同时更新 README 的支持版本表。

26.x 每个小版本之间都有不兼容改动，每个小版本要单独编。

## 进游戏实测

五个目标都在真窗口里测过（2026-12-27，单人，空 mods 与只装 JEI 各一遍；Fabric 26.2 另测约 90 个模组的整合包；Fabric 26.2 和 1.20.1 另测连本机原版服务端）：进世界、预填与补全、中文输入、按键与改键、三种查询、断线提示与重连、`/wtf` 不发给服务器。NeoForge 和 Forge 1.20.1 另测了点击聊天里的 `/wtf` 链接不会提问。

默认键（`` ` ``、`;`、`'`）在上述整合包里按过，没有触发别的模组。26.2 连原版服务端、没装 JEI 时，未解锁的配方由默认配方补上，模组 jar 里的也读得到，第一次读取时画面没有明显停顿。

已知限制：

| 现象 | 说明 |
| --- | --- |
| 26.2 以前，输入法处在中文状态时按键没反应 | 原版的 `T`、`E` 也一样，按 Shift 切到英文就恢复。26.2 的游戏自己会在游玩时关掉输入法 |
| 别的模组占了同一个键 | Tweakeroo 这类自带热键系统的模组会先截走按键，原版按键设置页也看不出冲突。改我们的键位即可 |
| 26.2 多人时，补上的默认配方可能和服务器的不同 | 服务器没发的无从核对，带 `source: "default"`，`complete` 为 false |
