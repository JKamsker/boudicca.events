import tempfile
import unittest
from pathlib import Path

from broken_services import BrokenServiceError, check_patch, list_services, parse_file

COLLECTORS = "boudicca.events/eventcollectors/src/main/kotlin/"


def patch_for(path, header="", content="+foo"):
    return f"diff --git a/{path} b/{path}\n{header}--- a/{path}\n+++ b/{path}\n@@ -1 +1 @@\n-bar\n{content}\n"


class ParseTest(unittest.TestCase):
    def test_multiline(self):
        text = '@Broken(\n    reason = "says \\"no\\" (403)",\n    since = "2026-12-24",\n)\n@Service\n@Order(1)\nclass Foo : Bar("foo") {\n'
        service = parse_file("collector", "Foo.kt", text)[0]
        self.assertEqual("Foo", service["class"])
        self.assertEqual('says "no" (403)', service["reason"])
        self.assertEqual("2026-12-24", service["since"])

    def test_modifiers_and_qualified_name(self):
        text = '@base.boudicca.Broken(reason = "offline")\nprivate class Foo\nclass Bar'
        self.assertEqual("Foo", parse_file("collector", "Foo.kt", text)[0]["class"])

    def test_lowercase_class_name(self):
        text = '@Broken(reason = "offline")\nprivate class foo\nclass Bar'
        self.assertEqual("foo", parse_file("collector", "Foo.kt", text)[0]["class"])

    def test_never_uses_another_class(self):
        with self.assertRaises(BrokenServiceError):
            parse_file("collector", "Foo.kt", '@Broken(reason = "offline")\nobject Foo\nclass Bar')

    def test_kotlin_escapes(self):
        text = '@Broken(reason = "costs \\$5, \\\\ and \\u0041")\nclass Foo'
        self.assertEqual("costs $5, \\ and A", parse_file("collector", "Foo.kt", text)[0]["reason"])

    def test_not_broken(self):
        self.assertEqual([], parse_file("collector", "Foo.kt", "class Foo"))

    def test_unparsable_annotations_fail(self):
        for annotation in ('@Broken("foo")', "@Broken(reason = FOO)", '@Broken(reason = "$foo")', '@Broken(reason = "")', '@Broken(since = "x")'):
            with self.subTest(annotation), self.assertRaises(BrokenServiceError):
                parse_file("collector", "Foo.kt", annotation + "\nclass Foo")

    def test_real_sources_are_parsable(self):
        list_services(Path(__file__).resolve().parents[2])


class CheckPatchTest(unittest.TestCase):
    def check(self, patch):
        with tempfile.TemporaryDirectory() as directory:
            file = Path(directory) / "fix.patch"
            file.write_text(patch, encoding="utf-8")
            return check_patch("collector", file)

    def test_allowed(self):
        self.assertEqual([COLLECTORS + "Foo.kt"], self.check(patch_for(COLLECTORS + "Foo.kt")))

    def test_forbidden_paths(self):
        for path in (".github/workflows/foo.yml", "build.gradle.kts", "boudicca.events/enricher/src/Foo.kt", COLLECTORS + "../../../../../x"):
            with self.subTest(path), self.assertRaises((BrokenServiceError, Exception)):
                self.check(patch_for(path))

    def test_second_file_is_also_checked(self):
        with self.assertRaises(BrokenServiceError):
            self.check(patch_for(COLLECTORS + "Foo.kt") + patch_for("gradlew"))

    def test_special_files(self):
        path = COLLECTORS + "Foo.kt"
        symlink = f"diff --git a/{path} b/{path}\nnew file mode 120000\n--- /dev/null\n+++ b/{path}\n@@ -0,0 +1 @@\n+/etc/passwd\n"
        for patch in (symlink, patch_for(path, "old mode 100644\nnew mode 100755\n"), ""):
            with self.subTest(patch), self.assertRaises(Exception):
                self.check(patch)


if __name__ == "__main__":
    unittest.main()
