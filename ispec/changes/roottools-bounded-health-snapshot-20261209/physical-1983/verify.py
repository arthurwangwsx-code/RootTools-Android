#!/usr/bin/env python3
"""离线复核冻结的四次 RootTools 原生回包；不连接设备、不执行采样命令。"""
import hashlib
import json
import os
from pathlib import Path
import stat

BASE = Path(__file__).resolve().parent
OBSERVATION_SHA = "f20e0b468731edfa5bd41d836cf99319faa804db1a7fa910faf63a2eb2fb2406"
GATE_SHA = "c7faed283ae9a6e38332b410461819f7c01171d02df57972bfab24c2377eee6e"
APK_SHA = "19837a0e4bd71218f18431a95e1696917b12966d4b73f2e82b9b095854635127"
SOURCE_COMMIT = "c77b98dc3bcbd060d9132266af025283b1ee1f60"
RUN_ID = "run-05293e3f20bd4914ac96eb1933cd0663"


def require(condition, reason):
    if not condition:
        raise SystemExit(reason)


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "重复 JSON 字段")
        result[key] = value
    return result


def decode(data):
    return json.loads(data, object_pairs_hook=unique_object)


def load_pinned(name, expected_sha):
    fd = os.open(BASE / name, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        info = os.fstat(stream.fileno())
        require(stat.S_ISREG(info.st_mode) and 0 < info.st_size <= 128 * 1024,
                "归档必须是有界普通文件")
        data = stream.read(info.st_size + 1)
    require(len(data) == info.st_size, "归档读取长度变化")
    require(hashlib.sha256(data).hexdigest() == expected_sha, "冻结归档摘要不符")
    return decode(data)


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode()


def main():
    evidence = load_pinned("observation.json", OBSERVATION_SHA)
    gate = load_pinned("gate.json", GATE_SHA)
    require(evidence["schemaVersion"] == 1 and
            evidence["kind"] == "ROOTTOOLS_1983_PHYSICAL_HEALTH_OBSERVATION",
            "观察版本或类型不符")
    require(evidence["installedApkSha256"] == APK_SHA and
            evidence["sourceCommit"] == SOURCE_COMMIT and
            evidence["installedByThisCoordinator"] is False,
            "产物或归属不符")
    identity = evidence["connectorIdentity"]
    completion = evidence["connectorCompletion"]
    require(identity["runId"] == completion["runId"] == gate["runId"] == RUN_ID,
            "连接器与资源门禁不是同一 run")
    for key in ("schemaVersion", "attemptId", "requestSha256", "deviceId", "bootId"):
        require(identity[key] == completion[key], "连接器终态身份不符")
    require(gate["status"] == "PASS" and gate["returnCode"] == 0 and gate["finishedAt"],
            "缺少独立资源门禁成功终态")
    require(completion["outcome"] == "succeeded" and
            completion["remoteExitConfirmed"] is True and
            completion["summaryCode"] == "FOUR_HEALTH_SAMPLES_CAPTURED",
            "连接器未确认原生退出")
    plan = evidence["requestPlan"]
    require(plan["tool"] == "mcp__codex_apps__android_exec_command", "原始调用工具不符")
    require(hashlib.sha256(canonical(plan)).hexdigest() == identity["requestSha256"],
            "真实请求与冻结连接器摘要不符")
    command = plan["arguments"]["cmd"]
    require(command.startswith("set -eu\nset -C\numask 077\n"), "原始 fail-closed 请求头不符")
    require(("= " + APK_SHA) in command and ("= " + identity["bootId"]) in command,
            "缺少已审 APK 与 boot 的原生前置核验")
    require(command.index(APK_SHA) < command.index("for n in 0 1 2 3; do"),
            "产物核验未在采样前执行")
    require("timeout 20 content call --uri content://com.arthur.roottools.health --method snapshot"
            in command, "原始采样入口不符")

    raw = evidence["nativeToolResults"]
    require(len(raw) == 4, "原始工具回包数不符")
    parsed = []
    for index, result in enumerate(raw):
        structured = result["structuredContent"]
        require(result["isError"] is False and structured["outputTruncated"] is False,
                "原始工具失败或输出被截断")
        require(result["content"] == [{"type": "text", "text": structured["result"]}],
                "工具结构化回包与文本不一致")
        require(structured["running"] is (index < 3), "原始会话阶段不符")
        if index < 3:
            require(structured["sessionId"] == 102, "原始会话身份变化")
        else:
            require(structured["exitCode"] == 0 and
                    structured["result"].endswith("Process exited with code 0."),
                    "缺少原始工具退出码")
        for line in structured["result"].splitlines():
            prefix = "Result: Bundle[{json="
            if line.startswith(prefix):
                require(line.endswith("}]"), "原始 Bundle 包装不完整")
                parsed.append(decode(line[len(prefix):-2]))
    require(len(parsed) == 4 and parsed == evidence["nativeSamples"],
            "解释样本与四次原始 Bundle 不完全相等")

    cleared = {
        "storage": {"data": None, "io": {"scope": "current_boot", "sectorBytes": 512,
                    "devices": [], "readBytes": None, "writtenBytes": None}},
        "ufs": {"preEolCode": None, "preEolStatus": "unknown",
                "lifeA": {"code": None, "consumedMinPercent": None,
                          "consumedMaxPercent": None, "state": "unknown"},
                "lifeB": {"code": None, "consumedMinPercent": None,
                          "consumedMaxPercent": None, "state": "unknown"}},
        "battery": dict.fromkeys(("cycleCount", "chargeFullMicroAh", "chargeFullDesignMicroAh",
                                 "estimatedCapacityPercent", "levelPercent", "temperatureC", "status")),
        "power": {"usbInputWatts": None, "batterySignedWatts": None,
                  "scope": "instantaneous", "batterySignConvention": "device_dependent"},
        "thermal": {"status": None, "apC": None, "skinC": None, "batteryC": None,
                    "source": "thermalservice", "sensorTimestampVerified": False},
    }
    durations = [sample["sampleDurationMs"] for sample in parsed]
    require(durations == [32677, 1035, 1131, 14145], "原始采样窗口不符")
    for index, sample in enumerate(parsed):
        require(sample["schemaVersion"] == 1 and sample["owner"] == "roottools" and
                sample["sourcePackage"] == "com.arthur.roottools" and sample["maxAgeMs"] == 5000,
                "原始健康合同或来源不符")
        if index in (0, 3):
            require(sample["status"] == "unavailable" and sample["reason"] == "probe_timeout" and
                    sample["bootId"] is None and sample["metrics"] == cleared,
                    "超窗结果保留了可用状态、boot 或旧指标")
        else:
            require(sample["status"] == "available" and sample["reason"] is None and
                    sample["bootId"] == identity["bootId"] and
                    0 <= sample["sampleDurationMs"] <= 5000,
                    "正常采样的状态、boot 或窗口不符")
    require(len({sample["observedAtMs"] for sample in parsed}) == 4 and
            len({sample["elapsedRealtimeMs"] for sample in parsed}) == 4,
            "四次原始时间戳事实变化")
    interpretation = evidence["interpretation"]
    require(interpretation["cacheReuseObservedInTheseFourQueries"] is False and
            interpretation["suspendDeliberatelyForced"] is False and
            interpretation["deviceEnergyOrLongDurationQualification"] is False and
            evidence["candidateTransport"]["nativeInstallCalled"] is False,
            "不能把短样本变成缓存、强制休眠、安装或长期验收")
    print(json.dumps({
        "schemaVersion": 1,
        "status": "PASS_RECORDED_NATIVE_OBSERVATIONS",
        "observationSha256": OBSERVATION_SHA,
        "gateSha256": GATE_SHA,
        "runId": RUN_ID,
        "installedApkSha256": APK_SHA,
        "artifactIdentityBasis": "EXACT_NATIVE_REQUEST_GUARD_AND_ZERO_EXIT",
        "originalBundleCount": len(parsed),
        "overBudgetRejectedMs": [32677, 14145],
        "withinBudgetAvailableMs": [1035, 1131],
        "allOverBudgetMeasurementsCleared": True,
        "uniqueCompletionTimestamps": True,
        "cacheReuse": "NOT_OBSERVED_FOR_1983",
        "perQueryIpcAndIoBound": "NOT_ESTABLISHED_BY_THIS_ARCHIVE",
        "newHardwareReferenceComparison": "NOT_ESTABLISHED_BY_THIS_ARCHIVE",
        "forcedSuspend": "NOT_PERFORMED",
        "longDurationOrEnergyAcceptance": "NOT_PERFORMED",
        "deviceCallsByThisVerifier": 0,
    }, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
