import io
import json
import sys
import unittest
from contextlib import redirect_stdout
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import check_worldgen_refs


class CheckWorldgenRefsTest(unittest.TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.worldgen = Path(tmp.name) / "worldgen"

    def resource(self, name, data):
        path = self.worldgen / (name + ".json")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(data), encoding="utf-8")

    def check(self):
        output = io.StringIO()
        with patch.object(sys, "argv", ["check_worldgen_refs.py", "--list-dead"]), redirect_stdout(output):
            status = check_worldgen_refs.main(self.worldgen)
        return status, output.getvalue()

    def test_list_dead_distinguishes_registries_and_exact_paths(self):
        for name in ("tree/oak", "tree/oak_tall", "grass"):
            self.resource("configured_feature/" + name, {})
            self.resource("placed_feature/" + name, {"feature": "dawnduskterminal:grass", "placement": []})
        self.resource("placed_feature/tree/o", {"feature": "dawnduskterminal:grass", "placement": []})
        self.resource("biome/forest", {"features": [["dawnduskterminal:tree/oak_tall"]]})
        self.resource("../neoforge/biome_modifier/add", {"features": "dawnduskterminal:tree/oak"})
        status, output = self.check()
        self.assertEqual(status, 0)
        self.assertIn("配置特征副本：2\n  tree/oak\n  tree/oak_tall\n", output)
        self.assertIn("放置特征副本：2\n  grass\n  tree/o\n", output)

    def test_placed_feature_checks_configured_copy(self):
        self.resource("configured_feature/oak", {})
        self.resource("placed_feature/tree", {"feature": "minecraft:oak", "placement": []})
        status, output = self.check()
        self.assertEqual(status, 1)
        self.assertIn("worldgen/placed_feature/tree.json: minecraft:oak -> dawnduskterminal:oak  (configured_feature)", output)

    def test_biome_checks_placed_copy(self):
        self.resource("placed_feature/tree", {})
        self.resource("biome/forest", {"features": [["minecraft:tree"]]})
        status, output = self.check()
        self.assertEqual(status, 1)
        self.assertIn("worldgen/biome/forest.json: minecraft:tree -> dawnduskterminal:tree  (placed_feature)", output)

    def test_biome_modifier_checks_placed_copy(self):
        self.resource("placed_feature/tree", {})
        self.resource("../neoforge/biome_modifier/add", {"features": "minecraft:tree"})
        status, output = self.check()
        self.assertEqual(status, 1)
        self.assertIn("neoforge/biome_modifier/add.json: minecraft:tree -> dawnduskterminal:tree  (placed_feature)", output)

    def test_other_namespaces_and_missing_target_copies_are_ignored(self):
        self.resource("configured_feature/oak", {})
        self.resource("placed_feature/tree", {"feature": "minecraft:tree", "placement": []})
        self.resource("biome/forest", {"features": [["minecraft:oak", "minecraft:grass", "twilightforest:tree"]]})
        status, _ = self.check()
        self.assertEqual(status, 0)

    def test_inline_and_bare_minecraft_refs_still_fail(self):
        self.resource("configured_feature/oak", {"config": {
            "default": "minecraft:oak",
            "features": [{"feature": {"feature": "minecraft:oak", "placement": []}}],
        }})
        self.resource("placed_feature/oak", {"feature": "dawnduskterminal:oak", "placement": []})
        status, output = self.check()
        self.assertEqual(status, 1)
        self.assertIn("(configured_feature)", output)
        self.assertIn("(placed_feature)", output)


if __name__ == "__main__":
    unittest.main()
