# Linux 原生发布产物能否独立于本机 JDK 和源码运行

Type: task
Labels: wayfinder:task
Status: resolved
Assignee: root
Blocked by: 06

## Question

固化可复用metadata，新增离线构建、可搬移运行目录、tar.xz及独立包名DEB，不改OpenJDK发布路径。屏蔽已安装JDK/NIK、源码和依赖缓存，验证解压/搬移后启动、文章跨进程持久化、预览和本地HTML剪贴板。检查运行库及系统依赖。不得安装新依赖或安装生成的DEB，不提交/推送。

## Comments

发布执行已完成：完整离线流水线成功生成0.1.5 tar.xz/DEB，均约29MiB；两个解包产物在JDK/NIK/源码/缓存隐藏、含中文空格搬移路径下共六项检查通过。未安装到系统。详见[发布交付记录](../research/linux-release.md)。本会话已收敛性能决策票；执行证据已完整记录，后续如推进系统安装或发布由用户单独指定。

## Answer

本地交付完成：可搬移运行目录、tar.xz及独立DEB均已生成，两个解包产物在隐藏本机JDK/NIK、源码和缓存的环境下通过六项检查。用户现要求保存并提交必要代码，GitHub Actions的tag触发接入等后续工作暂不实施；本次只作本地Git提交，不推送。
