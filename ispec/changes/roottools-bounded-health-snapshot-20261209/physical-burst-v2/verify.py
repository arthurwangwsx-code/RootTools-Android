#!/usr/bin/env python3
"""离线核对标准 content v2 的实际四响应缓存窗口；不运行设备命令。"""
import hashlib
import json
import os
from pathlib import Path
import stat

BASE = Path(__file__).resolve().parent
OBSERVATION_SHA = "d65c2e9cc493acf1efb612b6182b74fd6d76b5bfb6b5a534cffa57cef97d631f"
GATE_SHA = "5d49bb12e3b78ec59c7cc15dd94d605e53007b9686fb18b00421bbb5de13d5e3"
BUILD_SHA = "d73f09099493e5fed52e59babd2bd6cc247dfaade4f3967ec5f842ae2bac4013"
JAR_SHA = "105191ccd97df3b4d4ba6db0a4e52f06b04b8d4c0f11a8aa2cd8f8c4fdb95961"
APK_SHA = "19837a0e4bd71218f18431a95e1696917b12966d4b73f2e82b9b095854635127"
PLATFORM_SHA = "ebf877c16a91468906ceb1f93b97cc0b3a127d0476a43b829247c384d602f44d"
RUN_ID = "run-d534c5c935074f6b9682cb350961b116"


def require(value, reason):
    if not value:
        raise SystemExit(reason)


def unique(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "重复 JSON 字段")
        result[key] = value
    return result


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
            "原证据摘要或读取字节变化")
    return decode(data)


def canonical(value):
    return json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")).encode()


