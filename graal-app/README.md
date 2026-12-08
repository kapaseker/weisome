# Native Image 打包

正式 Native 镜像直接使用原 `jvm-app` 的源码、JAR 和 `com.rocybyte.weisome.MainKt` 入口。此目录仅保存构建配置、打包和测试，不再注册为 Kotlin 模块；不复制窗口宿主，不修改业务、UI 或原 JVM 打包流程；GitHub Release 额外提供下述 Native 构建。

## 三个发布脚本

| 文件 | 职责 |
|---|---|
| build-linux.py | 离线检查/构建原应用、收集运行依赖、编译 Native Image，最后调用归档打包器 |
| package-linux.py | 校验构建输入，生成运行目录、DEB、tar.xz 和校验值 |
| launcher-linux.sh | 随产物运行，按自身位置设置 java.home 和原生库路径 |

完整构建：

```bash
python3 graal-app/build-linux.py
```

需要本机已有项目固定版本的 Kotlin CLI/依赖、JDK 25、BellSoft NIK、bubblewrap、Python 3.12+、binutils/dpkg-dev、dpkg-deb 和 tar。缺项会停止，不会自动安装或下载。构建中的 Kotlin CLI 被物理断网，只开放明确的项目/临时目录和已有缓存写入。

可通过 GRAALVM_HOME 指定已有 NIK，KOTLIN_CLI_JAVA_HOME 指定已有编译 JDK，KOTLIN_SHARED_CACHE 指定现有缓存。默认 NIK 路径为 `/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25`。发布镜像固定使用 -O2、-march=compatibility、4个编译线程和8GiB构建堆。

## 产物及安装身份

版本读取 `jvm-app/module.yaml` 的 publishing.version，由发布 CI 从 tag 注入；普通本地构建使用 `0.0.0`。输出位于 build/graal-app：

- distribution/WeiSome-native/：可搬移运行目录。
- out/weisome-<版本>-linux-native-amd64.tar.xz：免安装归档。
- out/weisome-<版本>-linux-native-amd64.deb：Native 构建的 DEB。

解压后运行 `WeiSome-native/bin/WeiSome`。运行机器不需要 JDK/NIK，需要Linux x64、glibc 2.34或更新版本，以及X11/XWayland、字体和图形系统库。DEB依赖由本机ELF和包数据库推导。

DEB共用原weisome包名，安装到/opt/weisome，沿用weisome-WeiSome.desktop、名称、描述和绝对图标路径。文件名中的native只区分构建附件，不代表第二个应用。默认数据仍是~/.weisome。

若安装过早期weisome-native测试包，用APT处理升级/替换：

```bash
sudo apt install --reinstall "./build/graal-app/out/weisome-<版本>-linux-native-amd64.deb"
```

构建器不会执行安装。package-linux.py可单独重新归档，但会拒绝输入JAR或metadata已变化的陈旧镜像。

## 测试与正式镜像分离

```bash
python3 graal-app/test/package_naming_test.py
python3 graal-app/test/package_identity_test.py
python3 graal-app/test/package_linux_smoke.py
```

归档测试屏蔽本机JDK/NIK、源码和依赖缓存，在中文/空格路径下验证两个正式包的启动，并检查正式入口及没有Graal专用应用类。已有JVM AOT训练退出逻辑仍属于原应用；本次不再增加任何Graal诊断分支。

持久化、预览和本地HTML剪贴板检查由 test/NativeRepositorySmoke.java 执行。测试驱动用已有JDK编译它，并生成独立的测试原生镜像；它不会加入应用JAR、生产classpath或发布归档。两个独立测试进程分别写入和重开数据。

默认共四项隔离检查：正式tar启动、正式DEB启动、测试专用镜像写入/预览/剪贴板、第二测试进程读回。后两项证明同一组生产仓储库在Native环境下工作，不冒充正式应用内部的自动化UI测试。输入法、编辑交互及公众号实际粘贴仍需真实界面验收。

