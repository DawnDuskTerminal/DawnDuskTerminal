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

## 从建门到传送

1. `PortalShape` 检查水池及池边；`PortalBuilder` 将通过判定的水面替换为门方块。
2. 门方块与 `PortalTrigger` 分别处理接触和门体有效性，随后进入线路的传送流程。
3. `PortalTeleporter` 执行传送，先查 `PortalLinks` 的成对绑定；`PortalState` 保存主世界线路的玩家回程坐标。
4. 主世界线路未绑定时由 `ArrivalGate` 按暮色森林的生成门结构建出到达门，并绑定来源门。
5. 暮色森林与下界线路由 `RouteExit` 查找同线路出口，必要时生成新门，并绑定来源门。

`noise_settings/chrono.json` 的 `default_fluid` 必须保留 `dawnduskterminal:portal_fluid`，供多个 Mixin 识别维度。
建门尺寸、落点预算、稳定效果与兜底行为见 [传送门与流体](../../reference/portal.md)。
测试入口为 `PortalShapeTests`、`PortalTeleporterTests` 与 `PortalWaterfallTests`。
