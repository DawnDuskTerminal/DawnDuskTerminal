# 配置项

[返回开发与构建](README.md)

配置项定义在 `config/DdtConfig` 中，类型为 NeoForge 的 COMMON。

配置文件为游戏目录下的 `config/dawnduskterminal-common.toml`。
修改配置后需要重启游戏方可生效。

每个取值方法均设有回退默认值：配置尚未加载时返回该默认值，而不抛出异常。

## lighting

- `sun_angle_max`：太阳最大高度角，单位为度，默认值 20.0，取值范围为 0 至 90；
  其取值方法在配置缺失时回退为 20.0。
  该配置项同时影响服务端的 `ChronoLine` 与客户端天空。
  客户端天空按 `0.25 - param * sun_angle_max / 360` 换算为原版的 `timeOfDay`，参见 `mixin/ClientLevelTimeOfDayMixin`。
- `sky_light_by_distance`：默认值为 true。
  取值为 true 时，天光依据坐标沿晨昏线两侧衰减；
  取值为 false 时，该维度内的天光恒为 15。
- `sky_light_day`：昼侧最远处的天光，默认值 15，取值范围为 0 至 15。
- `sky_light_center`：晨昏线上的天光，默认值 14，取值范围为 0 至 15。
- `sky_light_night`：夜侧最远处的天光，默认值 12，取值范围为 0 至 15。

天光上限只决定画面亮度，不决定刷怪。
刷怪判定读的是另一份量：`ChronoSkyLight.localSkyDarken` 按坐标给出压暗量，昼侧为 0、晨昏线上为 5、夜侧为 11，
`mixin/MonsterSpawnLightMixin` 用它替换原版刷怪判定里的全维度压暗量。
因此调低 `sky_light_night` 不会让夜侧多刷怪，改这两组值也不会互相牵连。
详见 [夜侧刷怪规则](../reference/worldgen/spawning.md#夜侧才刷怪)。

## chrono_line

- `max_distance`：即 `ChronoLine.param` 的除数，同时决定坐标折算至最大太阳角所需的距离。
  默认值 5000.0，取值范围为 16 至 1000000。
- `normal_override`：默认值为空字符串。
  填写 `x,z` 可固定晨昏线法向，非法输入将回退为随机取值。
  取空字符串表示每个世界在创建时随机确定法向：以朝东为基准，抖动幅度为正负 30 度，随后再随机决定是否翻转至朝西。

## portal

- `cooldown_ticks`：默认值 100，取值范围为 0 至 72000。
- `entity_debuff`：默认值 true。

说明：传送改为即时执行之后，上述两个配置项已无读取方，属于遗留配置，保留仅为兼容既有配置文件。

## compat

- `tolerate_feature_cycles`：默认值 true。
  取值为 true 时，以可容忍特征环的排序实现替换原版的 `FeatureSorter`。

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

native 在加载成功时会于 `config/dawnduskterminal-native.crash-marker` 写入标记，进程正常退出时自动删除该标记。
若上一次进程发生硬崩溃，标记将被保留，下一次启动时据此自动禁用 native；
确认运行稳定后删除该文件即可恢复启用。

`-Ddawnduskterminal.forceNative=true` 可在单次启动中忽略该标记。
