#!/usr/bin/env python3
"""构建固定只读 Android burst probe；不连接、安装或调用设备。"""
import argparse
import hashlib
import json
from pathlib import Path
import os
import stat
import subprocess
import zipfile

SOURCE = Path(__file__).resolve().with_name("RootToolsHealthContentBurst.java")
TEST = Path(__file__).resolve().with_name("RootToolsHealthContentBurstTest.java")
ROOT = Path(__file__).resolve().parents[3]
MAIN = "com.arthur.roottools.validation.RootToolsHealthContentBurst"
PLATFORM_EVIDENCE = ROOT / "ispec/changes/roottools-bounded-health-snapshot-20261209/standard-content-platform-observation.json"
PLATFORM_EVIDENCE_SHA = "ff492a9fd9b77eef0c6d00436fda609eb7db1bd2cd115f4b81c7f292d4ae6fc1"
PLATFORM_JAR_SHA = "ebf877c16a91468906ceb1f93b97cc0b3a127d0476a43b829247c384d602f44d"


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def sha(data):
    return hashlib.sha256(data).hexdigest()


def file_info(path):
    data = path.read_bytes()
    return {"path": str(path), "bytes": len(data), "sha256": sha(data),
            "mode": oct(stat.S_IMODE(path.stat().st_mode))}


def canonical(value):
    return (json.dumps(value, ensure_ascii=False, sort_keys=True, separators=(",", ":")) + "\n").encode()



