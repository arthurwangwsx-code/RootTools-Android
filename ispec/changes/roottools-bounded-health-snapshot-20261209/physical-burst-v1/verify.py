#!/usr/bin/env python3
"""离线核对固定 SystemContext burst 的真实失败；不连接设备，不运行探针。"""
import hashlib
import json
import os
from pathlib import Path
import stat

BASE = Path(__file__).resolve().parent
OBSERVATION_SHA = "4e3b55e59ca7a370a855dfaa1158f20651badbb3500752c23a0de0ee7f30450c"
GATE_SHA = "e09a1420e66cbecc72506a2d60c0e4105952c031943b1eb885628d5fd3be0d4c"
BUILD_SHA = "b2b88a95badc9e67f48142baacb3b5ce43a2911c8fc95fb59c0c8422bd6be2d2"
JAR_SHA = "2703033665f0abdc1e119f20a919eace38abde2d43dbae93d0d1391b1a9b9c4b"
APK_SHA = "19837a0e4bd71218f18431a95e1696917b12966d4b73f2e82b9b095854635127"
RUN_ID = "run-99b4f028ab9a4bf8a97e996e332f6af1"


def require(value, reason):
    if not value:
        raise SystemExit(reason)


def unique(pairs):
    value = {}
    for key, item in pairs:
        require(key not in value, "重复 JSON 字段")
        value[key] = item
    return value


def decode(data):
    return json.loads(data, object_pairs_hook=unique)


def pinned(path, expected):
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        info = os.fstat(stream.fileno())
        require(stat.S_ISREG(info.st_mode) and 0 < info.st_size <= 128 * 1024,
                "证据必须是有界普通文件")
        data = stream.read(info.st_size + 1)
    require(len(data) == info.st_size and hashlib.sha256(data).hexdigest() == expected,
            "证据字节或摘要不符")
    return decode(data)


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode()


def main():
    evidence = pinned(BASE / "observation.json", OBSERVATION_SHA)
    gate = pinned(BASE / "gate.json", GATE_SHA)
    build = pinned(BASE.parent / "health-cache-burst-build.json", BUILD_SHA)
    require(evidence["schemaVersion"] == 1 and
            evidence["kind"] == "ROOTTOOLS_FIXED_BURST_PHYSICAL_RESULT",
            "证据版本或类型不符")
    require(evidence["artifact"] == build and
            build["artifact"]["sha256"] == JAR_SHA and build["artifact"]["bytes"] == 3445 and
            build["callCount"] == 4 and build["callerArguments"] == [] and
            evidence["installedApkSha256"] == APK_SHA,
            "原构建输入或冻结产物不符")
    require(build["deviceExecuted"] is False and build["status"] == "BUILT_NOT_DEVICE_EXECUTED",
            "原构建回执不得事后改写成实机结果")

    identity = evidence["gateIdentity"]
    completion = evidence["completion"]
    require(identity["runId"] == completion["runId"] == gate["runId"] == RUN_ID,
            "连接器与原资源门禁身份不符")
    for key in ("schemaVersion", "attemptId", "requestSha256", "deviceId", "bootId"):
        require(identity[key] == completion[key], "连接器终态绑定不符")
    require(gate["status"] == "FAIL" and gate["returnCode"] == 1 and gate["finishedAt"],
            "必须保留原始失败门禁")
    require(completion["outcome"] == "failed" and completion["remoteExitConfirmed"] is True
            and completion["summaryCode"] == "NATIVE_STEP_FAILED",
            "原生失败终态不符")
    request = evidence["request"]
    require(request["tool"] == "mcp__codex_apps__android_exec_command" and
            hashlib.sha256(canonical(request)).hexdigest() == identity["requestSha256"],
            "原请求与连接器摘要不符")
    cmd = request["arguments"]["cmd"]
    launch = cmd.index("if /system/bin/timeout 50 /system/bin/env CLASSPATH=")
    require(cmd.startswith("set -eu\nset -o pipefail\nset -C\numask 077\n"),
            "原 fail-closed 请求头不符")
    for expected in (JAR_SHA, APK_SHA, identity["bootId"], identity["deviceId"]):
        require(cmd.index(expected) < launch, "启动前缺少冻结身份 guard")
    require("com.arthur.roottools.validation.RootToolsHealthCacheBurst > "
            "roottools-cache-burst.result.json" in cmd,
            "原探针入口不符")
    require(cmd.rfind(APK_SHA) > launch and cmd.rfind(identity["bootId"]) > launch and
            cmd.endswith('exit "$rc"'), "原命令后验 guard 或退出策略变化")
    # exit 1 also permits a later set -e guard failure; do not infer its success.
    raw = evidence["nativeToolResults"]
    require(len(raw) == 2, "原始工具分页数不符")
    reports = []
    for index, item in enumerate(raw):
        data = item["structuredContent"]
        require(item["isError"] is False and data["outputTruncated"] is False and
                item["content"] == [{"type": "text", "text": data["result"]}],
                "原始工具失败、截断或两种表示不一致")
        require(data["running"] is (index == 0), "原始会话阶段不符")
        if index == 0:
            require(data["sessionId"] == 112, "原始会话身份不符")
        else:
            require(data["exitCode"] == 1 and
                    data["result"].endswith("Process exited with code 1."),
                    "原始终态不是 exit 1")
        for line in data["result"].splitlines():
            if line.startswith("{"):
                reports.append(decode(line))
    require(reports == [evidence["report"]], "原始输出与解释后的报告不相等")
    result = reports[0]
    require(result["schemaVersion"] == 1 and result["kind"] == "ROOTTOOLS_HEALTH_CACHE_BURST"
            and result["probeVersion"] == 1 and result["callerUid"] == 0
            and result["uri"] == "content://com.arthur.roottools.health"
            and result["method"] == "snapshot" and result["requestedCalls"] == 4,
            "实际探针或调用身份不符")
    require(result["ok"] is False and result["completedCalls"] == 0 and result["calls"] == []
            and result["failureStage"] == "snapshot_0"
            and result["failureCode"] == "PLATFORM_CALL_REJECTED_OR_FAILED"
            and result["failureType"] == "java.lang.SecurityException",
            "不能将平台拒绝解释成健康快照或缓存通过")
    require([result[k] for k in ("startedElapsedRealtimeMs", "burstStartedElapsedRealtimeMs",
                                "finishedElapsedRealtimeMs")] ==
            [725005354, 725006153, 725006154], "原始 Android elapsed 窗口变化")
    require(evidence["originalFailureRetained"] is True and evidence["permissionChanges"] is False,
            "原失败或权限边界变化")
    print(json.dumps({
        "schemaVersion": 1,
        "status": "PASS_RECORDED_PROBE_FAILURE",
        "physicalOutcome": "FAILED_PLATFORM_SECURITY_EXCEPTION",
        "observationSha256": OBSERVATION_SHA,
        "gateSha256": GATE_SHA,
        "buildManifestSha256": BUILD_SHA,
        "runId": RUN_ID,
        "originalNativeExitCode": 1,
        "originalGateStatus": "FAIL",
        "completedCalls": 0,
        "healthResponses": 0,
        "preLaunchIdentityGuards": "SATISFIED_BEFORE_RECORDED_PROBE",
        "postLaunchGuards": "REQUESTED_NOT_INDEPENDENTLY_CONFIRMED",
        "cacheReuse": "NOT_OBSERVED",
        "failureCooldown": "NOT_OBSERVED",
        "attributionRootCause": "NOT_CONFIRMED",
        "deviceCallsByThisVerifier": 0,
        "replayPerformedByThisArchive": False,
    }, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
