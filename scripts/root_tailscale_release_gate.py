#!/usr/bin/env python3
"""Fail closed unless the Redmi-first Root Tailscale acceptance receipt is complete."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
from datetime import datetime
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_EVIDENCE = ROOT / "docs" / "validation" / "root-tailscale-release-gate.json"
DEFAULT_PROPERTIES = ROOT / "gradle.properties"
SHA256 = re.compile(r"[0-9a-f]{64}")
GIT_COMMIT = re.compile(r"[0-9a-f]{40}")
ALLOWED_POST_CANDIDATE_PATHS = frozenset(
    {
        "docs/validation/root-tailscale-release-gate.json",
        "docs/validation/2026-08-30-root-tailscale-coexistence.md",
    }
)

REQUIRED_CASES = (
    "userspaceServeWithAndroidVpn",
    "userspaceServeRemoteAdb",
    "userspaceServeRollback",
    "kernelTunWithAndroidVpn",
    "kernelTunTailnetPing",
    "kernelTunNormalInternetAndDns",
    "kernelTunRollback",
    "screenOffAndForceStop",
    "wifiMobileTransition",
    "bootRestore",
)


def read_properties(path: Path) -> dict[str, str]:
    properties: dict[str, str] = {}
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        properties[key.strip()] = value.strip()
    return properties


def validate(
    evidence_path: Path,
    properties_path: Path,
    artifact_path: Path | None = None,
    source_root: Path | None = None,
) -> list[str]:
    errors: list[str] = []
    if not evidence_path.is_file():
        return [f"missing Root Tailscale evidence file: {evidence_path}"]
    if not properties_path.is_file():
        return [f"missing Gradle properties file: {properties_path}"]

    try:
        payload: Any = json.loads(evidence_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as error:
        return [f"invalid Root Tailscale evidence JSON: {error}"]
    if not isinstance(payload, dict):
        return ["Root Tailscale evidence root must be an object"]

    properties = read_properties(properties_path)
    expected_name = properties.get("rootToolsVersionName")
    expected_code_text = properties.get("rootToolsVersionCode")
    try:
        expected_code = int(expected_code_text or "")
    except ValueError:
        errors.append("gradle.properties has an invalid rootToolsVersionCode")
        expected_code = None

    if payload.get("schemaVersion") != 1:
        errors.append("unsupported Root Tailscale evidence schemaVersion")
    if payload.get("candidateVersionName") != expected_name:
        errors.append(
            "evidence version name does not match gradle.properties: "
            f"{payload.get('candidateVersionName')!r} != {expected_name!r}"
        )
    if payload.get("candidateVersionCode") != expected_code:
        errors.append(
            "evidence version code does not match gradle.properties: "
            f"{payload.get('candidateVersionCode')!r} != {expected_code!r}"
        )
    if payload.get("deviceRole") != "redmi-first":
        errors.append("deviceRole must remain redmi-first before Xiaomi 14 rollout")
    if not isinstance(payload.get("device"), str) or not payload["device"].strip():
        errors.append("evidence device must be non-empty")

    candidate_commit = payload.get("candidateCommit")
    if not isinstance(candidate_commit, str) or GIT_COMMIT.fullmatch(candidate_commit) is None:
        errors.append("candidateCommit must be a lowercase 40-character Git commit")
    candidate_run_id = payload.get("candidateRunId")
    if not isinstance(candidate_run_id, int) or isinstance(candidate_run_id, bool) or candidate_run_id <= 0:
        errors.append("candidateRunId must be a positive GitHub Actions run ID")

    validated_at = payload.get("validatedAt")
    if not isinstance(validated_at, str) or not validated_at:
        errors.append("validatedAt is required")
    else:
        try:
            parsed = datetime.fromisoformat(validated_at)
            if parsed.tzinfo is None:
                errors.append("validatedAt must include a timezone")
        except ValueError:
            errors.append("validatedAt must be ISO-8601")

    artifact_hash = payload.get("artifactSha256")
    if not isinstance(artifact_hash, str) or SHA256.fullmatch(artifact_hash) is None:
        errors.append("artifactSha256 must be a lowercase 64-character SHA-256")
    elif artifact_path is not None:
        if not artifact_path.is_file():
            errors.append(f"release artifact does not exist: {artifact_path}")
        else:
            actual_hash = hashlib.sha256(artifact_path.read_bytes()).hexdigest()
            if actual_hash != artifact_hash:
                errors.append(
                    "release artifact SHA-256 does not match Redmi evidence: "
                    f"{actual_hash} != {artifact_hash}"
                )

    cases = payload.get("cases")
    if not isinstance(cases, dict):
        errors.append("cases must be an object")
        cases = {}
    for case in REQUIRED_CASES:
        receipt = cases.get(case)
        if not isinstance(receipt, dict):
            errors.append(f"missing required case: {case}")
            continue
        status = receipt.get("status")
        evidence = receipt.get("evidence")
        if status != "pass":
            errors.append(f"required case {case} is {status or 'pending'}")
        if not isinstance(evidence, str) or not evidence.strip():
            errors.append(f"required case {case} has no evidence reference")
    if (
        source_root is not None
        and isinstance(candidate_commit, str)
        and GIT_COMMIT.fullmatch(candidate_commit) is not None
    ):
        errors.extend(validate_source(source_root, candidate_commit))
    return errors


def validate_source(repo_root: Path, candidate_commit: str) -> list[str]:
    if GIT_COMMIT.fullmatch(candidate_commit) is None:
        return ["candidateCommit cannot be used for source verification"]

    def git(*args: str) -> subprocess.CompletedProcess[str]:
        return subprocess.run(
            ["git", *args],
            cwd=repo_root,
            capture_output=True,
            text=True,
            check=False,
        )

    errors: list[str] = []
    if git("cat-file", "-e", f"{candidate_commit}^{{commit}}").returncode != 0:
        return [f"candidateCommit is not available in this checkout: {candidate_commit}"]
    if git("merge-base", "--is-ancestor", candidate_commit, "HEAD").returncode != 0:
        errors.append("candidateCommit is not an ancestor of the release tag")
        return errors

    diff = git("diff", "--name-only", f"{candidate_commit}..HEAD")
    if diff.returncode != 0:
        return [f"could not inspect post-candidate source drift: {diff.stderr.strip()}"]
    changed = {line.strip() for line in diff.stdout.splitlines() if line.strip()}
    forbidden = sorted(changed - ALLOWED_POST_CANDIDATE_PATHS)
    for path in forbidden:
        errors.append(f"source changed after candidate validation: {path}")
    return errors


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--evidence", type=Path, default=DEFAULT_EVIDENCE)
    parser.add_argument("--properties", type=Path, default=DEFAULT_PROPERTIES)
    parser.add_argument(
        "--artifact",
        type=Path,
        help="optionally bind the receipt to the exact signed RootTools APK",
    )
    parser.add_argument(
        "--verify-source",
        action="store_true",
        help="require candidateCommit to be an ancestor with receipt-only drift",
    )
    args = parser.parse_args()

    errors = validate(
        args.evidence,
        args.properties,
        args.artifact,
        ROOT if args.verify_source else None,
    )
    print("Root Tailscale release gate")
    if errors:
        for error in errors:
            print(f"ERROR: {error}")
        return 1
    print("PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
