# Linux Native Image 打包

正式 Native 镜像直接使用原 `jvm-app` 的源码、JAR 和 `com.rocybyte.weisome.MainKt` 入口。此目录仅保存构建配置、打包和测试，不再注册为 Kotlin 模块；不复制窗口宿主，不修改业务、UI 或原 JVM 发布流程。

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

版本取自原 jvm-app/module.yaml 的 publishing.version。输出位于 build/graal-app：

- distribution/WeiSome-native/：可搬移运行目录。
- out/WeiSome-native-<版本>-linux-x64.tar.xz：免安装归档。
- out/weisome-native_<版本>_amd64.deb：Native 构建的 DEB。
- out/SHA256SUMS：归档校验值。

解压后运行 `WeiSome-native/bin/WeiSome`。运行机器不需要 JDK/NIK，需要Linux x64、glibc 2.34或更新版本，以及X11/XWayland、字体和图形系统库。DEB依赖由本机ELF和包数据库推导。

DEB共用原weisome包名，安装到/opt/weisome，沿用weisome-WeiSome.desktop、名称、描述和绝对图标路径。文件名中的native只区分构建附件，不代表第二个应用。默认数据仍是~/.weisome。

若安装过早期weisome-native测试包，用APT处理升级/替换：

```bash
sudo apt install --reinstall ./build/graal-app/out/weisome-native_0.1.5_amd64.deb
```

构建器不会执行安装。package-linux.py可单独重新归档，但会拒绝输入JAR或metadata已变化的陈旧镜像。

## 测试与正式镜像分离

```bash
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
