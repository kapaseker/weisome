# Linux Native Image

`graal-app` 提供独立的 Linux x64 入口，复用现有 contracts、data、shared-ui。原有功能源码和 OpenJDK 发布脚本保持不动，project.yaml 只增加模块注册。

## 构建发布产物

```bash
bash graal-app/package-linux.sh
```

该命令依次进行模块检查、离线构建、收集本地运行时依赖、优化 Native Image 编译和打包。需要事先已有 Kotlin CLI/项目依赖、BellSoft NIK、bubblewrap、Python 3、binutils/dpkg-dev、dpkg-deb、tar。缺项会失败，不会自动下载安装。NIK 默认路径是 `/opt/bellsoft/liberica-vm-25.0.5.1-openjdk25`，可用 `GRAALVM_HOME` 指定已安装版本。

产物位于 `build/graal-app/`：

- `distribution/WeiSome-native/`：可搬移运行目录。
- `out/WeiSome-native-<版本>-linux-x64.tar.xz`：免安装归档。
- `out/weisome-native_<版本>_amd64.deb`：Native 构建的 DEB（安装身份与 JVM 版一致）。
- `out/SHA256SUMS`：两个归档的 SHA256 校验值。

版本读取自 jvm-app/module.yaml 的 publishing.version。DEB 的包名是 `weisome`，安装到 `/opt/weisome`，桌面项沿用 `weisome-WeiSome.desktop`、原名称、描述和绝对图标路径，用于升级/替换 JVM 版。文件名中的 native 只区分构建产物，不代表安装成第二个应用。构建脚本只生成归档，不安装或发布。

解压 tar.xz 后运行：

```bash
./WeiSome-native/bin/WeiSome
```

运行机器不需要 Java/NIK，需要 Linux x64、glibc 2.34 或更新版本，以及 X11/XWayland、字体和图形系统库。DEB 的依赖由本机 ELF 符号和包数据库推导。默认文章及设置仍位于 `~/.weisome`，与 JVM 版使用相同目录。

## 验证归档独立性

```bash
python3 graal-app/test/package_linux_smoke.py
```

先执行 `python3 graal-app/test/package_identity_test.py` 检查安装身份、描述及图标一致性。验证会解压两个归档，搬移至含中文和空格的路径，检查校验值，并在隔离命名空间内屏蔽本机 JDK/NIK、源码、Kotlin 和 Skiko 缓存。分别运行界面启动、生产仓储写入/预览/本地 HTML 剪贴板断言及第二进程重开，共六项检查。使用独立临时数据，不安装 DEB；剪贴板验证结束时尝试恢复原内容。需要现有 X11 会话及 bubblewrap 的命名空间能力。

## 模块边界与 metadata

- Main.kt 使用原 public uiModule/platformDataModule；页面、导航、ViewModel、仓储和 Storage 均复用，不复制业务/UI。
- Window.kt、WindowBounds.kt 是独立窗口宿主：旧宿主的 internal/private 边界保持不动，因此复制这部分平台代码并改包名。窗口逻辑修复需要注意同步两份宿主。
- native-image/collected 是已验证的 agent 基线；native-image/reachability-metadata.json 补充 Compose 全量资源和 X11 输入法 JNI 回调。发布构建不再依赖 build 中的临时采集结果。
- NIK/依赖升级或增加动态路径后需重新采集并验证；基线版本及来源见 collected/README.md。
- 原生运行库保留 Native Image 生成的 libjava.so/libjvm.so shim；只补充已有 NIK 的 JAWT，不捆绑完整 JDK。

补采及验证新 metadata：

```bash
bash graal-app/native-linux.sh collect
bash graal-app/smoke-linux.sh agent
GRAAL_EXTRA_METADATA="$PWD/build/graal-app/metadata" bash graal-app/native-linux.sh build
bash graal-app/smoke-linux.sh native
```

确认新增条目、路径及运行结果后再更新 collected 基线，不直接把机器相关 agent 输出当成发布配置。

## 日常验证入口

```bash
bash graal-app/kotlin-offline.sh check -m graal-app
bash graal-app/native-linux.sh build-optimized
GRAAL_NATIVE_IMAGE_DIR="$PWD/build/graal-app/optimized" bash graal-app/smoke-linux.sh native
GRAAL_NATIVE_IMAGE_DIR="$PWD/build/graal-app/optimized" bash graal-app/open-linux.sh open
bash graal-app/open-linux.sh close
```

open 使用独立 manual-home 和日志，不启用三秒退出；close 只请求本次测试窗口正常关闭。smoke 使用带 .graal-smoke 标记的独立目录，通过两个进程验证中文文章及布局恢复，并验证预览和本地 HTML flavor。实际公众号粘贴与输入法仍需要人工验证。

kotlin-offline.sh 通过现有 bubblewrap 断网，只开放项目、/tmp 和明确的已有构建缓存写入。普通开发仍可使用原 jvm-app 入口，不更改全局 JDK。stage-linux.sh 沿用原 package-linux.sh 的收集规则；单独运行它前应先构建所有 JVM 模块，发布总入口已包含这一步。

## 性能证据和调研

```bash
python3 graal-app/benchmark-linux.py prepare
python3 graal-app/benchmark-linux.py train
python3 graal-app/benchmark-linux.py measure
```

需先构建优化镜像并通过 smoke 生成隔离样本数据。基准比较同一宿主的 OpenJDK、重新训练的 JDK AOT 和 Native Image O2；每种预热2次、正式7次，统一16/512 MiB堆。记录首页加载、两个Compose帧和一次AWT队列调度后的就绪代理指标，以及5秒后RSS/PSS。文件缓存已热，不代表机器重启后的冷启动或编辑吞吐。prepare拒绝覆盖已有基准运行时；输入改变后需清理独立基准目录重新训练。

probe-linux.sh 仅保留首次已有JAR实验的历史复现，不属于发布流程。全部二进制、临时用户数据和日志都位于忽略的build目录；没有把构建产物加入版本控制。

## 替换已有安装

修正版与JVM版共用包名weisome。若已安装早期的独立weisome-native测试包，使用APT处理迁移：

```bash
sudo apt install --reinstall ./build/graal-app/out/weisome-native_0.1.5_amd64.deb
```

APT会升级/重装weisome，并根据Conflicts/Replaces移除早期weisome-native包。代码和构建流程仍独立，应用名称、描述、图标和用户数据目录保持一致。构建/验证脚本不会代替用户执行安装。
