# 配置项

[返回开发与构建](README.md)

除[晨昏线种子预设](#晨昏线种子预设)外，配置项类型均为 NeoForge 的 COMMON。
配置文件为游戏目录下的 `config/dawnduskterminal-common.toml`。
修改配置后需要重启游戏方可生效。
配置尚未加载时，各项均使用默认值。

## lighting

- `sun_angle_max`：太阳最大高度角，单位为度，默认值 20.0，取值范围为 0 至 90；
  其取值方法在配置缺失时回退为 20.0。
  该配置项同时影响服务端的晨昏线判定与客户端天空。
  客户端天空按 `0.25 - 位置参数 * sun_angle_max / 360` 换算为原版的 `timeOfDay`。
- `sky_light_by_distance`：默认值为 true。
  取值为 true 时，天光依据坐标沿晨昏线两侧衰减；
  取值为 false 时，该维度内的天光恒为 15。
- `sky_light_day`：昼侧最远处的天光，默认值 15，取值范围为 0 至 15。
- `sky_light_center`：晨昏线上的天光，默认值 14，取值范围为 0 至 15。
- `sky_light_night`：夜侧最远处的天光，默认值 12，取值范围为 0 至 15。

天光上限只决定画面亮度，不决定刷怪。
刷怪判定读的是另一份按坐标计算的压暗量：昼侧为 0、晨昏线上为 5、夜侧为 11，
该压暗量替换原版刷怪判定里的全维度压暗量。
因此调低 `sky_light_night` 不会让夜侧多刷怪，改这两组值也不会互相牵连。
详见 [夜侧刷怪规则](../reference/worldgen/spawning.md#常规敌对生物的天光判定)。

## chrono_line

- `max_distance`：即晨昏线位置参数的除数，同时决定坐标折算至最大太阳角所需的距离。
  默认值 5000.0，取值范围为 16 至 1000000。
- `normal_override`：默认值为空字符串。
  填写 `x,z` 可固定晨昏线法向，非法输入将回退为随机取值。
  取空字符串表示每个世界在创建时随机确定法向：以朝东为基准，抖动幅度为正负 30 度，随后再随机决定是否翻转至朝西。

## 晨昏线种子预设

晨昏线维度默认使用主世界种子。
每个存档的预设保存在 `<存档>/serverconfig/dawnduskterminal-chrono-seed.txt`。
文件仅填写一个有符号的 64 位十进制整数，可用零或负数。
文件不存在或内容空白时，预设跟随主世界。

以下命令需要权限等级 2，不会删除区块或更换运行中的种子。

- `/ddt seed`：显示当前种子与下次重建的预设。
- `/ddt seed set <整数>`：指定种子，例如 `/ddt seed set -12345`。
- `/ddt seed random`：随机选取种子作为预设。
- `/ddt seed reset`：恢复跟随主世界的预设。

晨昏线尚无区块时，可反复修改预设，重新载入存档后采用最后一次设置。
已有区块时，整个维度继续使用原种子，旧存档也不例外。
维度目录内的 `dawnduskterminal-chrono-seed.lock` 记录生效种子，不应单独修改或删除。
若待采用的种子无效或生效记录损坏，服务端将拒绝加载，避免混用不同种子。

需要重新生成晨昏线时，请按以下步骤操作：

1. 让所有玩家离开晨昏线维度，退出单人世界或完全关闭服务端。
2. 备份存档，将 `<存档>/dimensions/dawnduskterminal/chrono/` 整个目录移至存档外。
3. 若未通过命令设置预设，请在预设文件中填写新种子。
4. 重新载入存档或启动服务端。

原维度中的建筑和实体不会迁入新维度，主世界种子和已保存的晨昏线方向保持不变。

## portal

- `cooldown_ticks`：默认值 100，取值范围为 0 至 72000。
  传送改为即时执行后，此项不再生效，仅为兼容既有配置文件而保留。

## compat

- `tolerate_feature_cycles`：默认值 true。
  取值为 true 时，以可容忍特征环的排序实现替换原版的群系特征排序。

在同一维度内混用原版群系与模组群系时必须开启该配置项，调色板维度正属于这种情况。

## structure

- `mineshaft_chest_chance`：默认值 0.01，与原版写死的 1/100 一致，取值范围 0 到 1。
  废弃矿井每段走廊、每一侧放一辆箱车的概率。
  取 0 即矿井里不再出现箱车；取 1 则每一侧都会放。
  箱车装在 `dawnduskterminal:chests/chrono_mineshaft` 这张表上，
  内容是暮色森林大型空心矿山那一套，逐条写在 `data/dawnduskterminal/loot_table/chests/chrono_mineshaft.json`。

## render

- `native_mesh`：默认值 true，控制是否使用 jar 内自带的共用 native 网格内核，不限于高塔恶魂。
  取值为 false 时，使用该内核的渲染器改用 Java 顶点变换。

- `ribbon_speed`：默认值 1.0，取值范围 0.2 到 3.0。
  骨骼物理（`ysm.first_order` / `ysm.second_order`，即布条、头发、触手这类次级运动）的时间倍率。
  1.0 与 Yes Steve Model 的表现一致；
  调低会让这些部件摆得更慢更软，调高更急。

弹簧频率写在模型包的表达式里（高塔恶魂的布条是 2 Hz），运行时不改它，只改积分步长。
所以调这个值不会改变动作的形状，只改变快慢。

若怀疑崩溃由 native 引起，应先关闭该配置项并重启游戏。

对应的系统属性为 `-Ddawnduskterminal.disableNative=true`，环境变量为 `DAWNDUSKTERMINAL_DISABLE_NATIVE=true`。

`DAWNDUSKTERMINAL_NATIVE_AFFINITY=1` 可启用 native worker 的 CPU 亲和，默认关闭，macOS 无效；
不确定 CPU 拓扑时不要开启，详见 [native 网格内核](native.md#线程池与亲和性)。

各进程在加载内核前创建独立的 `config/dawnduskterminal-native.crash-marker-*.run` 标记。
正常退出时自动删除本进程的标记，共用配置目录的其他运行实例不受影响。
若进程异常终止而遗留标记，或存在旧版 `config/dawnduskterminal-native.crash-marker`，下次启动将禁用 native。

`-Ddawnduskterminal.forceNative=true` 仅在本次启动时忽略崩溃标记，不删除已有证据，也不覆盖显式禁用设置。
确认内核运行稳定后，请先关闭共用该配置目录的全部实例，再删除上述遗留标记以恢复启用。