def verify_platform_evidence():
    data = PLATFORM_EVIDENCE.read_bytes()
    require(sha(data) == PLATFORM_EVIDENCE_SHA, "平台原始观察摘要变化")
    evidence = json.loads(data)
    identity, completion = evidence["gateIdentity"], evidence["completion"]
    for key in ("runId", "attemptId", "requestSha256", "deviceId", "bootId"):
        require(identity[key] == completion[key], "平台观察 connector 绑定变化")
    request_bytes = json.dumps(evidence["request"], ensure_ascii=False, sort_keys=True,
                              separators=(",", ":")).encode()
    require(sha(request_bytes) == identity["requestSha256"], "平台实际请求摘要不符")
    require(evidence["kind"] == "ANDROID_STANDARD_CONTENT_CONTRACT_OBSERVATION"
            and completion["outcome"] == "succeeded" and completion["remoteExitConfirmed"] is True
            and completion["summaryCode"] == "CONTENT_CLI_IDENTITY_OBSERVED", "平台观察非成功终态")
    raw = evidence["nativeToolResults"]
    require(len(raw) == 1, "平台原始回包数变化")
    native = raw[0]["structuredContent"]
    require(raw[0]["isError"] is False and native["running"] is False
            and native["exitCode"] == 0 and native["outputTruncated"] is False
            and raw[0]["content"] == [{"type": "text", "text": native["result"]}],
            "平台原始终态不符")
    expected = (
        "36\n0:2000:755:1:135:/system/bin/content\n"
        "8634de7e2a52e53277844096a1cda979b8c164120e802b53923cf745c2059053  /system/bin/content\n"
        "#!/system/bin/sh\nexport CLASSPATH=/system/framework/content.jar\n"
        'exec app_process /system/bin com.android.commands.content.Content "$@"\n'
        "0:0:644:1:20158:/system/framework/content.jar\n"
        + PLATFORM_JAR_SHA + "  /system/framework/content.jar\nProcess exited with code 0."
    )
    require(native["result"] == expected, "已观察平台 launcher/JAR 身份变化")
    return {
        "evidence": file_info(PLATFORM_EVIDENCE),
        "runId": identity["runId"], "runtimeSdk": 36,
        "entry": "com.android.commands.content.Content.main",
        "launcher": {"path": "/system/bin/content", "bytes": 135, "uid": 0, "gid": 2000,
                     "mode": "0755", "sha256": "8634de7e2a52e53277844096a1cda979b8c164120e802b53923cf745c2059053"},
        "jar": {"path": "/system/framework/content.jar", "bytes": 20158, "uid": 0, "gid": 0,
                "mode": "0644", "sha256": PLATFORM_JAR_SHA},
        "platformJarBundledOrModified": False,
        "entryNotExecutedByBuild": True,
        "mustRevalidateOnDeviceBeforeExecution": True,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jdk-root", type=Path, required=True)
    parser.add_argument("--sdk-root", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    require(args.output.is_absolute() and not args.output.exists(), "输出必须是新的绝对路径")
    os.umask(0o077)
    out = args.output
    out.mkdir(mode=0o700, parents=False)
    for name in ("classes", "host-tests", "dex", "logs"):
        (out / name).mkdir(mode=0o700)
    java = (args.jdk_root / "bin/java").resolve(strict=True)
    javac = (args.jdk_root / "bin/javac").resolve(strict=True)
    android = (args.sdk_root / "platforms/android-35/android.jar").resolve(strict=True)
    d8 = (args.sdk_root / "build-tools/35.0.0/lib/d8.jar").resolve(strict=True)
    source_paths = [SOURCE, TEST, Path(__file__).resolve(), PLATFORM_EVIDENCE]
    sources_before = [file_info(path) for path in source_paths]
    platform = verify_platform_evidence()
    tools_before = [file_info(path) for path in (java, javac, android, d8)]
    commands = []

    def run(name, argv):
        result = subprocess.run([str(x) for x in argv], cwd=ROOT, capture_output=True,
                                timeout=60, check=False)
        log = out / "logs" / (name + ".log")
        data = result.stdout + result.stderr
        log.write_bytes(data)
        commands.append({"name": name, "argv": [str(x) for x in argv],
                         "exitCode": result.returncode, "log": file_info(log)})
        require(result.returncode == 0, "构建命令失败；原始日志已保存: " + name)
        return data.decode("utf-8", errors="replace").strip()

    java_version = run("java-version", [java, "-version"])
    javac_version = run("javac-version", [javac, "-version"])
    d8_version = run("d8-version", [java, "-Xmx256m", "-cp", d8, "com.android.tools.r8.D8", "--version"])
    run("javac", [javac, "-J-Xmx256m", "--release", "8", "-Xlint:all", "-Werror",
                  "-classpath", android, "-d", out / "classes", SOURCE])
    run("javac-host-tests", [javac, "-J-Xmx256m", "--release", "8", "-Xlint:all", "-Werror",
                            "-classpath", os.pathsep.join((str(out / "classes"), str(android))),
                            "-d", out / "host-tests", TEST])
    host_test_output = run("host-framing-tests", [java, "-Xmx64m", "-cp",
        os.pathsep.join((str(out / "host-tests"), str(out / "classes"), str(android))), MAIN + "Test"])
    require(host_test_output == "PASS_HOST_CAPTURE_FRAMING assertions=17 androidCalls=0 platformMainInvocations=0",
            "host framing fixture 未产生约定结果")
    classes = sorted((out / "classes").rglob("*.class"))
    require(classes, "没有 Java class 输出")
    run("d8", [java, "-Xmx256m", "-cp", d8, "com.android.tools.r8.D8",
               "--release", "--thread-count", "1", "--min-api", "28", "--lib", android,
               "--output", out / "dex", *classes])
    dex = out / "dex/classes.dex"
    require(sorted(x.name for x in (out / "dex").iterdir()) == ["classes.dex"], "DEX 输出不唯一")
    dex_bytes = dex.read_bytes()
    require(dex_bytes.startswith(b"dex\n") and dex_bytes[7:8] == b"\0", "DEX 头错误")
    jar = out / "roottools-health-content-burst-v2.jar"
    with zipfile.ZipFile(jar, "x", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        entry = zipfile.ZipInfo("classes.dex", (1980, 1, 1, 0, 0, 0))
        entry.create_system = 3
        entry.external_attr = 0o600 << 16
        entry.compress_type = zipfile.ZIP_DEFLATED
        archive.writestr(entry, dex_bytes, compresslevel=9)
    with zipfile.ZipFile(jar) as archive:
        require(archive.namelist() == ["classes.dex"] and archive.testzip() is None
                and archive.read("classes.dex") == dex_bytes, "JAR 回读不一致")
    require(jar.stat().st_size <= 128 * 1024, "验证产物超出小文件预算")
    require(sources_before == [file_info(path) for path in source_paths],
            "构建期间源码变化")
    require(tools_before == [file_info(path) for path in (java, javac, android, d8)],
            "构建期间工具链变化")
    manifest = {
        "schemaVersion": 1, "kind": "ROOTTOOLS_HEALTH_CONTENT_BURST_BUILD", "probeVersion": 2,
        "status": "BUILT_NOT_DEVICE_EXECUTED", "mainClass": MAIN,
        "sourceBaseCommit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
        "sourceInputs": sources_before, "sourceInputsSha256": sha(canonical(sources_before)),
        "sourceInputsStable": True, "toolchainInputs": tools_before, "toolchainInputsStable": True,
        "javaVersion": java_version, "javacVersion": javac_version, "d8Version": d8_version,
        "androidCompileApi": 35, "minimumRuntimeApi": 28, "requiredObservedRuntimeApi": 36,
        "commands": commands, "hostFramingAssertions": 17, "platformContract": platform,
        "dex": file_info(dex), "artifact": file_info(jar),
        "uri": "content://com.arthur.roottools.health", "method": "snapshot",
        "callCount": 4, "callerArguments": [], "outputPolicy": "ONE_FINAL_JSON",
        "platformArgumentsPerCall": ["call", "--uri", "content://com.arthur.roottools.health", "--method", "snapshot"],
        "callerIdentityPolicy": "UNCHANGED_PROCESS_UID_STANDARD_PLATFORM_CLI",
        "stdoutBytesPerCall": 132096, "stderrBytesPerCall": 32768,
        "automaticFallback": False, "automaticReplay": False,
        "productionAppCodeCompiled": False, "deviceExecuted": False,
        "physicalCacheReuse": "NOT_YET_TESTED",
        "nativeInvocation": ["/system/bin/env", "CLASSPATH=/system/framework/content.jar:<verified-private-jar>",
                             "/system/bin/app_process", "-Xmx64m", "/system/bin", MAIN],
    }
    (out / "manifest.json").write_bytes((json.dumps(manifest, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode())
    print(json.dumps({"status": manifest["status"], "artifact": manifest["artifact"],
                      "manifest": file_info(out / "manifest.json"),
                      "sourceInputsSha256": manifest["sourceInputsSha256"]}, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