测试需要已有X11会话、wmctrl和bwrap能力，所有数据在临时目录。可用 --kind portable/deb/repositories 定位单类检查。首次构建测试镜像需要额外编译时间；之后在测试源码和生产构建输入未变时复用。

## 必需的兼容配置

native-image/collected 保存已验证、无本机绝对路径的metadata基线；上层 reachability-metadata.json 补充Compose资源及X11输入法JNI回调。这些是运行兼容配置，保留在发布构建中。运行库保留Native Image生成的小型libjava/libjvm shim，只补充已有NIK的JAWT，不捆绑完整JDK。

依赖/NIK升级或新增动态路径时，用NIK tracing agent对原入口和独立测试程序采集。可设置GRAAL_EXTRA_METADATA指向候选目录后重新构建、回归，再审核更新基线。原先的实验、性能探针和开关窗口脚本已删除，正式包没有weisome.graal.smoke或readyFile测试模式。


## Windows x64 Native Image

Windows 流程同样编译原 `jvm-app` 与 `com.rocybyte.weisome.MainKt`，不新增应用模块或复制窗口实现。Linux 与 Windows 使用独立 metadata 和输出目录。

```powershell
$env:GRAALVM_HOME = 'C:\Program Files\BellSoft\LibericaNIK-25-OpenJDK-25'
$env:KOTLIN_CLI_JAVA_HOME = 'C:\Program Files\Java\jdk-25.0.5.1'
python graal-app/build-windows.py
```

需要本机已有 Python 3.12+、Liberica NIK Standard 25（已验证 25.0.5.1-1）、JDK 25、固定版本 Kotlin CLI 及项目依赖缓存、完整 VS 2022 C++ x64 工具链及其 VC143 x64 Redist 文件、Windows SDK 的 rc/mt 和 WiX 3.14。缺项会停止，脚本不安装工具；CLI 缓存版本与校验标记必须吻合。构建仅使用已有依赖，普通 HTTP/HTTPS 下载被进程内代理阻断；这不等同于 Linux bubblewrap 的物理断网隔离。

可用 `KOTLIN_SHARED_CACHE` 指定已有 Kotlin 缓存，`WIX_HOME` 指向 WiX 安装根目录。脚本先运行完整 `kotlin.bat check` 和五个 JVM 模块构建，再解析当前依赖图；不会直接使用历史 MSI 中的旧 JAR。Native Image 固定使用 -O2、-march=compatibility、4 线程、8GiB 构建堆。

产物位于 `build/graal-app-windows`：

- `package/WeiSome-native/`：运行目录，双击其中的 `WeiSome.exe`。
- `out/weisome-<版本>-windows-native-x64.msi`：每用户安装包。
- `out/weisome-<版本>-windows-native-x64.zip`：免安装 ZIP。

版本读取 `jvm-app/module.yaml` 的 publishing.version，由发布 CI 从 tag 注入；普通本地构建使用 `0.0.0`。运行系统要求 Windows x64、Windows 10 1903 或更新版本；无需 Java 或另外安装 VC++ Runtime，所需 CRT DLL 随包分发。启动器使用现有 ICO 与产品版本资源，不显示控制台，从自身位置定位原生应用并设置 java.home，支持中文/空格目录与任意工作目录。原生应用与启动器均嵌入 UTF-8 进程 manifest；运行目录保留小型 java/jvm shim，并提供 `app/bin/jawt.dll`。

MSI 保持 WeiSome/rocybyte 身份、桌面/开始菜单快捷方式、每用户安装和目录选择；维护/卸载时从用户注册表恢复实际安装目录。UpgradeCode 固定为 `{D860F89D-8542-3A2C-801F-A637D80A838F}`，与原 JVM MSI 相同。允许同一三段版本的 JVM/Native 构建替换；较低版本被阻止。升级失败时回滚，卸载只移除安装器拥有的文件，用户的 `.weisome` 数据保留。正式发布应使用递增的 `vMAJOR.MINOR.PATCH` 标签；同版本替换不能判断两个同版本构建的新旧。

