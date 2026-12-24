# 基础物品与食物

[返回模块入口](README.md)

## 001、007、008、017 与普通装备

001 是合成台方块，注册于 `modules/experiment/content/Experiment001`。
007 与 017 共用 `meleeAttributes`，面板为近战伤害 4、攻击速度 5，不设置工具等级。
两者的耐久均为 250，附魔值为 15，近战命中消耗 1 点耐久。
两者适用原版剑的近战与耐久附魔规则。
两者使用原版基础攻击修饰符 ID，属性保存在各自物品栈组件中，保证提示显示最终面板值。
玩家攻击力底数为 1、攻击速度底数为 4，因此修饰符分别为 +3 与 +1。
008 提供 5 点饥饿值与 5 点饱和度，饱和度系数为 0.5。
`FoodProperties` 的饱和度点数为「系数 × 饥饿值 × 2」。
普通工具与物品的完整序号分配以 `ExperimentRegistry` 与 `CreativeTabRegistry` 为准。

## 011：盘子

`modules/experiment/entity/Experiment011PlateEntity` 是无重力、静止的展示实体，碰撞箱为 `14/16 × 1/16 × 14/16`。
`item/Experiment011Item` 只接受朝上的放置面，高度取支撑方块碰撞箱的 `bounds().maxY`。
上方 1 像素空间被占用时拒绝摆放。

盘中只能展示一件物品，同步字段为 `DATA_DISPLAYED`，存档键为 `displayed`。
持物右键放入，空手右键取出，潜行空手右键收回盘子；破坏时盘子与展示物一同掉落。

`modules/experiment/client/Experiment011PlateRenderer` 使用 `textures/block/experment_011.png`。
文件名中的 `experment` 必须保留，以免破坏资源引用。
盘面取中央 14×14 像素，四侧各取一行像素。
展示尺度为 12 像素，必须渲染实际模型，不能用粒子贴图替代。

- 方块物品交给方块渲染器，原点补偿为 `translate(-0.5, 0, -0.5)`。
- 其余物品使用 `ItemRenderer#renderStatic` 的 `FIXED` 上下文，旋转为 `XP(-90)` 与 `YP(180)`。
  原版物品渲染器已经平移 `(-0.5, -0.5, -0.5)`，不得重复补偿。

## 012：杯子

`block/Experiment012Block` 继承 `BushBlock`，状态 `cups` 为 1 至 3。
每只杯子尺寸为 4×6×4 像素，位于格底；多只杯子水平错开放置，不向上堆叠。
摆位取原版海泡菜模型的起点：一只居中，两只为 `(3,3)` 与 `(8,8)`，三只为 `(6,9)`、`(2,2)`、`(8,4)`。
碰撞箱取各杯子形状的并集。
`canBeReplaced` 允许同物品继续放置，`getStateForPlacement` 增加杯数。
战利品表按 `cups` 掉落 1 至 3 件。

三个 `experiment_012_1/2/3` 模型均为 `minecraft:cutout`。
方块贴图为 `textures/block/experiment_012.png`，边带取 5 至 11 行，顶面取 1 至 5 行。
物品图标独立使用 `textures/item/experiment_012.png`。

## 019：血橙树苗

`block/Experiment019Block` 继承 `SaplingBlock`，只能立于 `#minecraft:dirt` 或耕地上。
支撑消失时植物掉落自身。
树苗可以自然生长，也可以使用骨粉催长，盆栽形态保持不变。
挖掘结果的血橙树叶可获得试验物品008，原处保留普通血橙树叶。
模型使用 `minecraft:block/cross` 与 `minecraft:cutout`，贴图引用 `item/experiment_019`。
物品模型使用 `item/generated`。
模组方块的透明裁剪由模型 `render_type` 指定，不依赖已废弃的植物渲染层注册方式。

## 020：随机效果食物

`item/Experiment020Item#rollEffects` 在食用时生成效果表，随机源由参数传入以供测试。
食物提供 20 点饥饿值与 20 点饱和度。
每次随机选择 0 至 3 个互不相同的 I 级效果，各持续 10 至 300 秒。
候选池排除三个瞬发效果。
非原版效果还要求能在 `BuiltInRegistries.POTION` 中找到对应药水瓶，原版效果不受该条件限制。
效果表本身随机，不能以固定的 `FoodProperties#effects` 替代。

## 104：两段式食物

`modules/experiment/content/Experiment104` 注册不可堆叠的 104 与 `experiment_104_half`。
首次食用通过 `usingConvertsTo` 将物品替换为半块，第二次消耗半块。
每次提供 10 点营养与 0.6 的饱和度系数，即 12 点饱和度；两次合计为 20 与 24。
半块没有 `usingConvertsTo`，只能通过食用产生。
半块必须先于 104 注册，因为 104 的注册回调需要取得半块物品栈。

## 061、070、074：不明肉块

三件物品共用 `item/UnknownMeatItem.FOOD`，仅贴图不同。
营养为 2，饱和度系数为 0.3，即 1.2 点饱和度。
食用时独立判定两次：30% 概率获得 30 秒饥饿，30% 概率获得 5 秒中毒。
固定效果表使用 NeoForge 的 `Supplier` 重载，在服务端由原版食物逻辑判定。
描述键为各物品描述 ID 加 `.desc`，显示为「不明肉块」。

## 114：可食用方块

`block/Experiment114Block` 复制暮色森林 115 的状态、形状与红石机制。
状态名仍为 `omnomnom`（0 至 7）与 `regenerate`，不得因整理文档而修改注册或存档字段。
与 115 的差异如下。

- 放置时为完整 8 片，对缺口使用 114 一次补满，潜行收回要求方块完整。
- 每消耗一片随机播放恶魂受伤音效。
- 撒红石粉后的方块不随机补片，改为接收红石信号时随机播放恶魂受伤音效。
  同一位置已有计划方块刻时不重复发声，避免多轮邻居更新产生重复音效。

`item/Experiment114Item` 提供 32 点营养与 0.3 的饱和度系数。
对自身方块使用时优先交给方块；非潜行时尝试放置，无法放置时才食用。
食用完成后在服务端以随机音高与音量播放 `entity.ghast.hurt`。
方块没有随机刻。

模型与侧、底、切口贴图沿用 `twilightforest:block/experiment115/*` 和 `twilightforest:block/blank`。
顶面使用 `dawnduskterminal:block/experiment114_top`。
16 个模型对应片数与 `regenerate` 的组合；再生模型的父模型必须指向本模组命名空间。
再生模型只覆盖 `top_2`，`top` 从父模型继承。

## 076：反应方块

`experiment_076` 为 15 级光源方块，有独立方块实体，服务端与客户端均无 ticker。
`modules/experiment/client/Experiment076Renderer` 渲染世界外观，`Experiment076ItemRenderer` 渲染物品。
两者共用 `Experiment076Cube`，六个面每 tick 各选候选贴图，保持满亮。
物品模型使用 `builtin/entity` 并配置完整方块的 `display`，方块回退模型为 `cube_all`。

仅 `playerWillDestroy` 触发砷铅铁反应堆反应，替换或爆炸破坏不触发。
计数超过 5 时，3×3×3 内不得留下假金块或假钻石块；推进到 120 时以 `reactor_debris` 填充塌陷区域。
反应为全局过程，测试结束必须调用 `clear()` 并恢复场地。
方块掉落自身，进入 `#minecraft:mineable/pickaxe`。
`gametest/Experiment076Tests` 检查注册、反应与资源，外观仍须客户端验收。
