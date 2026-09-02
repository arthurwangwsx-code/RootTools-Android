#!/usr/bin/env python3
"""Fail closed unless the Redmi-first Root Tailscale acceptance receipt is complete."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
from datetime import datetime
from pathlib import Path
from typing import Any


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_EVIDENCE = ROOT / "docs" / "validation" / "root-tailscale-release-gate.json"
DEFAULT_PROPERTIES = ROOT / "gradle.properties"
SHA256 = re.compile(r"[0-9a-f]{64}")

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
    args = parser.parse_args()

    errors = validate(args.evidence, args.properties, args.artifact)
    print("Root Tailscale release gate")
    if errors:
        for error in errors:
            print(f"ERROR: {error}")
        return 1
    print("PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
