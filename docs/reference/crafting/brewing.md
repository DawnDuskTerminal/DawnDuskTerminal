# 药水与炼药配方

[返回合成与标签](README.md)

## 十三 稳定药水的炼药

药水没有数据包形式：1.21.1 的炼药配方硬编码在 `PotionBrewing#addVanillaMixes` 里，
模组只能挂 `RegisterBrewingRecipesEvent` 往那份表上补，写法在 `registry/PotionRegistry#registerBrewingRecipes`。

| 步骤 | 上格原料 | 下面那瓶 | 产物 |
|---|---|---|---|
| 起手 | 繁缕菜 | 粗制的药水 | 稳定药水（本型，3 分钟） |
| 起手（失败分支） | 繁缕菜 | 水瓶子 | 平凡药水 |
| 延长 | 红石 | 稳定药水 | 稳定药水（延长型，8 分钟） |
| 喷溅 | 火药 | 稳定药水 | 喷溅型稳定药水 |
| 滞留 | 龙息 | 喷溅型稳定药水 | 滞留型稳定药水 |

- 繁缕菜（`stellaria_veges`）是 [仙灵石竹](../worldgen/fairy-dianthus.md#仙灵石竹) 的产物。
  它当起手原料用，但**起手那一条不是原版规则**：原版的药水规则只按「物品 → 物品」换内容，
  拿粗制的药水去酿只会得到一只 `minecraft:potion` 里装着本模组的药水，
  换不出模组自己那件 `stability_potion`。
  所以起手走 NeoForge 的 `IBrewingRecipe`（`crafting/ChickweedStabilityBrewing`）：
  它在 `PotionBrewing#mix` 里排在原版规则之前，拿到的是整个物品栈，于是能按药水内容认输入。
- 「水瓶子 → 平凡药水」是单独一条原版规则（`addMix`），
  与原版起手原料的失败分支一致，不经过上面那条自定义配方。
- 两种时长各是一个药水 ID（`stability` 与 `long_stability`），但共用同一个翻译键，
  与原版的 `swiftness` / `long_swiftness` 一致，具体时长由提示框里的效果行显示。
- 三种瓶型是三个物品，都要先用 `addContainer` 登记成容器，
  否则酿造台下面三个槽连放都不让放（判据是 `PotionBrewing#isInput`）。
- 默认药水内容（`ModifyDefaultComponentsEvent` 补的那份）取本型 3 分钟，
  与最基础的那条配方产物一致。
- 两瓶投掷型照原版那两瓶的行为走，各有一处要补：
  发射器在 `PotionRegistry#registerDispenserBehaviors` 里登记 `ProjectileDispenseBehavior`（否则只会扔出一件物品）；
  滞留型的落地判定由 `mixin/ThrownPotionLingeringMixin` 放宽，
  原版 `ThrownPotion#isLingering` 只认物品本身，不放宽的话模组这瓶只会按喷溅结算。
- `gametest/StabilityPotionTests` 把四条链各酿一遍，
  并钉住三种瓶型的默认内容、时长与颜色，最后一例还反射问了一次滞留型的落地判定。

## 十四 复方侵蚀药水

稳定药水在酿造台上加一罐不稳定液体（`portal_bucket`）酿成「复方侵蚀药水」：
药水放下面、罐放上格，酿完那一格变回苍穹罐。

| 步骤 | 上格原料 | 下面那瓶 | 产物 |
|---|---|---|---|
| 加罐 | 罐装的不稳定液体 | 稳定药水（本型，3 分钟） | 复方侵蚀药水（本型，45 秒） |
| 加罐 | 罐装的不稳定液体 | 稳定药水（延长型，8 分钟） | 复方侵蚀药水（延长型，1 分 30 秒） |
| 延长 | 红石 | 复方侵蚀药水（本型） | 复方侵蚀药水（延长型） |
| 喷溅 | 火药 | 复方侵蚀药水 | 喷溅型复方侵蚀药水 |
| 滞留 | 龙息 | 喷溅型复方侵蚀药水 | 滞留型复方侵蚀药水 |

- 「加罐」那一条不是 `addMix`：原版的药水规则只按瓶里的药水换内容、瓶子本身不变，
  酿出来会是 `stability_potion` 里装着 `compound_erosion`，而不是模组自己那件 `compound_erosion_potion`。
  它走 NeoForge 的 `addRecipe(Ingredient, Ingredient, ItemStack)`，
  输入侧由 `registry/PotionRegistry#potionBottle` 生成
  （`DataComponentIngredient` 非严格模式，比对物品与 `potion_contents`），本型与延长型各一条。
- 这一条写成 NeoForge 自带的 `BrewingRecipe` 而不是自写 `IBrewingRecipe`，是为了 JEI：
  它的酿造页只模拟 `potionMixes` 与 `containerMixes` 两张表，自写的 `IBrewingRecipe` 不在其中，
  按 R 查不到产物、按 U 查不到原料；它给 NeoForge 自带的 `BrewingRecipe` 单独挂了一条扩展
  （`neoforge/platform/BrewingRecipeCategoryExtension`），只有这一类进得了那一页。
- 已知的差距：JEI 对没登记子类型的物品只算一个 UID，上面两条配方算出来是同一个 UID，
  界面上只显示本型那一条。酿造本身两档都在，`gametest/CompoundErosionTests` 钉着。
- 两档各出各的，与原版的 `long_*` 一样参与后续酿造
  （原版就有 `long_night_vision` + 发酵蛛眼 → `long_invisibility`）：
  本型进本型、延长型进延长型，瓶子都是同一件，只有瓶里的药水换档。
- 空罐不用另写：两桶流体（`portal_bucket`、`enthu_fluid_bucket`）都是 `item/CanocanBucketItem`，
  剩余物是苍穹罐（`canocan`）——原版那套 `craftRemainder` 写死铁桶，这里换成物品栈敏感的钩子。
  NeoForge 补过的 `BrewingStandBlockEntity#doBrew` 会把原料的剩余物写回原料槽，
  所以酿完之后那一格变回一个苍穹罐。这也是酿造台上唯一会退还容器的原料。
- 三种瓶型与稳定那三瓶同构：同样的 `addContainer` 登记、同样的红石/火药/龙息三条规则、
  同样挂进客户端取色与发射器（`PotionRegistry#registerDispenserBehaviors`）。
- 效果 `compound_erosion`（`world/CompoundErosionEffect`）每 2 秒造成 3 点 `stability` 接触伤害，
  与泡在不稳定液体里那一下是同一个伤害类型，同时也播 `portal_hurt`；
  颜色与 `stability` 一样是 `0x7F159E`，所以两瓶药水看起来完全相同。
- 节拍按剩余时长取 40 的倍数，这是 `PortalSicknessEffect` 用的同一条写法。
  45 秒的 900 tick 不是 40 的倍数，因此第一下落在 880 tick，也就是喝下 1 秒之后。
- `gametest/CompoundErosionTests` 钉住加罐与空罐、四条酿造链、默认内容、时长与颜色，
  以及伤害的节拍、数值与伤害类型。
