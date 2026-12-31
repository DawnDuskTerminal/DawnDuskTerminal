# 挖矿小屋模板

[返回世界生成与群系](README.md)

结构件的选取与布局见 [挖矿小屋装配](mining-hut-assembly.md)。

## 挖矿小屋

`dawnduskterminal:mining_hut` 由 Java 生成，而非通过 jigsaw 拼接。
拼图要求件之间包围盒不相交，而这里的相邻房间共用同一列原木，天然重叠；
另外「墙只在外圈」「凹角两面自己带墙」这类判断依赖整张图，拼图的池子只能按件预枚举。
1.21.1 的 `JigsawPlacement` 确实会把所有已摆件的空间累积成 `VoxelShape` 再判重叠（兄弟分支也查），
但上面这些全局条件它表达不了。

结构类型为 `dawnduskterminal:mining_hut`。
实现见 `structure/MiningHutStructure`，布局规划见 `structure/MiningHutFrame`。
去皮原木是房间的框架，相邻两个房间共用同一条框架，所以格子步进是「边长减一」。
`MiningHutFrame` 中的 S=5、L=7 均为框架间的净跨度；首末行列固定为 S，中间均为 L，
相邻两侧的边长因此必然相等。

一层的形状是**大矩形减四个角的切块**：每个角取两个 0–1 的随机数，分别乘该矩形在 x、y 方向的边长，
就是这两条边各缩进多少（0 表示这一角不挖，两边都收得动才落下这一角）；四个角互不相干。
每个切块按阶梯语法落地：内角件 + 一条摆 `rect` 的臂 + 最外一格 `small`，臂外那一整块切掉。

房间件本身只存地板、四角原木与家具，没有墙：墙全部由 `wall/` 件长在真正露在外面的那一面。
楼板与天花板是两套件：平层楼板用 `floor/<体型>`，天花用 `ceiling/<体型>`。
掉落口与绳梯把楼板那一行并进自己的房间件，不再单独成件；内角格用共用的 `floor/inner_corner`、
`ceiling/inner_corner`。
两套纹不一样（天花是倒扣台阶，地板是平铺板材），地板不会回落到天花板件。

## 件

件按**家族目录**放：一个家族就是一整套件（分类目录齐全），件 id 是
`dawnduskterminal:<家族>/<分类>/<件名>`，例如 `dawnduskterminal:mining_hut/room/rect/furn_04`。
家族名由结构 JSON 的必填字段 `templates` 指定，由 `MiningHutStructure#piece` 组合。

```
data/dawnduskterminal/structure/
  ddt_empty.nbt                 测试共享模板，不属于任何结构家族
  mining_hut/                   家族：本结构这一套件
    air/ base/ ceiling/ edge/ parapet/ post/ wall/
    floor/  平层楼板，按体型共用：floor/large、floor/rect、floor/small、floor/inner_corner
    room/   按体型分目录：large/ rect/ small/ inner_corner/
```

