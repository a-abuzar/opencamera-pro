#!/usr/bin/env python3
"""Check Android Lint XML reports for newly introduced or duplicated findings.

Keeps all existing baseline findings visible in Gradle's lint report without
suppressing categories or hiding issues via Android Lint's <baseline> option.
"""

from __future__ import annotations

import argparse
from collections import Counter
from dataclasses import dataclass
import json
import os
from pathlib import Path, PurePosixPath
import re
import sys
from typing import Dict, Iterable, List, Optional, Tuple
import xml.etree.ElementTree as ET


_FALLBACK_REPO_MARKERS = (
    "/app/",
    "/gradle/",
    "/scripts/",
    "/config/",
    "/build.gradle",
    "/settings.gradle",
)


@dataclass(frozen=True, order=True)
class LintFingerprint:
    """Stable, OS-independent key identifying a lint finding without line numbers."""

    issue_id: str
    severity: str
    locations: str
    message: str
    source_context: str

    def to_dict(self, count: int) -> Dict[str, object]:
        return {
            "id": self.issue_id,
            "severity": self.severity,
            "locations": self.locations,
            "message": self.message,
            "source_context": self.source_context,
            "count": count,
        }

    @classmethod
    def from_dict(cls, data: Dict[str, object]) -> Tuple["LintFingerprint", int]:
        return (
            cls(
                issue_id=str(data["id"]),
                severity=str(data["severity"]),
                locations=str(data["locations"]),
                message=str(data["message"]),
                source_context=str(data.get("source_context", "")),
            ),
            int(data["count"]),
        )


def normalize_whitespace(text: Optional[str]) -> str:
    """Collapse internal whitespace runs to single spaces and strip ends."""
    if not text:
        return ""
    return " ".join(text.split())


def normalize_relative_path(raw_path: str, repo_root: Path) -> str:
    """Convert an absolute or relative file path from lint XML to repo-relative POSIX."""
    posix_path = raw_path.replace("\\", "/")
    root_posix = str(repo_root.resolve()).replace("\\", "/").rstrip("/")

    # Match repo_root case-insensitively when Windows drive paths appear.
    is_windows_style = len(posix_path) >= 2 and posix_path[1] == ":"
    if posix_path == root_posix or (
        is_windows_style and posix_path.lower() == root_posix.lower()
    ):
        return "."

    prefix = root_posix + "/"
    if posix_path.startswith(prefix) or (
        is_windows_style and posix_path.lower().startswith(prefix.lower())
    ):
        rel = posix_path[len(prefix) :]
        return PurePosixPath(rel).as_posix()

    # Fallback when comparing reports generated on another machine/checkout path.
    lowered = posix_path.lower()
    for marker in _FALLBACK_REPO_MARKERS:
        idx = lowered.rfind(marker)
        if idx != -1:
            return PurePosixPath(posix_path[idx + 1 :]).as_posix()

    # Strip Windows drive letter if still unrooted relative to current repo.
    stripped = re.sub(r"^[A-Za-z]:/", "", posix_path).lstrip("/")
    return PurePosixPath(stripped).as_posix() if stripped else "."


def build_fingerprint(issue_elem: ET.Element, repo_root: Path) -> LintFingerprint:
    """Extract a stable LintFingerprint from a lint <issue> XML element."""
    issue_id = issue_elem.attrib.get("id", "")
    severity = issue_elem.attrib.get("severity", "")
    norm_message = normalize_whitespace(issue_elem.attrib.get("message"))

    # For MissingTranslation, the XML message already names the string key and missing
    # locales; omitting errorLine1 avoids false positives when editing existing English copy.
    # For Typos on XML <string name="..."> lines, normalizing to the resource key keeps
    # pre-existing typo findings stable across brand text edits while catching new typos.
    raw_context = normalize_whitespace(issue_elem.attrib.get("errorLine1"))
    if issue_id == "MissingTranslation":
        norm_context = ""
    elif issue_id == "Typos":
        match = re.match(r'^<string\s+name="([^"]+)"', raw_context)
        norm_context = f'<string name="{match.group(1)}">' if match else raw_context
    else:
        norm_context = raw_context

    rel_paths = sorted(
        normalize_relative_path(loc.attrib.get("file", ""), repo_root)
        for loc in issue_elem.findall("location")
        if loc.attrib.get("file")
    )
    locations = "|".join(rel_paths)

    return LintFingerprint(
        issue_id=issue_id,
        severity=severity,
        locations=locations,
        message=norm_message,
        source_context=norm_context,
    )


def parse_lint_xml(xml_path: Path, repo_root: Path) -> Counter[LintFingerprint]:
    """Parse lint-results XML into a multiset of LintFingerprint counts."""
    tree = ET.parse(xml_path)
    root = tree.getroot()
    counts: Counter[LintFingerprint] = Counter()
    for issue_elem in root.findall("issue"):
        counts[build_fingerprint(issue_elem, repo_root)] += 1
    return counts


