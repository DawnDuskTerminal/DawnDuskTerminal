# 传送线路与实现入口

[返回模块入口](README.md)

## 线路与门方块

`PortalRoute` 根据门方块与当前维度判断线路和目的地。
每条线路仅在晨昏线和对应外部维度间往返；装饰瀑布不对应传送线路。

| 线路 | 门方块 | 触发材料 |
|---|---|---|
| 晨昏线 ↔ 主世界 | `portal_fluid` | 在植物水池投入封装灰尘 |
| 晨昏线 ↔ 暮色森林 | `twilight_portal` | 暮色森林侧用封装灰尘，晨昏线侧用钻石 |
| 晨昏线 ↔ 下界 | `nether_gate` | 晨昏线侧用打火石点燃竖直门框 |

## 维度加载画面

`ChronoLoadingScreen` 通过 NeoForge 为进入和离开晨昏线的传送注册加载画面。
只有玩家在晨昏线死亡并在其他维度重生时，才会随机抽取高塔恶魂短片。
每次符合条件的重生只抽取一次，播放概率为 25%。
判定以实际重生维度为准，即使重生点失效后返回主世界，也可触发短片。
目标区块提前就绪后，玩家可按空格跳过短片，或等待短片和卷帘音效自然结束。
若在区块就绪前按住空格，须松开后重新按下才能跳过。
若短片播完时区块仍在加载，界面将保留点亮回纹的末帧。
在聊天栏输入客户端命令 `/ddtfilm next` 可指定下一次进入或离开晨昏线时播放短片。
该命令无需管理员权限，不受死亡条件限制，且仅生效一次。
客户端日志以“晨昏线加载画面”记录每次进出时选用的画面。
其余传送随机选取牛头人迷宫、黑松骑士要塞、黑暗高塔或终焉高原城堡主题。
这些静态背景使用方块图集中的暮色森林纹理，布局沿用[旧版加载画面][tf-loading]。
一次传送的切换世界与等待区块阶段共用同一画面，短片连续播放。
使用静态画面时，目标区块就绪后即进入世界。
所有画面均沿用原版的等待超时，断开连接时停止播放。

[tf-loading]: https://github.com/TeamTwilight/twilightforest/blob/1.21.1/src/main/disabled/client/LoadingScreen.java

## 从建门到传送

1. `PortalShape` 检查水池及池边；`PortalBuilder` 将通过判定的水面替换为门方块。
2. 门方块与 `PortalTrigger` 分别处理接触和门体有效性，随后进入线路的传送流程。
3. `PortalTeleporter` 执行传送，先查 `PortalLinks` 的成对绑定；`PortalState` 保存主世界线路的玩家回程坐标。
4. 主世界线路未绑定时由 `ArrivalGate` 按暮色森林的生成门结构建出到达门，并绑定来源门。
5. 暮色森林与下界线路由 `RouteExit` 查找同线路出口，必要时生成新门，并绑定来源门。

`noise_settings/chrono.json` 的 `default_fluid` 必须保留 `dawnduskterminal:portal_fluid`，供多个 Mixin 识别维度。
建门尺寸、落点预算、稳定效果与兜底行为见 [传送门与流体](../../reference/portal.md)。
测试入口为 `PortalShapeTests`、`PortalTeleporterTests` 与 `PortalWaterfallTests`。
