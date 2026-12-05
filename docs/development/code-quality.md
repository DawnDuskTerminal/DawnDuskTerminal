# 静态检查与告警处置

[返回开发与构建](README.md)

## 导出

告警由 IDEA Ultimate 的离线检查导出，不依赖人工点击。

```bash
rm -rf /tmp/ddt-inspect && mkdir -p /tmp/ddt-inspect/{config,system,log}
printf 'idea.config.path=/tmp/ddt-inspect/config\nidea.system.path=/tmp/ddt-inspect/system\nidea.log.path=/tmp/ddt-inspect/log\n' \
  > /tmp/ddt-inspect/idea.properties
IDEA_PROPERTIES=/tmp/ddt-inspect/idea.properties \
~/.local/share/JetBrains/Toolbox/apps/intellij-idea/bin/inspect.sh \
  "$PWD" -e out/idea-inspect -format json -d src -v1
```

输出为按规则分文件的 JSON，合并后即可按规则统计。

```bash
python3 - <<'PY'
import json, glob
problems = []
def walk(node):
    if isinstance(node, dict):
        for key, value in node.items():
            if key == 'problems' and isinstance(value, list):
                problems.extend(p for p in value if 'problem_class' in p)
            else:
                walk(value)
    elif isinstance(node, list):
        for value in node:
            walk(value)
for file in glob.glob('out/idea-inspect/*.json'):
    walk(json.load(open(file)))
json.dump(problems, open('out/idea-problems.json', 'w'), ensure_ascii=False)
PY
```

`out/` 未纳入版本控制，仅供本地排查。

### 两个必须知道的坑

**独立配置目录必填。** IDEA 正在运行时直接调用 `inspect.sh` 会报「一次只能运行一个 IDEA 实例」。

**每次复查换用新的配置目录。** 复用同一目录时，第二次运行会读到上一轮的文件内容，改动后的代码不会重新解析，
表现为已修好的告警原样保留。改名 `/tmp/ddt-inspect2`、`/tmp/ddt-inspect3` 即可。

独立配置目录不会加载已安装的 SonarLint 插件。
SonarLint 是独立引擎，其结果本就不进入 `Inspect Code`，需要单独运行。

## 已清理

以下规则在本仓库中已归零，新增告警视为回归。

| 规则 | 处理 | 提交 |
|---|---|---|
| `JavadocReference` | 修正失效的 `@link`、`@value` 目标 | `65ed0d0` |
| `RedundantCast` | 删除多余类型转换 97 处 | `0ff1da7` |
| `Deprecation` | 迁移 `hasChunkAt`、`getLightEmission`、`renderSingleBlock`、`RegistryFriendlyByteBuf` | `ff3ac57` |
| `MathClampMigration` | 改用 `Math.clamp` | `a4fc302` |
| `OptionalGetWithoutIsPresent` | 改用 `orElseThrow` | `a4fc302` |
| `RedundantTypeArguments` | 删除可推导的类型实参 | `946b590` |
| `Convert2Diamond` | 改用菱形写法 | `946b590` |
| `DuplicateExpressions` | 提取局部变量 | `946b590` |
| `DanglingJavadoc` | 注释归位或合并 | `c0d5a0a` |

`Math.clamp` 在 `min > max` 时抛出 `IllegalArgumentException`，手写的 `Math.max` 加 `Math.min` 不会。
迁移前须确认边界有序，例如构造期校验、或调用前已用 `Math.max` 抬高下限。

`DuplicateExpressions` 删除外层表达式后常暴露同级的新告警，需要二次扫描。

## 不处理

以下规则经逐条核对后确认不应改动，不必在评审中重复讨论。

| 规则 | 条数 | 理由 |
|---|---|---|
| `SpellCheckingInspection` | 约 12000 | 词典不含中文分词，注释与资源 ID 必然误报 |
| `unused` | 约 1500 | 依赖反射、数据包与事件总线的注册项无法被静态识别 |
| `AutoCloseableResource` | 214 | `Level` 实现 `AutoCloseable`，但由服务端关闭，调用方不应 `close` |
| `EmptyMethod` | 170 | 覆写平台方法是空实现是常态，含义是不持久化或不同步 |
| `ConstantValue` | 127 | 多数是 GameTest 里用来钉住设计数值的断言，删除等于删除测试意图 |
| `DataFlowIssue` | 38 | 平台注解与实际契约不符，例如 `BlockEntityType.Builder#build(null)` |
| `UnusedReturnValue` | 11 | 改动会缩小 public API |
| `BooleanMethodIsAlwaysInverted` | 12 | 需重命名并反转语义；其中一个是覆写平台方法，无法改名 |
| `JavadocDeclaration` | 8 | `{@value #FIELD}` 引用自身所在字段属正常用法，写死数字会与常量失配 |
| `IntegerMultiplicationImplicitCastToLong` | 6 | 原版哈希公式的溢出是设计的一部分 |
| `DefaultNotLastCaseInSwitch` | 3 | `default` 与 `case NORTH` 共用代码体，移位会切断贯穿 |
| `JavadocBlankLines` | 8 | 正确修法是补 `<p>`，属内容改动，不与格式清理合并 |

剩余的 `Deprecation` 集中于两类：平台未提供替代品，例如 `liquid()` 与 `forgeGetWorldMap`；
替代品语义不同，例如 `BoundingBox#move` 改为返回新对象会破坏共享包围盒的别名关系。

`DuplicatedCode` 与 `SameParameterValue` 保留，前者需按块重构，后者改签名会波及调用方，
两者都不适合批量处理。

## 上游代码

`geckolib3/` 与 `molang/` 来自上游，不参与格式化，也不对其做纯排版改动。
这两处目录在任何规则统计中都应单独排除，否则 `ClassCanBeRecord`、`CanBeFinal` 一类的建议会持续出现。

## 复查

改动静态检查相关代码后，用同一套命令重跑，并核对上表已归零的规则仍为零。
判定有变动时，先改本文档，再改代码。
