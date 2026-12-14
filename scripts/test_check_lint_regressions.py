#!/usr/bin/env python3
"""Unit tests for scripts/check_lint_regressions.py."""

from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import check_lint_regressions as clr


SAMPLE_XML_TEMPLATE = """<?xml version="1.0" encoding="UTF-8"?>
<issues format="6" by="lint 8.13.2">
{issues}
</issues>
"""


def make_issue(
    issue_id: str,
    severity: str,
    message: str,
    files: list[tuple[str, str | None]],
    error_line1: str | None = None,
) -> str:
    err_attr = f' errorLine1="{error_line1}"' if error_line1 is not None else ""
    locs = "\n".join(
        f'        <location file="{f}"' + (f' line="{ln}"' if ln else "") + "/>"
        for f, ln in files
    )
    return (
        f'    <issue id="{issue_id}" severity="{severity}" message="{message}"{err_attr}>\n'
        f"{locs}\n"
        f"    </issue>"
    )


class CheckLintRegressionsTest(unittest.TestCase):
    def test_cross_platform_paths_and_line_shifts_pass(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            win_xml = tmp_path / "win.xml"
            linux_xml = tmp_path / "linux.xml"

            win_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues="\n".join(
                        [
                            make_issue(
                                "WrongThread",
                                "Error",
                                "Method getBitmap must be called from UI thread",
                                [(r"C:\Users\dev\repo\app\src\main\java\Preview.java", "100")],
                                "textureView.getBitmap(bm);",
                            ),
                            make_issue(
                                "ObsoleteSdkInt",
                                "Warning",
                                "Unnecessary; SDK_INT &gt;= 29",
                                [(r"C:\Users\dev\repo\app\src\main\java\Saver.java", "50")],
                                "if (Build.VERSION.SDK_INT &gt;= 29)",
                            ),
                            make_issue(
                                "ObsoleteSdkInt",
                                "Warning",
                                "Unnecessary; SDK_INT &gt;= 29",
                                [(r"C:\Users\dev\repo\app\src\main\java\Saver.java", "80")],
                                "if (Build.VERSION.SDK_INT &gt;= 29)",
                            ),
                        ]
                    )
                ),
                encoding="utf-8",
            )
            linux_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues="\n".join(
                        [
                            make_issue(
                                "WrongThread",
                                "Error",
                                "Method  getBitmap must be called from UI thread",
                                [("/home/runner/work/opencamera-pro/opencamera-pro/app/src/main/java/Preview.java", "142")],
                                "  textureView.getBitmap(bm); ",
                            ),
                            make_issue(
                                "ObsoleteSdkInt",
                                "Warning",
                                "Unnecessary; SDK_INT &gt;= 29",
                                [("/home/runner/work/opencamera-pro/opencamera-pro/app/src/main/java/Saver.java", "62")],
                                "if (Build.VERSION.SDK_INT &gt;= 29)",
                            ),
                            make_issue(
                                "ObsoleteSdkInt",
                                "Warning",
                                "Unnecessary; SDK_INT &gt;= 29",
                                [("/home/runner/work/opencamera-pro/opencamera-pro/app/src/main/java/Saver.java", "94")],
                                "if (Build.VERSION.SDK_INT &gt;= 29)",
                            ),
                        ]
                    )
                ),
                encoding="utf-8",
            )

            base_counts = clr.parse_lint_xml(win_xml, Path(r"C:\Users\dev\repo"))
            curr_counts = clr.parse_lint_xml(linux_xml, Path("/home/runner/work/opencamera-pro/opencamera-pro"))
            regressions, resolved = clr.compare_counts(base_counts, curr_counts)
            self.assertEqual([], regressions)
            self.assertEqual([], resolved)

    def test_duplicate_increase_fails(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            base_xml = tmp_path / "base.xml"
            curr_xml = tmp_path / "curr.xml"

            issue = make_issue(
                "ObsoleteSdkInt",
                "Warning",
                "Unnecessary; SDK_INT &gt;= 29",
                [("/repo/app/src/main/java/Saver.java", "50")],
                "if (Build.VERSION.SDK_INT &gt;= 29)",
            )
            base_xml.write_text(SAMPLE_XML_TEMPLATE.format(issues=issue), encoding="utf-8")
            curr_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(issues=issue + "\n" + issue),
                encoding="utf-8",
            )

            base_counts = clr.parse_lint_xml(base_xml, Path("/repo"))
            curr_counts = clr.parse_lint_xml(curr_xml, Path("/repo"))
            regressions, _ = clr.compare_counts(base_counts, curr_counts)
            self.assertEqual(1, len(regressions))
            fp, base_n, curr_n = regressions[0]
            self.assertEqual("ObsoleteSdkInt", fp.issue_id)
            self.assertEqual((1, 2), (base_n, curr_n))

    def test_missing_translation_and_resolved_issue(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            base_xml = tmp_path / "base.xml"
            curr_xml = tmp_path / "curr.xml"
            baseline_json = tmp_path / "baseline.json"

            base_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues="\n".join(
                        [
                            make_issue(
                                "MissingTranslation",
                                "Error",
                                "&quot;camera&quot; is not translated in &quot;ko&quot;",
                                [("/repo/app/src/main/res/values/strings.xml", "10")],
                                '&lt;string name=&quot;camera&quot;&gt;Camera&lt;/string&gt;',
                            ),
                            make_issue(
                                "WrongThread",
                                "Error",
                                "Method getBitmap must be called from UI thread",
                                [("/repo/app/src/main/java/Preview.java", "100")],
                                "textureView.getBitmap(bm);",
                            ),
                        ]
                    )
                ),
                encoding="utf-8",
            )
            curr_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues="\n".join(
                        [
                            make_issue(
                                "MissingTranslation",
                                "Error",
                                "&quot;camera&quot; is not translated in &quot;ko&quot;",
                                [("/repo/app/src/main/res/values/strings.xml", "10")],
                                '&lt;string name=&quot;camera&quot;&gt;Pro Camera&lt;/string&gt;',
                            ),
                            make_issue(
                                "MissingTranslation",
                                "Error",
                                "&quot;new_label&quot; is not translated in &quot;ko&quot;",
                                [("/repo/app/src/main/res/values/strings.xml", "15")],
                                '&lt;string name=&quot;new_label&quot;&gt;New Label&lt;/string&gt;',
                            ),
                        ]
                    )
                ),
                encoding="utf-8",
            )

            clr.save_baseline(clr.parse_lint_xml(base_xml, Path("/repo")), baseline_json)
            base_counts = clr.load_baseline(baseline_json)
            curr_counts = clr.parse_lint_xml(curr_xml, Path("/repo"))
            regressions, resolved = clr.compare_counts(base_counts, curr_counts)

            self.assertEqual(1, len(regressions))
            self.assertIn('"new_label"', regressions[0][0].message)
            self.assertEqual(1, len(resolved))
            self.assertEqual("WrongThread", resolved[0][0].issue_id)

    def test_compare_xml_with_distinct_base_and_repo_roots(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            base_root = tmp_path / "base-worktree"
            head_root = tmp_path / "head-worktree"
            base_xml = tmp_path / "base.xml"
            head_xml = tmp_path / "head.xml"

            base_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues=make_issue(
                        "OldTargetApi",
                        "Warning",
                        "Not targeting the latest versions of Android",
                        [(str(base_root / "app" / "build.gradle"), "10")],
                        "targetSdkVersion 36",
                    )
                ),
                encoding="utf-8",
            )
            head_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues=make_issue(
                        "OldTargetApi",
                        "Warning",
                        "Not targeting the latest versions of Android",
                        [(str(head_root / "app" / "build.gradle"), "12")],
                        "targetSdkVersion 36",
                    )
                ),
                encoding="utf-8",
            )

            rc = clr.main(
                [
                    "--compare-xml",
                    str(base_xml),
                    "--base-root",
                    str(base_root),
                    "--repo-root",
                    str(head_root),
                    "--report",
                    str(head_xml),
                ]
            )
            self.assertEqual(0, rc)

    def test_typos_on_string_key_allows_brand_update_but_catches_new_typo(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            base_xml = tmp_path / "base.xml"
            same_typo_xml = tmp_path / "same_typo.xml"
            new_typo_xml = tmp_path / "new_typo.xml"

            base_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues=make_issue(
                        "Typos",
                        "Warning",
                        "&quot;Camera&quot; is a common misspelling; did you mean &quot;Câmera&quot;?",
                        [("/repo/app/src/main/res/values-pt-rBR/strings.xml", "4")],
                        '    &lt;string name=&quot;app_name&quot;&gt;Open Camera&lt;/string&gt;',
                    )
                ),
                encoding="utf-8",
            )
            same_typo_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues=make_issue(
                        "Typos",
                        "Warning",
                        "&quot;Camera&quot; is a common misspelling; did you mean &quot;Câmera&quot;?",
                        [("/repo/app/src/main/res/values-pt-rBR/strings.xml", "4")],
                        '    &lt;string name=&quot;app_name&quot;&gt;Open Camera Pro&lt;/string&gt;',
                    )
                ),
                encoding="utf-8",
            )
            new_typo_xml.write_text(
                SAMPLE_XML_TEMPLATE.format(
                    issues=make_issue(
                        "Typos",
                        "Warning",
                        "&quot;Camer&quot; is a common misspelling; did you mean &quot;Camera&quot;?",
                        [("/repo/app/src/main/res/values-pt-rBR/strings.xml", "4")],
                        '    &lt;string name=&quot;app_name&quot;&gt;Open Camer Pro&lt;/string&gt;',
                    )
                ),
                encoding="utf-8",
            )

            base_counts = clr.parse_lint_xml(base_xml, Path("/repo"))
            regressions_same, _ = clr.compare_counts(
                base_counts, clr.parse_lint_xml(same_typo_xml, Path("/repo"))
            )
            self.assertEqual([], regressions_same)

            regressions_new, _ = clr.compare_counts(
                base_counts, clr.parse_lint_xml(new_typo_xml, Path("/repo"))
            )
            self.assertEqual(1, len(regressions_new))


if __name__ == "__main__":
    unittest.main()