def main():
    evidence = pinned(BASE / "observation.json", OBSERVATION_SHA)
    gate = pinned(BASE / "gate.json", GATE_SHA)
    build = pinned(BASE.parent / "health-content-burst-v2-build.json", BUILD_SHA)
    original = pinned(BASE.parent / "physical-burst-v1/observation.json",
                      "4e3b55e59ca7a370a855dfaa1158f20651badbb3500752c23a0de0ee7f30450c")
    require(original["report"]["ok"] is False and original["report"]["completedCalls"] == 0
            and original["report"]["failureType"] == "java.lang.SecurityException"
            and evidence["supersedesOriginalV1Failure"] is False, "原 v1 失败不得覆盖")
    require(evidence["kind"] == "ROOTTOOLS_STANDARD_CONTENT_BURST_V2_PHYSICAL_RESULT"
            and evidence["schemaVersion"] == 1 and evidence["artifact"] == build
            and build["artifact"]["sha256"] == JAR_SHA and build["artifact"]["bytes"] == 5257
            and build["status"] == "BUILT_NOT_DEVICE_EXECUTED"
            and build["deviceExecuted"] is False, "冻结构建来源或原构建时状态变化")
    identity, completion = evidence["gateIdentity"], evidence["completion"]
    require(identity["runId"] == completion["runId"] == gate["runId"] == RUN_ID,
            "原生门禁身份变化")
    for key in ("schemaVersion", "attemptId", "requestSha256", "deviceId", "bootId"):
        require(identity[key] == completion[key], "连接器请求/终态身份不一致")
    require(gate["status"] == "PASS" and gate["returnCode"] == 0 and gate["finishedAt"]
            and completion["outcome"] == "succeeded" and completion["remoteExitConfirmed"] is True
            and completion["summaryCode"] == "STANDARD_CONTENT_BURST_V2_FINISHED",
            "没有完整原生成功终态")
    request = evidence["request"]
    require(request["tool"] == "mcp__codex_apps__android_exec_command"
            and hashlib.sha256(canonical(request)).hexdigest() == identity["requestSha256"],
            "原始请求摘要不符")
    cmd = request["arguments"]["cmd"]
    require(cmd.startswith("set -eu\nset -o pipefail\nset -C\numask 077\n")
            and cmd.splitlines().count("fence_inputs") == 2, "原生前后 guard 不完整")
    launch = cmd.index("if /system/bin/timeout 60 /system/bin/env CLASSPATH=")
    post = cmd.index('printf \'{"schemaVersion":1,"kind":"ROOTTOOLS_BURST_V2_POST_VERIFICATION"')
    require(launch < cmd.rfind("\nfence_inputs\n") < post
            and cmd.index(JAR_SHA) < launch
            and cmd.rfind("= " + JAR_SHA) > launch
            and cmd.index(PLATFORM_SHA) < launch and cmd.index(APK_SHA) < launch
            and "CLASSPATH=/system/framework/content.jar:" in cmd
            and "com.arthur.roottools.validation.RootToolsHealthContentBurst >" in cmd
            and cmd.endswith('exit "$rc"\n'), "固定入口或前后产物 guard 次序不符")

    raw = evidence["nativeToolResults"]
    require(len(raw) == 2, "原始工具回包分页数不符")
    parsed = []
    for index, item in enumerate(raw):
        data = item["structuredContent"]
        require(item["isError"] is False and data["outputTruncated"] is False
                and item["content"] == [{"type": "text", "text": data["result"]}],
                "原始工具失败/截断/两种输出表示不一致")
        require(data["running"] is (index == 0), "会话阶段不符")
        if index == 0:
            require(data["sessionId"] == 115
                    and data["result"] == "Process running with session ID 115.",
                    "原始会话身份不符")
        else:
            lines = data["result"].splitlines()
            require(data["exitCode"] == 0 and len(lines) == 3
                    and lines[-1] == "Process exited with code 0.",
                    "原生退出码、额外 stderr 或最终记录数量不符")
            parsed = [decode(line) for line in lines[:2]]
    require(parsed == [evidence["report"], evidence["postVerification"]],
            "解释报告或后验 marker 与原始工具回包不相等")
    report, marker = parsed
    require(marker == {
        "schemaVersion": 1, "kind": "ROOTTOOLS_BURST_V2_POST_VERIFICATION",
        "probeExitCode": 0, "apkSha256": APK_SHA, "platformJarSha256": PLATFORM_SHA,
        "jarSha256": JAR_SHA, "bootId": identity["bootId"], "sdk": 36,
        "postVerificationPassed": True,
    }, "原生后验 marker 不完整")
    require(report["kind"] == "ROOTTOOLS_HEALTH_CACHE_BURST"
            and report["schemaVersion"] == 1 and report["probeVersion"] == 2
            and report["callerUid"] == 0 and report["runtimeSdk"] == 36
            and report["uri"] == "content://com.arthur.roottools.health"
            and report["method"] == "snapshot" and report["requestedCalls"] == 4
            and report["platformMain"] == "com.android.commands.content.Content"
            and report["platformJarSha256Expected"] == PLATFORM_SHA
            and report["ok"] is True and report["attemptedCalls"] == report["completedCalls"] == 4
            and report["cacheAcceptance"] == "REQUIRES_RECORDED_RESPONSE_REVIEW",
            "实际探针和有限响应合同不符")
    calls = report["calls"]
    require(len(calls) == 4 and [c["durationMs"] for c in calls] == [1158, 7, 3, 4],
            "实际调用数量/耗时变化")
    samples, ages, usable_ages, projected = [], [], [], []
    previous_finish = report["burstStartedElapsedRealtimeMs"]
    for index, call in enumerate(calls):
        wire = call["wireJson"]
        sample = decode(wire)
        start, finish = call["startedElapsedRealtimeMs"], call["finishedElapsedRealtimeMs"]
        require(call["ordinal"] == index and start >= previous_finish and finish >= start
                and finish - start == call["durationMs"], "调用 elapsed 窗口不一致")
        previous_finish = finish
        require(call["standardContentStdout"] == "Result: Bundle[{json=" + wire + "}]\n"
                and call["standardContentStderr"] == "" and call["stdoutTruncated"] is False
                and call["stderrTruncated"] is False and call["validHealthResponse"] is True
                and len(wire.encode()) <= 128 * 1024, "原平台双流/Bundle/JSON 不一致")
        require(sample["schemaVersion"] == 1 and sample["owner"] == "roottools"
                and sample["sourcePackage"] == "com.arthur.roottools"
                and sample["bootId"] == identity["bootId"] and sample["status"] == "available"
                and sample["reason"] is None and sample["maxAgeMs"] == 5000,
                "实际快照来源/有效状态不符")
        age = finish - sample["elapsedRealtimeMs"]
        usable = age + sample["sampleDurationMs"]
        require(0 <= age and 0 <= sample["sampleDurationMs"] <= usable <= 5000,
                "整个采样窗口和返回时年龄不满足 freshness")
        ages.append(age)
        usable_ages.append(usable)
        samples.append(sample)
        projected.append({
            "ordinal": index, "callMs": call["durationMs"],
            "sampleDurationMs": sample["sampleDurationMs"], "status": sample["status"],
            "observedAtMs": sample["observedAtMs"], "elapsedRealtimeMs": sample["elapsedRealtimeMs"],
            "ageAtReturnMs": age, "reason": sample["reason"],
        })
    require(len({c["wireJson"] for c in calls}) == 1 and all(s == samples[0] for s in samples),
            "原始 wire JSON 或解码对象不完全一致")
    first = samples[0]
    require(first["sampleDurationMs"] == 1122 and first["elapsedRealtimeMs"] == 725983257
            and first["observedAtMs"] == 1796813904440 and ages == [6, 14, 17, 21],
            "冻结缓存时间事实变化")
    require(report["startedElapsedRealtimeMs"] == report["burstStartedElapsedRealtimeMs"] == 725982104
            and report["finishedElapsedRealtimeMs"] == calls[-1]["finishedElapsedRealtimeMs"] == 725983278,
            "完整 burst 窗口不符")
    review = evidence["review"]
    require(review["projected"] == projected and review["identicalWireResponses"] is True
            and review["validAvailableSamples"] == 4 and review["maximumAgeMs"] == 5000
            and review["permissionsChanged"] is False and review["wakelockUsed"] is False
            and review["providerMutations"] is False
            and evidence["physicalCacheReuse"] == "OBSERVED_IDENTICAL_WIRE_RESPONSE_WITHIN_TTL",
            "解释结论与原生回包不一致")
    print(json.dumps({
        "schemaVersion": 1, "status": "PASS_RECORDED_CACHE_WINDOW",
        "runId": RUN_ID, "observationSha256": OBSERVATION_SHA, "gateSha256": GATE_SHA,
        "buildManifestSha256": BUILD_SHA, "originalNativeExitCode": 0,
        "originalV1FailureRetained": True, "postVerification": "PASS_EXPLICIT_NATIVE_MARKER",
        "originalHealthResponses": 4, "identicalWireJson": True,
        "wireJsonSha256": hashlib.sha256(calls[0]["wireJson"].encode()).hexdigest(),
        "callDurationsMs": [1158, 7, 3, 4], "burstElapsedMs": 1174,
        "sampleDurationMs": 1122, "ageAtReturnMs": ages, "usableAgeAtReturnMs": usable_ages,
        "cacheReuse": "OBSERVED_FOR_THIS_1983_WINDOW",
        "failureCooldown": "NOT_OBSERVED_NO_UNAVAILABLE_SAMPLE",
        "generalIpcDeadline": "NOT_ESTABLISHED",
        "incrementalIoOrEnergyOverhead": "NOT_MEASURED",
        "newHardwareReferenceComparison": "NOT_PERFORMED",
        "longDurationAcceptance": "NOT_PERFORMED",
        "deviceCallsByThisVerifier": 0, "replayPerformedByThisArchive": False,
    }, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
