# 死亡布娃娃五平台实机验收矩阵

## 最终验收目标

按实际求解进程所在平台计数，服务端路径取专服平台，客户端路径取各求解客户端的平台。
求解引擎固定为 Frostfleee。
每个平台须验证 1 个引擎 × 2 个求解端 × 14 种 `Kind` = 28 项，五个平台共 140 项。
下表按求解端列出待验项数。
原有快照在 Linux x86_64（glibc）已通过 28 项，其中 4 项为已移除的弦遗体验证。
测试恶魂592与测试哥布林593在各平台均待完整双客户端验收。

| 平台 | 服务端 | 客户端 |
|---|---:|---:|
| Windows x64 | 14 | 14 |
| Linux x64 glibc | 2 | 2 |
| Linux ARM64 glibc | 14 | 14 |
| macOS x64 | 14 | 14 |
| macOS ARM64 | 14 | 14 |

每端的 14 项均按 `RagdollBackend.Kind` 枚举，外观变体不另计。

- `FOREST_RANGER`、`LIVING_ARMOR`、`GHAST_ELITE`、`GHAST_FRUITY`、`VIRTUAL_IMAGE`。
- `TOWER_GHAST`、`GHAYELLIUPITER`、`GHASBIGAIL`、`GOBLIN_KNIGHT`。
- `GHASLIME`、`GHASLIME_HATCHLING`、`ZOMBIE`、`LOYAL_ZOMBIE`、`TEST_GHAST_592`。

第三阶段除 Frostfleee 服务端外通过本机专项 5 × 14 = 70 项，第四阶段（`0830973f`）补齐该端全部 14 项。

## 最终 Linux x86_64（glibc）实机验收证据

以下路径以 `tmp/ode-clean.drfzuAb8/srcroot/tmp/` 为根。
最终源码摘要为 `0dea8e3dbed4ebeebfa998d8863fbe6ec648eae111a9c32a47a9af180924ea6e`。
阶段 5 证据仍保留于 `tmp/ddt-batch.PxbkL4/full/tmp/`；下列各轮 `preflight.json` 输入一致并通过 `verify`。
- `ragdoll/regression-htvuqcus` 通过独立卸载 1/1 项与含变体的矩阵验收，Frostfleee 双端全部 14 种 `Kind` 通过。
- `ragdoll/regression-boicbnpp` 通过双客户端实机，Frostfleee 双端覆盖全部 14 种 `Kind`，离线重连检查完成。
  原图与校验见 `clean-runtime.djNfFQPE/` 及各轮 `check.log`，同刻终态可覆盖活动帧，不能保证每次发布均送达。
- `ragdoll/regression-upsavzdg` 的专服与同步统计见[性能记录](README.md#测试与验证记录)。
  `clean-runtime.djNfFQPE/` 保存最终命令、退出码与验证结果。
- 普通测试通过 856/857 项，仅既有基线用例 `guardspeedisabouttwentypercentofwalk` 失败，退出码为 1。
