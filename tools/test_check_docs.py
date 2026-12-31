import io
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from tempfile import TemporaryDirectory

import check_docs


JAVA = "src/main/java/com/dawnduskterminal"
CONFIG = "docs/development/configuration.md"


class CheckDocsTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.write(f"{JAVA}/config/DdtConfig.java", '''class DdtConfig {
    void configure(ModConfigSpec.Builder b) {
        b.push("lighting");
        b.defineInRange("sun_angle_max", 20.0D, 0.0D, 90.0D);
        b.define("sky_light_by_distance", true);
        b.pop();
    }
}
''')
        self.write(f"{JAVA}/command/DdtCommands.java", '''class DdtCommands {
    void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ddt").then(Commands.literal("ysm")));
    }
}
''')
        self.write("build.gradle", "def heap = project.findProperty('ddt_client_heap') ?: '6G'\n")
        self.write(CONFIG, "## lighting\n- `sun_angle_max`：太阳最大高度角。\n- `sky_light_by_distance`：默认值为 true。\n")

    def write(self, name, text):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def check(self, expected=0):
        output = io.StringIO()
        with redirect_stdout(output), redirect_stderr(output):
            status = check_docs.main(self.root)
        diagnostics = output.getvalue()
        self.assertEqual(status, expected, diagnostics)
        if not expected:
            self.assertNotIn(": error:", diagnostics)
        return diagnostics

    def assert_clean(self):
        self.assertNotIn(": warning:", self.check())

    def test_local_links_and_chinese_headings(self):
        self.write("README.md", '[说明](docs/指南.md#配置说明 "标题")\n')
        self.write("docs/指南.md", "## 配置说明\n[本节](#配置说明)\n[工具](../tools/README.md)\n")
        self.write("tools/README.md", "[主页](../README.md)\n")
        self.assert_clean()

    def test_broken_links_and_anchors(self):
        self.write("README.md", "[配置](docs/development/configuration.md#过期)\n")
        self.write("docs/指南.md", "## 说明\n[目录](#目录)\n")
        self.write("tools/demo/README.md", "[说明](missing.md)\n")
        output = self.check(1)
        self.assertRegex(output, r"README.md:1: error:.*过期")
        self.assertRegex(output, r"docs/指南.md:2: error:.*目录")
        self.assertRegex(output, r"tools/demo/README.md:1: error:.*missing\.md")

    def test_reference_links_and_duplicate_heading_slugs(self):
        self.write("docs/章节.md", "# 使用 说明\n## 使用 说明\n")
        self.write("README.md", "[目录][part]\n\n[part]: docs/章节.md#使用-说明-1\n")
        self.assert_clean()
        self.write("README.md", "[目录][part]\n\n[part]: docs/章节.md#使用-说明-2\n")
        self.assertRegex(self.check(1), r"README.md:3: error:.*使用-说明-2")

    def test_code_is_not_markdown(self):
        self.write("docs/example.md", "`[示例](missing.md)`\n```md\n## 示例\n[说明](missing.md)\n```\n")
        self.assert_clean()
        self.write("README.md", "[示例](docs/example.md#示例)\n")
        self.assertIn("README.md:1: error:", self.check(1))

    def test_scan_scope(self):
        for directory in ("build", "tmp", "src", "tools/build", "docs/tmp"):
            self.write(f"{directory}/README.md", "[说明](missing.md)\n")
        for page in ("README.md", "tools/README.md"):
            self.write(page, ("甲" * 61 + "\n") * 301)
        self.assert_clean()

    def test_docs_line_limit(self):
        self.write("docs/guide.md", "说明。\n" * 300)
        self.assert_clean()
        self.write("docs/guide.md", "说明。\n" * 301)
        self.assertRegex(self.check(1), r"docs/guide\.md:\d+: error:")

    def test_table_display_width(self):
        table = "| 内容 |\n| --- |\n| " + "甲" * 58
        self.write("docs/table.md", table + " |\n")
        self.assert_clean()
        self.write("docs/table.md", table + "A |\n")
        self.assertIn("docs/table.md:3: error:", self.check(1))

    def test_history_skips_semantics_but_not_links(self):
        snapshot = "`lighting.removed`、`dawnduskterminal:missing_block`、`/ddt removed`、`-Premoved`。\n"
        self.write("plan.md", snapshot)
        self.assert_clean()
        self.write("plan.md", snapshot + "[旧版](missing.md)\n")
        self.assertIn("plan.md:2: error:", self.check(1))

    def test_config_keys(self):
        self.write("docs/guide.md", "`lighting.sun_angle_max`\n")
        self.assert_clean()
        self.write(CONFIG, "## lighting\n- `removed_key`：原配置项。\n")
        self.write("docs/guide.md", "`lighting.old_angle`\n")
        output = self.check(1)
        self.assertRegex(output, rf"{CONFIG}:2: error:.*removed_key")
        self.assertRegex(output, r"docs/guide.md:1: error:.*old_angle")

    def test_registered_id_removed(self):
        registry = f"{JAVA}/modules/terrain/registry/BlockRegistry.java"
        self.write(registry, '''class BlockRegistry {
    static final DeferredBlock<Block> STONE = BLOCKS.registerSimpleBlock("test_stone", BlockBehaviour.Properties.of());
}
''')
        self.write("docs/blocks.md", "`dawnduskterminal:test_stone`\n")
        self.assert_clean()
        self.write(registry, '// BLOCKS.registerSimpleBlock("test_stone", properties);\n')
        self.write(f"{JAVA}/gametest/OldTests.java", 'String name = "test_stone";\n')
        self.assertRegex(self.check(1), r"docs/blocks.md:1: error:.*test_stone")

    def test_inferred_ids_and_examples(self):
        self.write(f"{JAVA}/modules/terrain/content/Flower.java", '''
            public static final String ID = "flower";
            static final Object POT = BLOCKS.register("potted_" + ID, factory);
            static final Object SEED = ITEMS.register(ID + "_seed", factory);
        ''')
        self.write("docs/ids.md", "`dawnduskterminal:potted_flower`、`dawnduskterminal:flower_seed`。\n")
        self.assert_clean()
        self.write("docs/ids.md", "示例：`dawnduskterminal:example_only`。\n")
        self.assertIn("example_only", self.check())

    def test_resources_and_non_literal_ids(self):
        self.write("src/main/resources/data/dawnduskterminal/worldgen/biome/test_forest.json", "{}")
        self.write("src/main/resources/assets/dawnduskterminal/blockstates/test_glass.json", "{}")
        self.write("docs/ids.md", "`dawnduskterminal:test_forest`、`dawnduskterminal:test_glass`。\n"
                   "`minecraft:stone`、`dawnduskterminal:experiment_*`、`dawnduskterminal:<名称>`。\n")
        self.assert_clean()
        self.write("docs/ids.md", "`dawnduskterminal:missing_block`\n")
        self.assertRegex(self.check(1), r"docs/ids.md:1: error:.*missing_block")

    def test_command_and_property_warnings_do_not_fail(self):
        self.write("README.md", "`/ddt ysm`、`./gradlew build -Pddt_client_heap=6G`、`run/ddt/logs/`。\n")
        self.assert_clean()
        self.write("README.md", "`/ddt obsolete`\n`./gradlew build -Pobsolete_heap=6G`\n")
        output = self.check()
        self.assertRegex(output, r"README.md:1: warning:.*obsolete")
        self.assertRegex(output, r"README.md:2: warning:.*obsolete_heap")

    def test_moddev_run_tasks(self):
        self.write("build.gradle", "neoForge {\n    runs {\n        gameTestServer {\n        }\n    }\n}\n")
        self.write("docs/guide.md", "`./gradlew runGameTestServer`\n")
        self.assert_clean()

    def test_commands_in_fences_and_removed_subcommands(self):
        self.write("docs/guide.md", "```sh\n./gradlew runObsoleteTask\n/ddt ysm obsolete\n```\n")
        output = self.check()
        self.assertRegex(output, r"guide\.md:2: warning:.*runObsoleteTask")
        self.assertRegex(output, r"guide\.md:3: warning:.*ysm obsolete")


if __name__ == "__main__":
    unittest.main()
