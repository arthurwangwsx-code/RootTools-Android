from __future__ import annotations

import importlib.util
import hashlib
import json
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
MODULE_PATH = ROOT / "scripts" / "root_tailscale_release_gate.py"
SPEC = importlib.util.spec_from_file_location("root_tailscale_release_gate", MODULE_PATH)
assert SPEC is not None and SPEC.loader is not None
gate = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(gate)


class RootTailscaleReleaseGateTest(unittest.TestCase):
    def setUp(self) -> None:
        self.temp_dir = tempfile.TemporaryDirectory()
        self.root = Path(self.temp_dir.name)
        self.properties = self.root / "gradle.properties"
        self.evidence = self.root / "evidence.json"
        self.artifact = self.root / "RootTools.apk"
        self.artifact.write_bytes(b"validated RootTools candidate")
        self.properties.write_text(
            "rootToolsVersionCode=6\nrootToolsVersionName=0.6.0-beta.1\n",
            encoding="utf-8",
        )

    def tearDown(self) -> None:
        self.temp_dir.cleanup()

    def complete_evidence(self) -> dict[str, object]:
        return {
            "schemaVersion": 1,
            "candidateVersionCode": 6,
            "candidateVersionName": "0.6.0-beta.1",
            "deviceRole": "redmi-first",
            "device": "Redmi Mi 9T Pro",
            "validatedAt": "2026-09-02T12:00:00+08:00",
            "artifactSha256": hashlib.sha256(self.artifact.read_bytes()).hexdigest(),
            "cases": {
                case: {"status": "pass", "evidence": f"receipt:{case}"}
                for case in gate.REQUIRED_CASES
            },
        }

    def write_evidence(self, payload: dict[str, object]) -> None:
        self.evidence.write_text(json.dumps(payload), encoding="utf-8")

    def test_complete_matching_receipt_passes(self) -> None:
        self.write_evidence(self.complete_evidence())

        self.assertEqual([], gate.validate(self.evidence, self.properties))

    def test_pending_case_blocks_release(self) -> None:
        payload = self.complete_evidence()
        payload["cases"][gate.REQUIRED_CASES[0]] = {"status": "pending", "evidence": ""}
        self.write_evidence(payload)

        errors = gate.validate(self.evidence, self.properties)

        self.assertTrue(any("pending" in error for error in errors))

    def test_version_mismatch_blocks_release(self) -> None:
        payload = self.complete_evidence()
        payload["candidateVersionName"] = "0.5.0-beta.1"
        self.write_evidence(payload)

        errors = gate.validate(self.evidence, self.properties)

        self.assertTrue(any("version name" in error for error in errors))

    def test_exact_artifact_hash_is_required_when_artifact_is_supplied(self) -> None:
        payload = self.complete_evidence()
        payload["artifactSha256"] = "a" * 64
        self.write_evidence(payload)

        errors = gate.validate(self.evidence, self.properties, self.artifact)

        self.assertTrue(any("does not match Redmi evidence" in error for error in errors))

    def test_missing_case_and_invalid_hash_block_release(self) -> None:
        payload = self.complete_evidence()
        del payload["cases"][gate.REQUIRED_CASES[-1]]
        payload["artifactSha256"] = "not-a-hash"
        self.write_evidence(payload)

        errors = gate.validate(self.evidence, self.properties)

        self.assertTrue(any("missing required case" in error for error in errors))
        self.assertTrue(any("artifactSha256" in error for error in errors))

    def test_release_workflow_invokes_fail_closed_gate(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "release-android.yml").read_text(encoding="utf-8")
        normalized_workflow = " ".join(workflow.split())

        self.assertIn("python3 scripts/root_tailscale_release_gate.py", workflow)
        self.assertLess(
            workflow.index("python3 scripts/root_tailscale_release_gate.py"),
            workflow.index("gh release create"),
        )
        artifact_gate = (
            "python3 scripts/root_tailscale_release_gate.py "
            "--artifact app/build/outputs/apk/release/app-release.apk"
        )
        self.assertIn(artifact_gate, normalized_workflow)
        self.assertGreater(
            normalized_workflow.index(artifact_gate),
            normalized_workflow.index("Build signed suite release APKs"),
        )
        self.assertLess(
            normalized_workflow.index(artifact_gate),
            normalized_workflow.index("Publish GitHub Release"),
        )


if __name__ == "__main__":
    unittest.main()
