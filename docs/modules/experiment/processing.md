# 拆解与食物加工

[返回模块入口](README.md)

## 051：拆解台

`block/Experiment051Block` 使用暮色森林拆解台的方块属性，硬度 2.5，进入 `#minecraft:mineable/axe`。
状态 `active` 表示燃料燃烧，激活时使用专用贴图并发出 13 级光照。
每次 `animateTick` 有 10% 概率播放熔炉燃烧音，不生成有朝向的熔炉烟火粒子。

`block/entity/Experiment051BlockEntity` 只拆解、不收经验、不切换配方，消耗燃料并直接产出。
机器刻参照原版熔炉，产物为 3×3 网格；任何一格无法容纳时停工并清零进度。
`crafting/UncraftingResolver` 依次查找反向合成配方、暮色森林拆解配方、熔炼回退，取首个结果。
布局保留拆解台的宽高，再映射至 3×3 网格。
`compat/TwilightUncrafting` 直接引用 `TFRecipes`、`UncraftingRecipe` 与 `TFConfig`。
重新扫描只发生于原料更换、数量增加、数量不足或 `RecipeManager` 因重载更换时。

拆解配方的字段、顺序约束与产物表见 [拆解](../../reference/crafting/recipes.md#十-拆解)。
菜单为 `modules/experiment/inventory/Experiment051Menu`，屏幕为 `modules/experiment/client/Experiment051Screen`。
面板 `textures/gui/experiment_051.png` 为 186×166。
火焰与箭头使用原版 `container/furnace/lit_progress`、`container/furnace/burn_progress`。
底图位置须与菜单的 `FLAME_`、`ARROW_` 常量对齐。
菜单类型使用 `IMenuTypeExtension.create`，通过 `writeClientSideData` 传递方块坐标。
漏斗顶面输入原料、侧面输入燃料、底面抽取产物，界面和自动化共用 `canPlaceItem`。
方块有普通与激活两套 `cube_bottom_top` 模型。
`gametest/Experiment051Tests` 直接调用 `serverTick` 验证机器行为。

## 004：食物加速熔炉

`block/Experiment004Block` 继承 `AbstractFurnaceBlock`，使用 `facing` 与 `lit` 状态。
方块实体独立实现三格容器，因为原版静态 `serverTick` 与私有烧炼时间计算不能直接覆写。
产物带 `DataComponents.FOOD` 时耗时减半，例如 200 tick 变为 100 tick。
四个数据槽的索引与原版熔炉一致。

`modules/experiment/inventory/Experiment004Menu` 与 `modules/experiment/client/Experiment004Screen` 分别继承抽象熔炉菜单和屏幕。
菜单类型必须独立注册为 `experiment_004`，不能继承写死 `MenuType.FURNACE` 的 `FurnaceMenu`。
客户端使用空容器并靠槽位同步，无须传递坐标。
产物槽按 `recipesUsed` 结算经验，在取出产物或破坏方块时释放。
贴图、火焰、箭头与配方书沿用原版熔炉；不生成烟火粒子，环境燃烧音概率为 10%。
八个方块状态变体对应朝向与亮灭，模型使用 `minecraft:block/orientable`。
正面贴图为 `experiment_004_forward[_active]`，其余五面使用 `experiment_004`。
测试入口为 `gametest/Experiment004Tests`。