def save_baseline(counts: Counter[LintFingerprint], out_path: Path) -> None:
    """Write sorted lint baseline entries to JSON using repo-relative paths only."""
    entries = [fp.to_dict(counts[fp]) for fp in sorted(counts)]
    payload = {
        "schema_version": 1,
        "total_issues": sum(counts.values()),
        "unique_fingerprints": len(counts),
        "issues": entries,
    }
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(payload, indent=2) + "\n", encoding="utf-8")


def load_baseline(baseline_path: Path) -> Counter[LintFingerprint]:
    """Load baseline multiset counts from a JSON baseline file."""
    data = json.loads(baseline_path.read_text(encoding="utf-8"))
    counts: Counter[LintFingerprint] = Counter()
    for entry in data.get("issues", []):
        fp, count = LintFingerprint.from_dict(entry)
        counts[fp] += count
    return counts


def compare_counts(
    baseline: Counter[LintFingerprint], current: Counter[LintFingerprint]
) -> Tuple[List[Tuple[LintFingerprint, int, int]], List[Tuple[LintFingerprint, int, int]]]:
    """Return (regressions, resolved) lists of (fingerprint, base_count, curr_count)."""
    regressions: List[Tuple[LintFingerprint, int, int]] = []
    resolved: List[Tuple[LintFingerprint, int, int]] = []

    for fp in sorted(set(baseline.keys()) | set(current.keys())):
        base_n = baseline.get(fp, 0)
        curr_n = current.get(fp, 0)
        if curr_n > base_n:
            regressions.append((fp, base_n, curr_n))
        elif curr_n < base_n:
            resolved.append((fp, base_n, curr_n))

    return regressions, resolved


def format_finding(fp: LintFingerprint, base_n: int, curr_n: int) -> str:
    """Format a lint finding delta for human-readable CI output."""
    delta = curr_n - base_n
    sign = f"+{delta}" if delta > 0 else str(delta)
    detail = fp.source_context if fp.source_context else fp.message
    if len(detail) > 120:
        detail = detail[:117] + "..."
    return (
        f"  [{fp.severity}] {fp.issue_id} ({sign}: {base_n} -> {curr_n}) "
        f"@ {fp.locations or '<none>'} | {fp.message}"
        + (f" | ctx: {detail}" if fp.source_context else "")
    )


def summarize_severities(counts: Counter[LintFingerprint]) -> Dict[str, int]:
    """Aggregate total issue counts by severity."""
    totals: Dict[str, int] = {}
    for fp, n in counts.items():
        totals[fp.severity] = totals.get(fp.severity, 0) + n
    return dict(sorted(totals.items()))


def main(argv: Optional[Iterable[str]] = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--repo-root",
        type=Path,
        default=Path.cwd(),
        help="Repository root used to normalize --report lint XML file paths.",
    )
    parser.add_argument(
        "--base-root",
        type=Path,
        default=None,
        help="Repository root used to normalize --compare-xml file paths (defaults to --repo-root).",
    )
    parser.add_argument(
        "--report",
        type=Path,
        default=Path("app/build/reports/lint-results-debug.xml"),
        help="Path to the current lint XML report.",
    )
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument(
        "--generate-baseline",
        type=Path,
        help="Generate a baseline JSON file from --report.",
    )
    mode.add_argument(
        "--baseline",
        type=Path,
        help="Compare --report against a saved baseline JSON file.",
    )
    mode.add_argument(
        "--compare-xml",
        type=Path,
        help="Compare --report directly against an older lint XML report.",
    )

    args = parser.parse_args(list(argv) if argv is not None else None)
    repo_root = args.repo_root.resolve()
    base_root = args.base_root.resolve() if args.base_root is not None else repo_root
    current_counts = parse_lint_xml(args.report, repo_root)

    if args.generate_baseline is not None:
        save_baseline(current_counts, args.generate_baseline)
        print(
            f"Generated lint baseline at {args.generate_baseline}: "
            f"{sum(current_counts.values())} issues ({len(current_counts)} unique), "
            f"severities={summarize_severities(current_counts)}"
        )
        return 0

    if args.baseline is not None:
        baseline_counts = load_baseline(args.baseline)
    else:
        baseline_counts = parse_lint_xml(args.compare_xml, base_root)

    regressions, resolved = compare_counts(baseline_counts, current_counts)
    print(
        f"Lint summary: baseline={sum(baseline_counts.values())} issues "
        f"{summarize_severities(baseline_counts)}, "
        f"current={sum(current_counts.values())} issues "
        f"{summarize_severities(current_counts)}"
    )

    if resolved:
        resolved_total = sum(b - c for _, b, c in resolved)
        print(f"Resolved baseline issues ({resolved_total} fewer instances):")
        for fp, base_n, curr_n in resolved:
            print(format_finding(fp, base_n, curr_n))

    if regressions:
        new_total = sum(c - b for _, b, c in regressions)
        print(f"ERROR: Detected {new_total} new/increased lint finding(s):")
        for fp, base_n, curr_n in regressions:
            print(format_finding(fp, base_n, curr_n))
        return 1

    print("OK: Zero new or duplicated lint regressions detected.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
