# Linux Native Image 的模块隔离研究

调查日期：2026-12-04。范围：只读源码/缓存及 primary source；未安装、未构建、未解析依赖、未运行 Native Image。

## 结论

推荐先新增 `graal-app`（`jvm/app`）承载 Graal 启动、AWT 窗口宿主、metadata 和必要的 substitution，依赖现有 `shared-ui`、`data`、`contracts`。先保留 AWT，以配置适配依赖；不用复制业务/UI，也不用把现有 internal 改成 public。

这是“有源码依据的候选方案”，不是已编译验证的方案。最大未知仍是所选 Graal/NIK 与 Compose 1.13.0 / Skiko 0.156.1 的运行时兼容性，另见桌面运行时研究票。

## 已核实的接入点与边界

| 部分 | 本地事实 | 对隔离方案的含义 |
|---|---|---|
| UI 入口 | `WeiSomeApp`、`WeiSomeAppRoot` 均 public | 新宿主直接调用，保持页面/导航代码不动 |
| 窗口动作 | `WindowControls` public，使用回调 | 新宿主可以提供关闭、最小化和最大化行为 |
| UI DI | `uiModule` public，显式工厂定义 ViewModel | 可原样加载，无须跨模块访问 UI 内部控件 |
| 数据 DI | `platformDataModule` public | 可原样加载内部仓储/Storage，而不是新 module 逐个构造它们 |
| 旧窗口宿主 | `WeiSomeApplication` internal、`WeiSomeWindow` private；WindowBounds 帮助方法 internal | 新 module 不能直接调用旧宿主；新建少量宿主/窗口转换代码，或以后另行决定共享窗口边界 |
| Room | 默认数据库工厂通过 Class.forName + 无参构造反射；本地已生成 WeisomeDatabase_Impl | 首选外置 reflection 注册；无需修改平台 DI |
| SQLite | 驱动从 natives/<平台>/资源提取并 System.load | 在 Graal 产物声明 JNI/资源和库布局，不能以 sqlite-jdbc 的元数据替代 |
| DataStore | settingsDataStore internal，显式 PreferencesSerializer + OkioStorage | 通过原 public DI 复用，不需要新 module 直接访问该属性；运行时仍需实测 |
| Compose 资源 | shared-ui 配置 exposedAccessors=true；资源读取走 ClassLoader | 新宿主可用公开 Res，Native Image 必须保留 composeResources 和其他实际资源 |
| 标题栏 | shared-ui JVM actual 内含 LocalAwtWindow / WindowDraggableArea | 保留 AWT 可以复用；替换为 Tao/JWM 不能只改新入口就保证原交互不变 |

源码依据：

