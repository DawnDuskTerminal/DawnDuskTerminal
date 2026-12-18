# 死亡布娃娃五平台实机验收矩阵

## 最终验收目标

按实际求解进程所在平台计数，服务端路径取专服平台，客户端路径取各求解客户端的平台。
每个平台须验证 3 个引擎 × 2 个求解端 × 14 种 `Kind` = 84 项，五个平台共 420 项。
下表按引擎与求解端列出待验项数，最终快照在 Linux x86_64（glibc）已通过 84/84 项，其余四平台仍待验 336 项。

| 平台 | Jolt 服务端 | Jolt 客户端 | Rapier 服务端 | Rapier 客户端 | Frostfleee 服务端 | Frostfleee 客户端 |
|---|---:|---:|---:|---:|---:|---:|
| Windows x64 | 14 | 14 | 14 | 14 | 14 | 14 |
| Linux x64 glibc | 0 | 0 | 0 | 0 | 0 | 0 |
| Linux ARM64 glibc | 14 | 14 | 14 | 14 | 14 | 14 |
| macOS x64 | 14 | 14 | 14 | 14 | 14 | 14 |
| macOS ARM64 | 14 | 14 | 14 | 14 | 14 | 14 |

每列的 14 项均按 `RagdollBackend.Kind` 枚举，大小弦分别计数，外观变体不另计。

- `FOREST_RANGER`、`LIVING_ARMOR`、`GHAST_ELITE`、`GHAST_FRUITY`、`VIRTUAL_IMAGE`。
- `STRING_SMALL`、`STRING_LARGE`、`TOWER_GHAST`、`GHAYELLIUPITER`、`GHASBIGAIL`。
- `GHASLIME`、`GHASLIME_HATCHLING`、`ZOMBIE`、`LOYAL_ZOMBIE`。

第三阶段除 Frostfleee 服务端外通过本机专项 5 × 14 = 70 项，第四阶段（`0830973f`）补齐该端全部 14 项。

## 最终 Linux x86_64（glibc）实机验收证据

以下路径以 `tmp/ode-clean.drfzuAb8/srcroot/tmp/` 为根，最终源码摘要为
`0dea8e3dbed4ebeebfa998d8863fbe6ec648eae111a9c32a47a9af180924ea6e`。
阶段 5 证据仍保留于 `tmp/ddt-batch.PxbkL4/full/tmp/`；下列各轮 `preflight.json` 输入一致并通过 `verify`。
- `ragdoll/regression-htvuqcus` 通过专项 76/76 项、独立卸载 1/1 项与 84 格矩阵，含变体共 90 次。
- `ragdoll/regression-boicbnpp` 通过 12 轮双客户端实机，三引擎双端覆盖全部 14 种 `Kind`，54 次真实离线重连均完成。
  原图与校验见 `clean-runtime.djNfFQPE/` 及各轮 `check.log`，同刻终态可覆盖活动帧，不能保证每次发布均送达。
