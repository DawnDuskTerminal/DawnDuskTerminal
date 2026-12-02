# 115 再生机

[返回模块入口](README.md)

## 启动条件

`block/E115RegeneratorBlock` 与 `block/entity/E115RegeneratorBlockEntity` 注册为 `e_115_regenerator`。
工作要求顶面为完整且撒过红石粉的 115，即 `omnomnom=0`、`regenerate=true`，并存在水平侧面红石信号。
顶部 115 不消耗，产物格已满时停工。
只查询四个水平方向的 `Level#getSignal`，不使用 `hasNeighborSignal`。
完整撒粉的 115 自身会发出 `15 - omnomnom × 2` 的信号，计入顶面会使机器持续误启动。
状态属性按名称读取，方块本身直接引用暮色森林注册项。

## 产出速率

方块实体每 tick 判定 `random.nextInt(4096) < 3`，命中产出一件 115。
期望间隔为 `4096/3` tick，在 20 TPS 下约 68.3 秒，与默认随机刻的补片速度一致。
机器不保存进度，也没有进度条。
产出时播放 `block.wool.place`；工作时每次 `animateTick` 生成一颗 `particle_carminite_ember`。

## 容器、界面与自动化

仅空手点击才会打开界面。
持有 115 时返回 `SKIP_DEFAULT_BLOCK_INTERACTION`，允许优先放置且不在放置失败后误开界面。
容器只有一个产物槽，任何面都不能输入，漏斗只能从底面抽取，比较器按填充度输出。
菜单使用 `IMenuTypeExtension.create`，打开时通过 `writeClientSideData` 传坐标。

菜单在 `modules/machine/inventory/E115RegeneratorMenu`，界面在 `modules/machine/client/E115RegeneratorScreen`。
两者共用 `textures/gui/e_115_regenerator.png`。
画布为 256×256，面板为左上角的 176×166；产物槽 `(80,35)`，背包 `(8,84)`，快捷栏 `(8,142)`。
方块无状态，模型为 `cube_bottom_top`，进入主栏目与 `#minecraft:mineable/pickaxe`。
测试入口为 `gametest/E115RegeneratorTests`。