- [共享 UI 入口](../../../shared-ui/src/com/rocybyte/weisome/ui/WeiSomeApp.kt)、[组合根](../../../shared-ui/src/com/rocybyte/weisome/ui/WeiSomeAppRoot.kt)、[窗口动作](../../../shared-ui/src/com/rocybyte/weisome/widget/WindowControls.kt)。
- [UI DI](../../../shared-ui/src/com/rocybyte/weisome/di/UiModule.kt)、[数据 DI](../../../data/src@jvm/com/rocybyte/weisome/di/PlatformDataModule.jvm.kt)、[DataStore 构造](../../../data/src@jvm/com/rocybyte/weisome/storage/window/WindowSettingsDataStore.jvm.kt)。
- [旧窗口](../../../jvm-app/src/com/rocybyte/weisome/Window.kt)、[窗口范围](../../../jvm-app/src/com/rocybyte/weisome/WindowBounds.kt)、[AWT 拖动实现](../../../shared-ui/src@jvm/com/rocybyte/weisome/widget/PlatformWindowDraggableArea.jvm.kt)。
- [Kotlin 官方可见性规则](https://kotlinlang.org/docs/visibility-modifiers.html)：internal 仅模块内可见；相同 package 不能跨越此限制。

## 候选结构

```text
graal-app (new jvm/app)
  src/.../graal/Main.kt            Graal 初始化及 DI
  src/.../graal/LinuxWindow.kt     独立 AWT 宿主；只写平台差异
  resources/META-INF/native-image/...   JNI / reflection / resource 配置
  native-image/                   构建参数、动态库清单、必要的替换实现
  -> shared-ui                    保留原 UI、导航及 ViewModel
  -> data                         原平台数据 DI 与生成数据库实现
  -> contracts                    平台接口与状态类型
```

`native-image/` 是规划目录，不代表工具链自带任务。构建配置仍使用已知的 `product: jvm/app`、模块相对依赖、Compose 启用和独立 mainClass；Native Image 阶段由新增脚本显式调用用户安装的工具。不应把 Kotlin/Native product 当成 JVM Native Image。

暂不引入新的多层 graal-platform/graal-runtime 模块：一个 module 足以容纳首次实验，重复使用后再拆分。

## 数据层的最小适配

优先保留现有 `platformDataModule`，为 `com.rocybyte.weisome.storage.article.WeisomeDatabase_Impl` 无参构造声明反射可达性。生成文件存在于本地 `build/generated/data/jvm/src/ksp/kotlin/.../WeisomeDatabase_Impl.kt`，但它是构建产物，不应编辑或提交。

若反射路径出现实际问题，可在新 module 加一个 Koin override，替换 public `WeisomeDatabase` 定义，用 Room 的 `factory` 参数显式构造公开生成实现，继续复用其他原定义。该候选需要验证模块加载顺序和生成实现是否作为公共 API 使用；优先级低于 metadata。Koin 4.2.2 源码提供 allowOverride 和 loadModules 的覆盖支持。不能试图从新 module 重新构造 internal ArticleRepository/Storage，也不建议用 Java 绕过 Kotlin internal。

本地依赖源证据（已缓存，无下载）：

- `~/.cache/JetBrains/Kotlin/.m2.cache/androidx/room3/room3-runtime-jvm/3.0.3/room3-runtime-jvm-3.0.3-sources.jar`：`jvmMain/androidx/room3/Room.jvm.kt` 的 databaseBuilder 有 factory 默认参数；`jvmAndAndroidMain/androidx/room3/util/KClassUtil.jvmAndAndroid.kt` 使用 Class.forName / getDeclaredConstructor。
- `~/.cache/JetBrains/Kotlin/.m2.cache/io/insert-koin/koin-core-jvm/4.2.2/koin-core-jvm-4.2.2-sources.jar`：`commonMain/org/koin/core/KoinApplication.kt`、`Koin.kt` 和 `registry/InstanceRegistry.kt`。
- `~/.cache/JetBrains/Kotlin/.m2.cache/androidx/sqlite/sqlite-bundled-jvm/2.7.1/sqlite-bundled-jvm-2.7.1-sources.jar`：`jvmMain/androidx/sqlite/driver/bundled/NativeLibraryLoader.jvm.kt`。

这几项说明应用侧有适配接点，不证明全套 DataStore/Room/SQLite 已通过 Native Image 验证。

## 构建与专用源码路径

当前 wrapper 锁定 Kotlin Toolchain 0.14.1，project.yaml 显式枚举模块；新增模块通常需要在该列表添加一行。[project.yaml 官方参考](https://kotlin-toolchain.org/latest/reference/project/)

现有 `src@jvm` / `src@wasmJs` 是按编译平台选择；Graal Native Image 的输入仍为 JVM 字节码，因此不能假定 `src@graal` 是合法平台或会自动替换 `src@jvm`。也不能把同 FQN 的类放到新 module 就称为 override——它会产生重复类/类路径顺序风险。

官方迁移文档说明源目录布局有约定，任意自定义 srcDir 不支持直接照搬；官方模块参考没有给出一个已核实的“只为 Graal 排除几个现有源文件”开关。因此本研究不建议立即依赖源码过滤方案，也不编造 YAML。若以后必须替换 shared-ui 的 JVM actual，就需要另开工具链源码组合调查票，或以新模块/独立构建明确生成选择后的输入。[迁移文档](https://kotlin-toolchain.org/latest/getting-started/migrating-from-gradle/)

latest 文档列出 `settings.jvm.mainClass`、JDK selectionMode=javaHome 等能力；0.14 文档地址当前无法读取，不能只凭 latest 保证所有字段已在 0.14.1 实现。新模块最小配置优先照现有 jvm-app；工具链防下载的确切开关要在实现前核实本地 0.14.1 schema。[模块参考](https://kotlin-toolchain.org/latest/reference/module/)

现有 package-linux.sh 可以参考依赖收集策略，但不要直接执行它：其会构建、运行 AOT 训练和打包，存在依赖/工具链下载可能。新增 Graal 脚本应独立输出目录，不覆盖原 build/package/input 和 AOT 基线缓存。

## 是否必须修改现有内容

- 已确定的最少配置接入：project.yaml 注册 graal-app；这不涉及现有功能行为。
- 新增文件：module.yaml、入口/窗口宿主、metadata、必要替换实现、新构建脚本及说明。
- 当前未发现必须修改的现有功能源码；不能承诺之后实测不会暴露这种要求。
- 若坚持整个项目连 project.yaml 都不改：可进一步研究独立项目构建/只消费已有 JAR，但其解析与资源收集更繁琐，不作为首选。
- 不建议增加 jvm-app 作为 graal-app 的模块依赖：旧宿主本来不可见，应用模块作为依赖的构建支持未验证；明确依赖 library 模块更稳妥。

## 后续验证与停止条件

先锁定保留 AWT 的具体工具链和补丁来源；用户安装后，新增最小宿主先显示共享 UI，验证字体、输入法、菜单、剪贴板、透明窗口，再接文章保存/重开和窗口恢复。既不能只看 native-image 编译通过，也不能用无边框/拖动失效的非 AWT 后端替代品宣布完成。

如必须大量复制窗口外的业务/UI、改写 shared-ui actual 或维护 Compose/Skiko fork，应停止扩大代码改动，带证据回到路线选择票。
