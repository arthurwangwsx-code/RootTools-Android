#!/usr/bin/env python3
"""比较同一终态 receipt 的两份冻结记录；不读取活路径，不连接设备。"""
import hashlib
import json
import os
from pathlib import Path
import stat

BASE = Path(__file__).resolve().parent
OLD_SHA = "5d49bb12e3b78ec59c7cc15dd94d605e53007b9686fb18b00421bbb5de13d5e3"
NEW_SHA = "c5a7f800dbd82bb4a318a1f2ada04297bb906f6807cf5b620bc5f2b55a64aedb"


def load(name, expected):
    fd = os.open(BASE / name, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        info = os.fstat(stream.fileno())
        if not stat.S_ISREG(info.st_mode) or not 0 < info.st_size <= 16384:
            raise SystemExit("receipt 不是有界普通文件")
        data = stream.read(info.st_size + 1)
    if len(data) != info.st_size or hashlib.sha256(data).hexdigest() != expected:
        raise SystemExit("冻结 receipt 摘要变化")
    return json.loads(data)


old = load("gate.json", OLD_SHA)
new = load("gate-after-metadata-update.json", NEW_SHA)
changed = [key for key in sorted(set(old) | set(new)) if old.get(key) != new.get(key)]
if changed != ["heartbeatAt", "scratchCleanup"]:
    raise SystemExit("出现未审查的终态事实变化")
if any(old[key] != new[key] for key in set(old) & set(new) - set(changed)):
    raise SystemExit("执行字段发生变化")
for receipt in (old, new):
    if receipt["runId"] != "run-d534c5c935074f6b9682cb350961b116" or receipt["status"] != "PASS" or receipt["returnCode"] != 0:
        raise SystemExit("原生终态身份或结果变化")
print(json.dumps({
    "schemaVersion": 1, "status": "PASS_RECEIPT_METADATA_ONLY_UPDATE",
    "originalGateSha256": OLD_SHA, "laterGateSha256": NEW_SHA,
    "changed": {key: {"before": old.get(key), "after": new.get(key)} for key in changed},
    "executionFactsUnchanged": True, "originalFrozenSnapshotRetained": True,
    "physicalProbeRepeated": False, "deviceCallsByThisVerifier": 0,
}, ensure_ascii=False, sort_keys=True))