- `ragdoll/regression-upsavzdg` 通过专服与同步各 3 轮，统计见[性能记录](../docs/development/ragdoll.md#测试与验证记录)。
  `clean-runtime.djNfFQPE/` 保存最终命令、退出码与验证结果。
- 普通测试通过 856/857 项，仅既有基线用例 `guardspeedisabouttwentypercentofwalk` 失败，退出码为 1。

## 历史计数

以下为旧版固定求解端的记录，Jolt 在专服求解，Rapier 与 Frostfleee 在客户端求解。
五个平台各有 12 种适配项、3 个后端，共 180 项。
该版 11 个生物注册 ID 均已接入三个后端，大小弦分别计数，每个平台须验证 36 项。
Linux x64 glibc 实机通过 36 项，其余四平台仅验证制品，共 144 项待验。
未接入、平台不可用和该版实机失败均为 0 项。
上一版 7 个生物注册 ID 在 Linux x64 glibc 实机通过 24 项，其余四平台仅验证制品，待验 96 项。
历史基线 `490beb80` 为待验 76 项、未接入 12 项、平台不可用 32 项，通过与失败均为 0 项。
随后 Rapier 扩展四个目标平台，各增加游侠 1 项待验及其余 7 项未接入。
当时共待验 80 项、未接入 40 项，平台不可用、通过与失败均为 0 项。
接入范围见 `RagdollBackend` 与[后端说明](../docs/development/ragdoll.md)，制品验证见[开发计划](README.md)。

- 待验：代码已接入，但缺少本版完整实机证据。
- 未接入：后端在该平台可用，但尚未接入此骨架。
- 平台不可用：该版后端不支持此平台，优先于骨架接入状态记录。
- 通过或失败：全部必测项有据且满足要求才通过；实机断言不满足时记录失败并保留该轮证据。

## 第五阶段逐格验收

1. 用 `/ddt ragdoll switch <engine> [server|client]` 显式指定求解端，用 `/ddt ragdoll status` 核对选择。
   核对构建提交、平台、实际求解端、引擎与来源实体，禁止静默回退。
   交叉编译、库文件存在或独立物理试验均不能代替实机结果。
2. 触发真实死亡，核对死亡模型与遗体首帧的交接、姿态、装备或持物、接地和最终释放。
   森林游侠逐项覆盖 `FOREST_RANGER`、`FOREST_RANGER_2`、`FOREST_RANGER_3`，恶果覆盖普通与持块状态。
   恶魂史莱姆覆盖尺寸 2 和 4，幼体单列；分裂时仅母体留下遗体，存活转换不产生遗体。
   两种僵尸仅验标准尺寸的成年 `minecraft:zombie` 与 `twilightforest:loyal_zombie`，不得用指令投放替代。
   同一适配项的全部受支持变体均须通过才可判定通过。
3. 服务端路径须核对双端活动与休眠追踪、晚加入及姿态同步。
   客户端后端须核对本地初始化、试放拒绝、实体移除后绘制及无服务端姿态流，不要求两端轨迹相同。
4. 按平台、引擎、求解端与 `Kind` 逐格记录结果，注明提交、变体、轮次及日志与截图位置。
   切换基线时重新核对接入范围及计数，不沿用上一版的通过结论。

## 历史平台明细：每平台 36 项

以下五张旧表的首列省略 `dawnduskterminal:` 命名空间，不含两种僵尸。

## Windows x64

| 骨架 | Jolt | Rapier | Frostfleee |
|---|---|---|---|
| 森林游侠 `forest_ranger` | 待验 | 待验 | 待验 |
| 活盔甲 `living_armor` | 待验 | 待验 | 待验 |
| 大恶魂 `ghast_elite` | 待验 | 待验 | 待验 |
| 恶果 `ghastfruity` | 待验 | 待验 | 待验 |
| 虚像 `virtual_image` | 待验 | 待验 | 待验 |
| 小型弦 `string` | 待验 | 待验 | 待验 |
| 大型弦 `string` | 待验 | 待验 | 待验 |
| 测试恶魂 591 `tower_ghast` | 待验 | 待验 | 待验 |
| 母体 `ghayelliupiter` | 待验 | 待验 | 待验 |
| 无人机 `ghasbigail` | 待验 | 待验 | 待验 |
| 恶魂史莱姆 `ghaslime` | 待验 | 待验 | 待验 |
| 恶魂史莱姆幼体 `ghaslime_hatchling` | 待验 | 待验 | 待验 |

## Linux x64 glibc

| 骨架与用例序号 | Jolt | Rapier | Frostfleee |
|---|---|---|---|
| 森林游侠 `forest_ranger` 0–2 | [通过][j] | [通过][r] | [通过][f] |
| 活盔甲 `living_armor` 3 | [通过][j] | [通过][r] | [通过][f] |
| 大恶魂 `ghast_elite` 4 | [通过][j] | [通过][r] | [通过][f] |
| 恶果 `ghastfruity` 5–6 | [通过][j] | [通过][r] | [通过][f] |
| 虚像 `virtual_image` 7 | [通过][j] | [通过][r] | [通过][f] |
| 小型弦 `string` 8 | [通过][j] | [通过][r] | [通过][f] |
| 大型弦 `string` 9 | [通过][j] | [通过][r] | [通过][f] |
| 测试恶魂 591 `tower_ghast` 10 | [通过][j] | [通过][r] | [通过][f] |
| 母体 `ghayelliupiter` 11 | [通过][j] | [通过][r] | [通过][f] |
| 无人机 `ghasbigail` 12 | [通过][j] | [通过][r] | [通过][f] |
| 恶魂史莱姆 `ghaslime` 13–14 | [通过][j] | [通过][r] | [通过][f] |
| 恶魂史莱姆幼体 `ghaslime_hatchling` 15 | [通过][j] | [通过][r] | [通过][f] |

[j]: #jolt-实机证据
[r]: #rapier-实机证据
[f]: #frostfleee-实机证据

## Linux ARM64 glibc

| 骨架 | Jolt | Rapier | Frostfleee |
|---|---|---|---|
| 森林游侠 `forest_ranger` | 待验 | 待验 | 待验 |
| 活盔甲 `living_armor` | 待验 | 待验 | 待验 |
| 大恶魂 `ghast_elite` | 待验 | 待验 | 待验 |
| 恶果 `ghastfruity` | 待验 | 待验 | 待验 |
| 虚像 `virtual_image` | 待验 | 待验 | 待验 |
| 小型弦 `string` | 待验 | 待验 | 待验 |
| 大型弦 `string` | 待验 | 待验 | 待验 |
| 测试恶魂 591 `tower_ghast` | 待验 | 待验 | 待验 |
| 母体 `ghayelliupiter` | 待验 | 待验 | 待验 |
| 无人机 `ghasbigail` | 待验 | 待验 | 待验 |
| 恶魂史莱姆 `ghaslime` | 待验 | 待验 | 待验 |
| 恶魂史莱姆幼体 `ghaslime_hatchling` | 待验 | 待验 | 待验 |

## macOS x64

| 骨架 | Jolt | Rapier | Frostfleee |
|---|---|---|---|
| 森林游侠 `forest_ranger` | 待验 | 待验 | 待验 |
| 活盔甲 `living_armor` | 待验 | 待验 | 待验 |
| 大恶魂 `ghast_elite` | 待验 | 待验 | 待验 |
| 恶果 `ghastfruity` | 待验 | 待验 | 待验 |
| 虚像 `virtual_image` | 待验 | 待验 | 待验 |
| 小型弦 `string` | 待验 | 待验 | 待验 |
| 大型弦 `string` | 待验 | 待验 | 待验 |
| 测试恶魂 591 `tower_ghast` | 待验 | 待验 | 待验 |
| 母体 `ghayelliupiter` | 待验 | 待验 | 待验 |
| 无人机 `ghasbigail` | 待验 | 待验 | 待验 |
| 恶魂史莱姆 `ghaslime` | 待验 | 待验 | 待验 |
| 恶魂史莱姆幼体 `ghaslime_hatchling` | 待验 | 待验 | 待验 |

## macOS ARM64

| 骨架 | Jolt | Rapier | Frostfleee |
|---|---|---|---|
| 森林游侠 `forest_ranger` | 待验 | 待验 | 待验 |
| 活盔甲 `living_armor` | 待验 | 待验 | 待验 |
| 大恶魂 `ghast_elite` | 待验 | 待验 | 待验 |
| 恶果 `ghastfruity` | 待验 | 待验 | 待验 |
| 虚像 `virtual_image` | 待验 | 待验 | 待验 |
| 小型弦 `string` | 待验 | 待验 | 待验 |
| 大型弦 `string` | 待验 | 待验 | 待验 |
| 测试恶魂 591 `tower_ghast` | 待验 | 待验 | 待验 |
| 母体 `ghayelliupiter` | 待验 | 待验 | 待验 |
| 无人机 `ghasbigail` | 待验 | 待验 | 待验 |
| 恶魂史莱姆 `ghaslime` | 待验 | 待验 | 待验 |
| 恶魂史莱姆幼体 `ghaslime_hatchling` | 待验 | 待验 | 待验 |

<a id="本版实机证据"></a>

## 历史实机证据：Linux x64 glibc 的 36 项

本次在 Linux x64 glibc 上使用 `4e09482b` 加四种生物适配改动的完整导出副本。
导出目录为 `tmp/ragdoll/accepted-main-abXFvsZv/`，`.inputs.sha256` 记录全部 3736 个文件的摘要。
3610 个构建输入的 SHA-256 为 `7d496d3753b82817a5d1b3d012fc5958ceb6468e7039bac6f4d48cab21ba8416`。
以下轮次相对于导出目录的 `tmp/ragdoll/`，源码摘要见各轮 `preflight.json`。

- `regression-a06ipvlb` 通过离线预检，`release-p_c90xgz/gradle.log` 记录正式构建与格式检查。
  `contentIdCheck`、`distributionJarCheckTest`、`verifyDistributionJar` 与 `verifyNativeAbi` 均通过。
  `build/libs/dawnduskterminal-0.1.8.jar` 共 30,489,779 字节。
  产物 SHA-256 为 `705399efe606cf16d3e566de882c6e700f5f8e490b0a63345a27e9e7b58bed3b`。
- 导出目录的 `artifact.log` 记录五个平台的网格内核、Jolt ReleaseDp 与 Rapier 库的目标架构。
  五份 Rapier 库均有 7 个 JNI 入口，Linux x64、ARM64 的最高 GLIBC 符号版本分别为 2.14、2.17。
  macOS x64、ARM64 最低系统版本分别为 10.12、11.0，均仅依赖 `libSystem`，Windows 仅导入系统 DLL。
  对交叉编译目标的检查只证明制品结构，不证明实机加载或运行。
- `regression-9lya3fsg` 通过 7 项前置检查、70 项 GameTest 和 1 项独立卸载测试，并通过 `verify` 复查。
  日志分别位于 `checks/check-gZdLCeqF`、`suite/check-KGhj1sxx` 与 `unload/check-DYUf0nYz` 下的 `gradle.log`。
  套件记录 36 个模组组合与 2 个仅限 Jolt 的僵尸组合，另测三个后端的尺寸 4 史莱姆，共 41 次下落。
  `JOLT_FAMILY` 五项均只生成一具遗体，并且各自只恢复一具，未重放分裂或掉落。
  大恶魂在连续台阶上第 168 刻首次接触，第 346 刻休眠，间隔 178 刻，符合 200 刻上限。
- `regression-d0owpvp4` 通过七轮双端实机测试和 `verify` 复查，导出目录的 `metrics.log` 汇总各轮数据。
  `visual-at_fzeer` 保存拼图及对应的原图清单，逐张目检了 `check.log` 指定的 300 张截图。
  其中试放占 20 张，Jolt 占 80 张，两个本地后端各占 100 张，另存 379 张试放和速度采样帧。

以下轮次相对于 `regression-d0owpvp4/`，按 `server/death.tsv` 的来源 UUID 对照两端的日志与截图。
每个后端按[序号表](#linux-x64-glibc)执行 16 个接地正例，共 48 个。
三种游侠外观、普通与持块恶果、两种尺寸的恶魂史莱姆均分别验证，模型、装备和持块显示与预期一致。
新增生物另核对实际顶点提交与 `splits.tsv` 分裂记录，未以渲染入口或姿态存在代替绘制结果。
各轮 `server/status.txt` 记录所选后端，死亡待结算及遗体存在时的互斥切换均被拒绝。
六类缓降遗体的重力倍率实测为 8.905% 至 9.009%，`particles.tsv` 记录两端的红石粒子来源与位置。

### Jolt 实机证据

`death-jolt/live-q81q5888` 两端的 `frames.tsv` 分别记录 547 帧与 563 帧，均与服务端同步值及解码结果一致。
第一观察者持续在线，第二观察者在各例休眠后断线重连，共 16 次，每次只收到并绘制当前终态。
母体与无人机分别在第 104 刻与第 121 刻休眠，全部 16 例休眠时的最大接地绝对误差约为 0.003425 格。
母体使用 30 秒测试寿命，在第 600 刻释放，其余 15 例使用 14 秒测试寿命，在第 280 刻释放。

### Rapier 实机证据

试放与速度分别见 `placement-rapier/live-dkrghb44` 和 `motion-rapier/live-ulxo4wyb`。
`death-rapier/live-1ejyier9` 第 200 刻与释放刻的最大接地绝对误差分别约为 0.001719 格与 0.001781 格。
高空幼体在第 600 刻仍在下落，最低点为 2019.358 格，随后释放。

### Frostfleee 实机证据

试放与速度分别见 `placement-frostfleee/live-x1v_ez36` 和 `motion-frostfleee/live-vvoxsqhq`。
`death-frostfleee/live-idpb7lkv` 第 200 刻与释放刻的最大接地绝对误差分别约为 0.003905 格与 0.003547 格。
高空幼体在第 600 刻仍在下落，最低点为 1955.482 格，随后释放。

### 历史接地与释放检查

两个本地后端均拒绝同点及封闭地形试放，保留追加击退并过滤挤压速度，不接收服务端姿态流。
每个本地后端另测 16 个屏障内真实死亡对照，均保留原版模型、白烟和已有遗体，共 32 个对照。
每个后端的 16 个接地正例、16 个对照和 1 个高空专项在两端共签发 66 张票据，均收到正常回执。
接地正例的 `bounds.tsv` 在第 80 至 179 刻间至少有一刻达标，第 200 刻和释放刻也均达标。
高空专项不计入接地通过数，原实体移除后仍有绘制记录，第 600 刻释放后场景清空。
0.02 格限值用于规定时刻的接地误差，不是全过程穿透上限。
Jolt、Rapier 与 Frostfleee 的逐刻穿透峰值分别约为 0.120812、0.053592 和 0.011671 格。

## 历史基线：七种生物的实机证据

以下记录仅说明上一版的 24 项实机结果，不作为本版通过依据。
Linux x64 glibc 的构建与回归使用同一份完整 Git 导出副本，基线为 `c4f2275d` 加当时的工作树改动。
3303 个可导出的构建输入均与工作树一致。
源码 SHA-256 为 `653f10a01beaeccf9c0b65883ab665bc9f4a8a0a3d2463473792ca157eedda23`。
以下目录相对于 `tmp/ragdoll/accept-sjvznDso/tmp/ragdoll/`。

- `regression-w9zkcjel` 通过预检，各轮 `preflight.json` 记录源码摘要。
- `release-bfst1c6w/gradle.log` 记录正式 `build --offline`、`contentIdCheck` 与 `spotlessCheck` 通过。
  `distributionJarCheckTest` 与 `verifyDistributionJar` 也已通过。
  该轮产物为 `build/libs/dawnduskterminal-0.1.8.jar`。
  产物 SHA-256 为 `d704e84ef6fb97913c266815946c171261df52cca8f9abd92d7e6bd8e4c7d76d`。
- `regression-ofq61y2r` 通过 7 项检查、64/64 项 GameTest 与 1/1 项独立卸载检查。
  `suite/check-vM5bNyW5/gradle.log` 记录正式矩阵、两种僵尸、测试恶魂唯一恢复与切换保护。
  独立卸载见 `unload/check-nQynRydS/gradle.log`。
- `regression-fda20m6p` 通过七轮双端实机检查，此轮 `live` 和上述 `jolt` 均通过 `verify` 复查。
  `visual-5zsh1bcd` 保存目检拼图，共核对试放 20 张、Jolt 55 张及两种本地后端各 66 张截图，合计 207 张。

以下轮次均相对于 `regression-fda20m6p/`，每轮查阅 `check.log` 和 `server/status.txt`。
按观察端与文件名定位 `client1/` 或 `client2/` 中的 `frame-*.png`，按来源 UUID 对照 `server/death.tsv`。
三轮真实死亡沿用 [Linux 表](#linux-x64-glibc)的序号，每轮 11 个正例，合计 33 个。
0、1、2 依次为 `FOREST_RANGER`、`FOREST_RANGER_2`、`FOREST_RANGER_3`，5、6 分别为普通与持块恶果。
各例均核对模型交接、装备或持物及遗体绘制，待结算与遗体存在期间的不兼容切换均被拒绝。
下列误差为各后端 11 例的最大终态接地绝对误差，要求小于 0.02 格，不是全过程峰值。

### 历史 Jolt 实机证据

`death-jolt/live-4ampknwz` 的终态最大误差为 0.008527 格。
首端持续追踪，次端在各例休眠后实际断线重连，共 11 次，每次仅收到当前姿态。
两端 `frames.tsv` 分别有 314 帧和 325 帧，均与专服原始同步值及解码姿态对应。
`phases.tsv`、登录日志与 `draws.tsv` 记录活动、休眠和重连绘制，未重放下落。
仅此测试将寿命设为 14 秒，遗体在第 280 刻自然释放，两端均移除遗体。

### 历史 Rapier 实机证据

`death-rapier/live-y5f9aw_w` 的终态最大误差为 0.009187 格。
试放与速度分别见 `placement-rapier/live-5mmhdfku` 与 `motion-rapier/live-_dd0ca9r`。
本轮通过下述[本地后端共同检查](#本地后端共同检查)。

### 历史 Frostfleee 实机证据

`death-frostfleee/live-l_m2z0cb` 的终态最大误差为 0.006883 格。
试放与速度分别见 `placement-frostfleee/live-_nu1e40u` 与 `motion-frostfleee/live-0o56tbdk`。
本轮通过下述[本地后端共同检查](#本地后端共同检查)。

### 本地后端共同检查

`placement.tsv` 与 `motion.tsv` 分别验证同点和封闭地形拒绝试放、挤压过滤与追加击退。
两端均初始化指定场景，无专服姿态流，原实体移除后仍绘制遗体，第 200 刻自然释放并关闭场景。
`bounds.tsv` 显示第 80 至 179 刻内至少一刻及第 200 刻的接地误差均小于 0.02 格。
每个后端另有 11 个屏障内真实死亡对照，共 22 个，均拒绝试放并保留原模型、白烟与既有遗体。
每个后端的死亡轮次均由 `tickets.tsv` 核对两端共 44 张会话票据，全部正常完成。

### 修正前负例

以下目录相对于仓库根目录，均不计为本版通过证据。

- `tmp/ragdoll/rebase-main-0l9dzm6H/` 中的 `diag-live-j81b2irj` 与 `diag-live-9flhndrd` 是转身落地负例。
  母体与恶果分别在第 600 刻和第 280 刻仍未休眠，第二观察者没有完成休眠后重连。
  `friction3.log` 至 `friction6.log` 分别记录角速度和关节摩擦矩的对照，不替代真实死亡验收。
- 同一目录的 `steps3.log` 与 `stack2.log` 记录大恶魂的台阶和堆叠对照。
  整体降低摩擦会损害堆叠稳定性，修订后将主体与肢段的摩擦分开，并区分固定地形与动态支撑。
- 旧地形采集负例见 `tmp/ragdoll/terrain-control-u861LmJP/tmp/ragdoll/regression-g0wxxpv0`。
- 大恶魂初始置位穿地见 `tmp/ragdoll/all-engines-WL7WGs3I/tmp/ragdoll/regression-624k_s3s`。
  正式夹具将大恶魂置于平台上方 12 格。
- Frostfleee 修正前恶果终态误差为 0.057559 格，未达标。
  `tmp/ragdoll/observation-asRVBH3f/tmp/ragdoll/regression-44yr_6dd` 仅为诊断子集，不是正式套件。

## Linux x64 历史实机证据与复测入口

- [游侠试放与速度](ragdoll-functional-validation.md#恢复开发后的功能复测)记录两种客户端后端各两轮实机结果。
  输入为 `d47db32f` 与当时的工作树改动，不能证明本版三种外观均通过。
- [追踪与晚加入](ragdoll-functional-validation.md#选择追踪归档与拖动)记录 Jolt 七种骨架及本地绘制专项。
  本地十例汇总不能逐格证明后端、版本或变体。
- [当前源码受限回归](../tools/ragdoll/regression.md)覆盖 Linux x64 glibc 专项，不是跨平台运行器。
