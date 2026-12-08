<img src="shared-ui/composeResources/drawable/ic_app.png" alt="WeiSome logo" width="128" />

# WeiSome

WeiSome 是一个桌面 Markdown 写作工具：输入文章内容，实时查看排版效果，然后一键复制为可粘贴到微信公众号编辑器的 HTML。

## 功能

- 左侧编辑 Markdown，右侧实时预览文章排版。
- 支持一级至三级标题、段落、有序与无序列表、加粗和斜体。
- 将带内联样式的 HTML 复制到剪贴板，可直接粘贴到微信公众号编辑器。

## 使用方式

1. 在左侧输入或粘贴 Markdown 文章。
2. 在右侧确认预览效果。
3. 点击“复制到公众号”，再将内容粘贴到微信公众号编辑器。

开发时可运行 `.\kotlin.bat run -m jvm-app` 启动 Windows 桌面版。

## 浏览器原型

在仓库根目录运行对应命令。

- Windows 使用 `.\kotlin.bat run -m web-preview`
- macOS 和 Linux 使用 `./kotlin run -m web-preview`

使用命令输出的本地地址打开原型。点击底部 Dock 的「测试数据」图标，可载入普通文章、空列表和排版样例，也可独立选择初始布局、缩放和复制结果。「测试数据」面板也提供窗口尺寸、最小化、最大化和关闭操作。点击 Dock 的 WeiSome 图标可恢复窗口。更改初始布局或缩放时返回文章列表，可重新打开任一文章查看效果。关闭和重开窗口会保留本次会话，刷新页面恢复默认演示数据和参数。

复制到公众号使用浏览器富文本剪贴板，可在测试数据面板中选择模拟失败以检查界面反馈。示例图片由原型服务提供，验证远程图片时可使用允许浏览器跨域读取的图片地址。

## 开发验证

Windows 下运行：

```powershell
.\kotlin.bat check
```


## 版本与发布

正式版本由 Git tag 决定，不再手动修改版本号。提交功能改动后创建并推送新标签：

```bash
git tag -a v0.2.4 -m "Release 0.2.4"
git push origin v0.2.4
```

标签必须为 `vMAJOR.MINOR.PATCH`，不接受前导零或预发布后缀，并满足 Windows MSI 的数值范围（255.255.65535）；`0.0.0` 保留给本地开发。CI 校验标签指向当前提交，然后仅在构建工作区将版本注入 `jvm-app/module.yaml`。四种安装包使用该值，`build-version` 插件自动生成桌面与浏览器共用的界面版本常量，生成文件保存在 `build/`，不提交回仓库。

普通本地 `check/build/run` 无需额外准备，界面显示 `0.0.0-dev`，本地安装包使用数值版本 `0.0.0`。需要在本地构建某个正式标签时，检出该标签，设置 `RELEASE_TAG` 后运行 `python release/prepare_version.py`，再执行原打包命令；准备脚本只修改构建工作区，不会提交、打标签或推送。

版本准备测试：`python release/test/prepare_version_test.py`；版本常量生成测试随 `kotlin check` 执行。

## Native Image 打包

Linux DEB/tar.xz 与 Windows MSI/ZIP 的本机构建、所需工具和验证方式见 [Native Image 打包说明](graal-app/README.md)。构建脚本仅使用已有工具与依赖，不自动安装缺项。

后续版本的发布附件统一为以下四种安装包，校验值由 GitHub Release 附件自动提供，不再单独发布 `.sha256` 文件。已发布的 0.2.0 附件保持原样；应用名称、安装目录与升级身份不变。

```text
weisome-<版本>-windows-jvm-x64.msi
weisome-<版本>-windows-native-x64.msi
weisome-<版本>-linux-jvm-amd64.deb
weisome-<版本>-linux-native-amd64.deb
```
