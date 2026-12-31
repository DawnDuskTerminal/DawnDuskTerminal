# 布娃娃物理验证

依赖已缓存时，可运行 `bash tools/ragdoll/check.sh spotlessCheck` 离线检查格式。
脚本为每次检查分配独立的构建目录与项目缓存，终端输出的目录中包含 `gradle.log`。

本目录保留 Frostfleee 上游的纯物理测试与示例骨架，供核对求解器行为时参考。
这些副本不参与模组运行，不能替代[客户端验收](../../docs/modules/ragdoll/README.md#客户端验收)。