`room/` 再按体型分一层（`large` / `rect` / `small` / `inner_corner`），件名就是角色，
**只有重名的角色才带序号**：`room/rect/furn_01..07`、`room/small/rope_01..02`，
独一件的直接叫 `empty`、`stair`、`chest`、`corner`。
井口不单独成件：绳梯房的**地板那一行**就是井口，往下那一截由 `wellDown` 在 `afterPlace` 里现铺
（见 [装配](mining-hut-assembly.md#装配) 末尾），所以房间件与它自己是同一套坐标，不存在「两处必须同名」。

`mining_hut` 与 `mining_hut_upper` 是同一个家族的两段高度，共用这一套件；换材质的变体另开一个家族目录、
只改 `templates` 字段。**家族目录名会跟着结构 start 存进区块**（件路径是字符串），改造目录等于改名，
老存档里未探索区块的那些房子会掉件（`place` 只记一行 warn）。

每个 y 段各成一件，件里不拖自己用不到的行走。落笔点相对**该楼层的地板行**（层高 5：地板 `+3`、天花 `+8`）。

下表里的路径都省略了家族前缀。

原来的 `foot/*`（墙脚）已经并进 `base/<体型>`：露出边数是确定的（`rect` 1 条、`small` 2 条相邻、
`large` 与内角件 0 条），所以 `base` 用和房间同一个朝向摆放，本地东那一列（`small` 还有本地南）
就是脚。`base/rect` 因此是 6×3×7、`base/small` 是 6×3×6。

| 目录 | 内容 | 件高 | 落笔点 |
|---|---|---|---|
| `room/<体型>/<角色>` | 四角原木与家具；装配时不使用此件中的空气清空室内 | 4 | `+4` |
| `room/large/drop`、`room/small/drop_0N` | 掉落口：**自带带洞的楼板**（最低那一行），件从地板行起 | 5 | `+3` |
| `room/inner_corner/corner` | 凹角整件：两面墙、檐口、凹口；楼板与天花板用按体型共用的那两件 | 4 | `+4` |
| `room/rect/stair` | 楼梯下段，**自己带着带洞的天花板**（最后一行落在 `+8`，就是上一层的地板那一行），最后一遍才落 | 5 | `+4` |
| `room/small/rope_0N` | 绳梯房间：地板上开洞，洞口那一列是绳或「梯子 + 活板门」，往下由 `wellDown` 接着铺 | 5 | `+3` |
| `base/<体型>` | 地基，外墙脚也画在这件里 | 3 | `+0`，只在下面没有房间时摆 |
| `ceiling/<体型>`、`ceiling/inner_corner` | 天花板平面（含横梁），只有一行 | 1 | `+8` |
| `floor/<体型>`、`floor/inner_corner` | 楼板；凹角格那份在凹口那一列存结构空位 | 1 | `+3` |
| `air/<体型>` | 5×3×5 / 5×3×7 / 7×3×7 的纯空气，清每一格的室内四行、天花板上面、地板下面 | 3 | 按世界 y 裁 |
| `air/notch` | 1×7×1 的凹口那一列，最后一遍按件里的内容重写：橡木那族整列空气，塔木那族在楼板/天花板那一行是警示塔木 | 7 | `+4` |
| `wall/<large 或 small>_<door 或 plain>_<n>` | 两列：压在框架线上的墙身 / 外装饰 | 5 | `+4` |
| `parapet/<5 或 7>` | 女儿墙，同长度的变体共用一份；两列（框列 + 外沿） | 2 | `+9` |
| `edge/<5 或 7>` | 墙底下那一条地板外伸；只剩最外那一列 | 1 | `+3` |
| `post/column` | 1×1×1 支撑柱的锚点，材质由家族模板决定，往下的部分由 `afterPlace` 接 | — | — |
| `post/well` | 1×1×1 的一格绳：绳梯房井口下面那一小段，往下由 `afterPlace` 照横截面铺 | 1 | — |
| `post/well_ladder` | 2×1×1：一格梯子（局部 `1,0,0`）+ 并排一格橡木活板门（局部 `0,0,0`） | 1 | — |

### 房间角色

件名中的角色字段用于装配，无需解析模板内容。

| 角色 | 含义 | 受什么约束 |
|---|---|---|
| `empty` | 空地，只有四角原木与地板 | 门后、楼梯顶、楼梯两端必空（本层两端与上一层两端共四格），楼梯正上方那一格也必空；其余按权重 |
| `furn` | 普通家具房间 | 按权重 |
| `chest` | 宝箱房，箱子是件里自带的方块 | 每座至少一间（先挑格），只有 `rect` 有这件 |
| `rope` | 绳梯，从下层上到本层（占下层室内最上面三格） | 下层重叠格必须全是空地房，或下方没有建筑 |
| `drop` | 地板上有洞，直接掉到下层 | 有下层，且下层重叠格全是空地房 |
| `stair` | 楼梯下段：本层 `+4..+8` 斜上去，`+8` 那行是带洞的天花板 | 有上一层，且能找到位置、体型、朝向都对得上的格 |

**哪个体型能出哪个角色，只由「那个体型目录下有没有这个角色的件」决定**，代码里没有硬编码矩阵：
每个角色都有 `roomsOf(体型, 角色).isEmpty()` 的守卫，放一件 `room/rect/rope_01`，`rect` 就立刻能出绳梯房。

角色的抽取概率按体型各一套（`MiningHutStructure.ROOM_WEIGHTS`），顺序是空地 / 家具 / 宝箱 / 掉落口 / 绳梯 / 楼梯：

| 体型 | 空地 | 家具 | 宝箱 | 掉落口 | 绳梯 | 楼梯 |
|---|---|---|---|---|---|---|
| `large` | 45 | 42 | — | 6 | 3 | 4 |
| `rect` | 15 | 70 | 3 | 3 | 4 | 5 |
| `small` | 20 | 65 | — | 3 | 9 | 3 |

宝箱房比三种跨层件更稀；空房间在 `large` 最多、`rect` 最少。
宝箱房**每座房子至少一间**，靠挑格子的次序保证：一层里先挑宝箱房（`pickChest`），
再挑楼梯，最后挑门，剩下的格子按权重抽（见 [装配](mining-hut-assembly.md#装配)）。
一座房子只占一次，其余宝箱房仍按权重抽；所有层都没挑到时 `ensureChestRoom` 兜底，
拿一间 rect 房换掉（先空地后家具）。
每层仍有一部**强制**的上下楼（底层一部绳梯、有上一层时一部楼梯），否则多层房子会接不上；
强制的那部不看权重，权重只管「额外还能不能再挂一部」

**凹角件的凹口**（局部 `6,6`）分三处处理：

- `room/inner_corner` 存空气：这一段本来就不该有东西。
- `floor/inner_corner` 存结构空位（`minecraft:structure_void`）：它铺在楼板平面上，
  而那个位置正好是下层天花板。`BandProcessor` 对结构空位一律不落笔，
  于是这一格由下层的天花板留着，底层则是地形原样——第二层及以上的场合靠的就是这条。
  因此内角格在写入空气的阶段不得清除地板行，见 [装配](mining-hut-assembly.md#装配)。
- `ceiling/inner_corner` 是 `ceiling/large` 把凹口那一角挖掉：否则天花板会在凹口补回一根原木。

写得到这一列的有三类：这一格自己的天花板件与女儿墙件、紧邻两格画在共用框架线上的框架、
以及上一层的地板。凹角件在凹口那一角摆的方块（塔木那族是警示塔木）就压在框架线上，
所以凹角格排在一层的最后落笔（`MiningHutStructure#innerCornersLast`），它的件才盖得住邻居的框架。
天花板还分两批：普通格先摆、墙随后、凹角格最后——墙件最上一行（`+8`）是錾制/封装塔木梁，
与天花板在同一行，比普通格的天花板落笔晚。

整座结构摆完之后还有一遍 `placeNotches`，用家族自己的 `air/notch` 把那一列从楼面往上再写一遍，
由件决定这一列长什么样：橡木那族整列空气，塔木那族在楼板/天花板那一行是警示塔木——
楼板与上一层天花板是同一行，那一行也就是两块警示塔木共用的位置。
这一遍排在件列表最后，同一个区块里谁后摆都一样。

件的来源是建造存档里的整件，导出时按上表的 y 段一段段另存（切分脚本是一次性的，不留在仓库里）。
改件之后照上表重新截一段、拷回 `structure/mining_hut/` 即可；凹角那三处按本节说明处理。

件文件必须是 **gzip 压缩的 NBT**。`StructureTemplateManager.readStructure` 走的是
`NbtIo.readCompressed`，裸 NBT 会抛 `ZipException: Not in GZIP format`；而 `get` 把异常吞成空的
`Optional`，`place` 只记一行日志就跳过那一件，症状是这类件在整个维度里都不出现，存档本身不报错。
结构方块的 SAVE 写出来的本来就是 gzip（`save` 用 `NbtIo.writeCompressed`），用脚本另存时也要压缩。
`StructureTemplateTests` 验证全部结构件，详见 [模板与结构检查](../../development/testing.md#模板与结构检查)。

### BandProcessor

`structure/BandProcessor` 管三件事：

1. 按世界 y 裁区间：`air/` 清空件只有 3 行，要清 4 行就按件高分段（`clearBand`），每段裁到自己那一段。
2. 一件分两遍落笔：先只落空气（`Phase.AIR`）把地形挖开，再只落实体方块（`Phase.SOLID`）。
   顺序反过来的话，后摆那件的空气会把前一件摆在框架线上的家具（树皮、栏杆、门）擦掉。
3. 结构空位（`minecraft:structure_void`）一律不落笔。原版只在拼图里认这个块，
   本模组自己往 `StructurePiecesBuilder` 里塞件，所以在这里补上同一条语义。

**这三个参数必须进编解码器。** 件是跟着结构 start 一起写进区块的，玩家分次探索时 start 从磁盘读回来再落笔；
只写 `processor_type`、把 `min_y` / `max_y` / `phase` 丢掉的写法，读回来就全变成「无窗口 + ALL」——
清空件会多写两行空气、把上一层的天花板擦掉，同一份种子在不同探索顺序下长出的房子就不一样
（一次性生成与分次探索的结果对不上，找起来极其费劲）。`StructureTemplateTests`
用原版 `StructureProcessorType.SINGLE_CODEC` 来回编解码钉住这条；旧存档缺这几个字段时按默认值读回，
不会把整座结构丢掉。

## 改件流程

`/ddt pieces` 把件摆成一张网格：每件占一格 14，格子底下垫一层（边框红羊毛、中间玻璃），
井段件（`post/well*`）顶上再垫一格红羊毛（里面是梯子与活板门，半空里没有附着面会掉），
两个结构方块上面各一块告示牌（中文名 / 件路径 / 尺寸）。**同一组排在同一段行里，换组另起一行**。

**网格朝你面朝的方向铺**：行沿你看的方向一格一格远去，列排在右手边，起点在你脚前两格，
所以铺到哪一块由你站着朝哪看决定，不会朝背后长出去。
垫层贴着件底下面**一格**：边框红羊毛、中间玻璃。玻璃是实心的，掉下来的方块有人接住，
又能透过它看见件的底面与最底那一层；件里的洞只有一格深，跳得上来。

件本身**一律不转**：所有件的正面固定朝世界东（件的本地 east）。
结构方块的 SAVE 只按世界里的方块读（`StructureBlockEntity#saveStructure` 走 `fillFromWorld`，
不看 rotation），件转过一次，SAVE 就会把旋转烘进件文件里。
所以要正面朝你只能调站位，不能转件。

**按段分块，一段一行**，顺序固定：

| 顺序 | 段 | 组内顺序 |
|---|---|---|
| 1 | 其余件：`post/`、`air/`、根目录的 `ddt_empty` | 按路径 |
| 2 | `floor/` | 体型 `small` → `rect` → `large` → `inner_corner` |
| 3 | `ceiling/` | 同上 |
| 4 | `base/` | 同上（`inner_corner` 在最后） |
| 5 | `edge/` | 长度 `5` → `7` |
| 6 | `parapet/` | 长度 `5` → `7`，`inner_corner` 在最后 |
| 7 | `room/<体型>` | 每种体型一组，组内按 空地 → 宝箱 → 楼梯 → 掉落口 → 绳梯 → 家具 |
| 8 | `wall/` | 短边一组、长边一组，组内按路径 |

段与组内顺序都由 `sectionRank` / `kindRank` / `roleRank` 算（`MiningHutPlacer`），
同一组只允许连续出现一段，用例 `catalogueOrdersPiecesBySection` 钉住这几条。

三种用法：

| 命令 | 摆什么 |
|---|---|
| `/ddt pieces` | 整个命名空间的全部件（含测试模板 `ddt_empty`） |
| `/ddt pieces <结构>` | 这个结构家族的那一套件，按分类分块 |
| `/ddt pieces <结构> <目录>` | 只摆一个分类，例如 `/ddt pieces mining_hut room` |

`<结构>` 只接受 `dawnduskterminal:mining_hut` 类型的结构。
暮色橡木与塔木可选 `mining_hut`、`mining_hut_upper`、`towerwood_mining_hut` 和 `towerwood_mining_hut_upper`。
其余六种可用的结构 ID 见[群系变体](mining-hut-assembly.md#群系变体)。
结构件由代码按目录取名；jigsaw 结构需要从模板池递归推导结构件，不在此命令的支持范围内。
`<目录>` 使用 `MiningHutStructure.PIECE_DIRS` 中的九个名称，并提供补全。
目录摆位由 `MiningHutPlacer.layout` 计算，不访问世界，由两项测试直接检查。
`/ddt mining_hut_dump` 将附近挖矿小屋的结构件包围盒导出至运行目录的 `mining_hut_dump.txt`。

**每件两个结构方块，躺在件对角线两端、各出格一格（y 也一样）**：

| 位置 | 模式 | 用途 |
|---|---|---|
| `min - (1,1,1)` | SAVE | 名字就是件的 id，原点与尺寸都按件的包围盒填好，点 SAVE 直接写对 |
| `max + (1,1,1)` | CORNER | 同一对角的另一端，点 DETECT 时复核盒子 |

两个结构方块**上面各立一块告示牌**（中文名 / 件路径 / 尺寸），朝向跟摆命令的人一致：
用原版「玩家自己放牌子」的换算（`RotationSegment`，四向即 0/4/8/12），所以你站在原点这边看，
每块牌子都正对着你。

两个方块都在件的外面，不会被存进件里；结构方块里的原点与角点都是**相对自己**的坐标。
点 SAVE 写到 `run/<端>/generated/dawnduskterminal/structures/<路径>.nbt`，
拷回 `src/main/resources/data/dawnduskterminal/structure/<家族>/` 即可。件的原点由结构方块的范围保持；
改动超出包围盒时先改大结构方块的范围。

`MiningHutFrame` 的不变量由 `src/test/java/.../MiningHutFrameTest` 检查，执行 `./gradlew frameCheck`，
已挂进 `check`，因此 `./gradlew build` 会一并跑。检查项：边长只取 5 或 7、格子不重叠、
相邻两侧边长相等、`large` 不贴轮廓、内角件落在 7×7 格上、同种子可复现。
`./gradlew frameCheck -PframeShow` 会把前几个种子的平面图打出来。
