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

SOURCE = Path(__file__).resolve().with_name("RootToolsHealthCacheBurst.java")
ROOT = Path(__file__).resolve().parents[3]
MAIN = "com.arthur.roottools.validation.RootToolsHealthCacheBurst"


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
    for name in ("classes", "dex", "logs"):
        (out / name).mkdir(mode=0o700)
    java = (args.jdk_root / "bin/java").resolve(strict=True)
    javac = (args.jdk_root / "bin/javac").resolve(strict=True)
    android = (args.sdk_root / "platforms/android-35/android.jar").resolve(strict=True)
    d8 = (args.sdk_root / "build-tools/35.0.0/lib/d8.jar").resolve(strict=True)
    sources_before = [file_info(SOURCE), file_info(Path(__file__).resolve())]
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
    classes = sorted((out / "classes").rglob("*.class"))
    require(classes, "没有 Java class 输出")
    run("d8", [java, "-Xmx256m", "-cp", d8, "com.android.tools.r8.D8",
               "--release", "--thread-count", "1", "--min-api", "28", "--lib", android,
               "--output", out / "dex", *classes])
    dex = out / "dex/classes.dex"
    require(sorted(x.name for x in (out / "dex").iterdir()) == ["classes.dex"], "DEX 输出不唯一")
    dex_bytes = dex.read_bytes()
    require(dex_bytes.startswith(b"dex\n") and dex_bytes[7:8] == b"\0", "DEX 头错误")
    jar = out / "roottools-health-cache-burst.jar"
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
    require(sources_before == [file_info(SOURCE), file_info(Path(__file__).resolve())],
            "构建期间源码变化")
    require(tools_before == [file_info(path) for path in (java, javac, android, d8)],
            "构建期间工具链变化")
    manifest = {
        "schemaVersion": 1, "kind": "ROOTTOOLS_HEALTH_CACHE_BURST_BUILD",
        "status": "BUILT_NOT_DEVICE_EXECUTED", "mainClass": MAIN,
        "sourceBaseCommit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
        "sourceInputs": sources_before, "sourceInputsSha256": sha(canonical(sources_before)),
        "sourceInputsStable": True, "toolchainInputs": tools_before, "toolchainInputsStable": True,
        "javaVersion": java_version, "javacVersion": javac_version, "d8Version": d8_version,
        "androidCompileApi": 35, "minimumRuntimeApi": 28, "commands": commands,
        "dex": file_info(dex), "artifact": file_info(jar),
        "uri": "content://com.arthur.roottools.health", "method": "snapshot",
        "callCount": 4, "callerArguments": [], "outputPolicy": "ONE_FINAL_JSON",
        "productionAppCodeCompiled": False, "deviceExecuted": False,
        "physicalCacheReuse": "NOT_YET_TESTED",
        "nativeInvocation": ["/system/bin/env", "CLASSPATH=<verified-private-jar>",
                             "/system/bin/app_process", "-Xmx64m", "/system/bin", MAIN],
    }
    (out / "manifest.json").write_bytes((json.dumps(manifest, ensure_ascii=False, sort_keys=True, indent=2) + "\n").encode())
    print(json.dumps({"status": manifest["status"], "artifact": manifest["artifact"],
                      "manifest": file_info(out / "manifest.json"),
                      "sourceInputsSha256": manifest["sourceInputsSha256"]}, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
