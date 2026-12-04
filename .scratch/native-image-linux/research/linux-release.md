# Linux Native Image 发布交付

日期：2026-12-05。分支：codex/native-image-research。

## 结果

已完成独立Linux x64原生发布流程，生成可搬移目录、tar.xz及独立包名DEB。所有原有功能源码和OpenJDK发布脚本不变；没有安装新依赖、安装生成包、提交、推送或上传。

| 产物 | 大小 |
|---|---:|
| [weisome-native_0.1.5_amd64.deb](../../../build/graal-app/out/weisome-native_0.1.5_amd64.deb) | 28.68 MiB |
| [WeiSome-native-0.1.5-linux-x64.tar.xz](../../../build/graal-app/out/WeiSome-native-0.1.5-linux-x64.tar.xz) | 28.69 MiB |

[可搬移目录](../../../build/graal-app/distribution/WeiSome-native/) · [SHA256SUMS](../../../build/graal-app/out/SHA256SUMS)

## 可复用构建

- package-linux.sh执行离线模块check、全部JVM模块构建、准确依赖收集、O2/compatibility原生编译和打包；当前完整流程已运行成功。
- 已固化无本机绝对路径的metadata基线，保留实际补齐的Thread/X11输入法JNI及全部Compose资源；发布不依赖临时agent目录。
- 构建manifest记录JAR/metadata SHA256、NIK版本和二进制SHA；打包前验证输入未变，避免使用陈旧镜像。
- 已收集实际依赖中的许可证/NOTICE和已安装NIK的legal文本，不捆绑JAR或完整JDK。

## 包布局与系统依赖

- 包名weisome-native，版本读取原jvm-app/module.yaml的publishing.version；DEB不会替换原weisome包。
- launcher位于bin/weisome-native，按自身位置找到lib/weisome-native，设置java.home及私有库路径。解压目录搬移、含空格/中文路径均不依赖构建机绝对路径。
- DEB安装位置为/usr/bin/weisome-native、/usr/lib/weisome-native及相应图标/desktop/doc目录；只生成，没有安装。
- 系统依赖由dpkg-shlibdeps扫描可执行文件、私有JDK库及嵌入的Skiko ELF推导，并补充动态加载的GL/fontconfig。
- 当前依赖：libc6 >=2.34、libfontconfig1 >=2.12.6、libgl1、libstdc++6 >=6、libx11-6、libxext6、libxi6、libxrender1、libxtst6、zlib1g >=1:1.2.2。
- 默认使用~/.weisome；验证仅使用临时目录。

## 独立性验证

将两个归档分别解包，在含中文/空格的路径搬移。通过bubblewrap屏蔽/usr/lib/jvm、/opt/bellsoft、旧/opt/weisome、项目源码、Kotlin缓存和旧Skiko缓存，清除Java/NIK/classpath环境变量并断网。保留正常可写/tmp及设备访问。

六项全部通过：

| 归档 | 界面启动训练 | 仓储写入、预览、本地HTML剪贴板 | 第二进程读回文章和布局 |
|---|---|---|---|
| tar.xz | 通过 | 通过 | 通过 |
| DEB解包目录 | 通过 | 通过 | 通过 |

同时核对归档内SHA256、无JAR文件、libjvm为小型Native Image shim。界面启动训练日志为空；本机已有显示/图形/字体系统仍然是系统依赖。

第一次测试脚本错误地将/tmp设为只读，并只暴露最小/dev，导致SQLite临时库提取失败和显卡初始化失败；修正自编测试脚本后完整重跑。该失败日志保留在portable-training-first-harness.log，没有将失败轮次当成产品通过。

[六项结果](../../../build/graal-app/package-verification/results.json) · [验证日志](../../../build/graal-app/package-verification/) · [ELF依赖扫描](../../../build/graal-app/distribution/dependencies.log)

## 验证边界

当前实机为Linux Mint 22.3 x64/X11；不是干净新机器或所有发行版认证。没有执行DEB安装、菜单实际安装或外部发布。前序用户交互验收和本次解包运行共同提供当前交付证据，不能替代未来依赖升级后的回归。

## 使用

完整构建：bash graal-app/package-linux.sh。验证产物：python3 graal-app/test/package_linux_smoke.py。免安装解压后运行bin/weisome-native。版本、依赖和构建输入随产物附带，详见[模块说明](../../../graal-app/README.md)。