Windows metadata 基线位于 `native-image/windows`，来自原入口、文章保存/重开、DataStore、预览和本地 HTML 剪贴板采集，并覆盖 Compose 资源。依赖升级或动态路径新增后需在 Windows 重新采集和验证；可用 GRAAL_EXTRA_METADATA 添加候选配置。只有打包逻辑或资源改变时，可运行 `python graal-app/package-windows.py` 重新封装；它会拒绝 JAR、metadata 或原生二进制被更改的陈旧构建。

Windows AWT 会通过 JNI 按名称调用 `MouseWheelEvent.getWheelRotation()`，以处理 Compose 未消费的滚轮事件（例如滚动到边界后继续滚动）。Windows metadata 必须保留该方法的 JNI 注册；`windows_mouse_wheel_metadata_test.py` 检查这一契约，并由 Windows 构建脚本自动执行。实际滚轮行为仍需在重建后的原生应用中验证。

验证命令：

```powershell
python graal-app/test/package_naming_test.py
python graal-app/test/windows_mouse_wheel_metadata_test.py
.\graal-app\test\package_windows_cleanup_test.ps1
.\graal-app\test\package_windows_smoke.ps1 -Kind portable
.\graal-app\test\package_windows_smoke.ps1 -Kind msi
```

cleanup_test 使用模拟进程验证失败清理，不执行真实安装或卸载，也无需管理员权限。portable 检查发布 ZIP 的逐文件哈希、GUI 启动器资源、中文/空格路径、实际窗口、独立用户数据、任意工作目录与本地 CRT 加载。msi 事务测试在管理员 PowerShell 会话中运行，并需要已有 `build/package/out/weisome-<版本>-windows-jvm-x64.msi`；测试复制两个真实包并替换其产品/组件 GUID、注册表写入及读取路径与快捷方式身份，在 build 下进行旧 JVM 安装、故障回滚、同版本 Native 替换、降级阻止、原生启动和卸载保留数据测试，不升级或卸载用户已安装的 WeiSome。保留每轮日志用于排查。

脚本不会自动安装或发布正式包。当前产物未代码签名；签名应在资源与 manifest 编辑完成后、最终校验值生成前执行。`.github/workflows/release.yml` 在推送 `v*` 标签后，分别在 Windows 2022 / Ubuntu 22.04 托管 runner 准备固定版本 Liberica NIK 25 和构建工具，联网预热依赖后调用离线 Native 构建器。原 Windows JVM MSI、Linux JVM DEB 流程保留，额外新增 Windows Native MSI、Linux Native DEB 两个任务。Native Windows 通过免安装包验证、Linux 通过包身份与隔离运行验证后，四个构建任务统一发布四种安装包，校验值由 GitHub Release 附件自动提供；任一任务失败都不发布附件。Native ZIP、tar.xz 保留在 Actions artifacts。CI 环境准备与本机构建分离，本机脚本仍不自动安装依赖。真实输入法、编辑操作、公众号粘贴及无开发工具的干净系统验收仍需另行完成。

本机验证状态（2026-12-07）：用户已确认正常安装和运行；完整项目 check/build、portable 验证，以及管理员会话中的旧 JVM→Native 同版本替换、故障回滚、降级阻止、安装后启动和卸载保留数据验证均通过。非管理员自动化环境中的故障回滚曾被 HKLM Installer 注册写入权限阻断，因此事务测试要求管理员会话；这不改变正式 MSI 的每用户安装作用域。

测试隔离会改写产品/组件/包 GUID、注册表写入和读取路径、快捷方式及默认安装目录。即使安装目录读取失败，默认目录也必须保持唯一测试名称；测试还会校验现有正式安装的文件在测试前后未变。不能只修改 ProductCode 后直接测试卸载。
