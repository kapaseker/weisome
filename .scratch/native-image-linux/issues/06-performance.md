# 原生路线相对同源 JDK AOT 是否有实际启动和内存收益

Type: task
Labels: wayfinder:task
Status: resolved
Assignee: root
Blocked by: 05

## Question

使用同一graal-app宿主、UI/业务JAR和相同隔离数据，比较系统OpenJDK25、同JDK训练的AOT缓存，以及优化Native Image的启动与RSS/PSS。原已安装包版本不同，不当作严格同源基线。明确应用就绪代理指标、预热和重复采样方法，不把进程出现或窗口注册当作可操作。不安装依赖、不改原功能源码。记录原始数据和限制，为路线收益判断提供证据。

## Comments

完整最终批次完成：每种2次预热+7次正式样本。Native就绪中位数195.1ms，同源JDK+AOT为439.5ms；空闲RSS分别196.7MiB与249.4MiB。AOT生效已由日志确认。初始关闭超时批次保留但排除。优化镜像功能自动回归通过。详见[性能比较](../research/performance.md)。本会话已解决交互验收票；本票保留测量结果，待后续会话收敛路线与发布实施边界。

## Answer

用户认可实测收益并要求“继续完成工作”，性能比较已完成并支持继续原生发布实现。最终批次7个样本中位数：Native 195.1ms/196.7MiB RSS，同源JDK+AOT 439.5ms/249.4MiB；限制及原始数据见性能报告。
