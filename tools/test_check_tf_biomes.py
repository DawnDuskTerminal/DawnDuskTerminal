import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import check_tf_biomes as checker


class TwilightForestJarTest(unittest.TestCase):
    def test_coordinate_matches_build(self):
        build = (checker.REPO_ROOT / "build.gradle").read_text(encoding="utf-8")
        self.assertIn(f"compileOnly 'curse.maven:{checker.TF_MODULE}:{checker.TF_FILE_ID}'", build)

    def test_only_unique_pinned_jar_or_original_path(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ, GRADLE_USER_HOME=directory):
            root = Path(directory)
            cache = root / "caches/modules-2/files-2.1/curse.maven" / checker.TF_MODULE

            def add_jar(version, digest):
                jar = cache / version / digest / f"{checker.TF_MODULE}-{version}.jar"
                jar.parent.mkdir(parents=True)
                jar.touch()
                return jar

            with patch.object(checker, "TF_JAR", root / checker.TF_JAR.name):
                add_jar("9999999", "other")
                with self.assertRaisesRegex(RuntimeError, "GRADLE_USER_HOME"):
                    checker.find_tf_jar()
                expected = add_jar(checker.TF_FILE_ID, "first")
                self.assertEqual(checker.find_tf_jar(), expected)
                add_jar(checker.TF_FILE_ID, "second")
                with self.assertRaises(RuntimeError):
                    checker.find_tf_jar()
                checker.TF_JAR.touch()
                self.assertEqual(checker.find_tf_jar(), checker.TF_JAR)


if __name__ == "__main__":
    unittest.main()
