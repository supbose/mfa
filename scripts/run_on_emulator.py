#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
run_on_emulator.py —— 在 Android 模拟器上打开 qsc 应用（一键脚本）

封装日常手动流程：
  1. 检测 adb 设备；若没有设备则自动启动指定 AVD（避免重复启动已在运行的模拟器）；
  2. 等待模拟器开机完成（sys.boot_completed=1）；
  3. （可选 --build）用 gradlew 构建 debug APK；
  4. 安装 APK（adb install -r）；
  5. 启动 MainActivity；
  6. 确认前台 Activity 并抓取当前界面文字（uiautomator dump）。

设计约定：
  - 路径全部走常量 + 自动探测，适配本机（Windows / Git Bash 环境，adb 不在 PATH）。
  - 用 subprocess 直接调 adb/emulator.exe 的绝对路径，不依赖 shell 的 PATH 继承。
  - 模拟器启动后轮询开机状态，不盲等；超时明确报错。
  - 与 build_aars.py 一致：向上查找同时含 qsc/udb/qup/scan 四目录的祖先作为工作区根，
    也可用环境变量 QINGSHU_ANDROID_ROOT 显式指定。

用法：
  python run_on_emulator.py                 # 安装现有 APK 并启动（最常用）
  python run_on_emulator.py --build         # 先 gradlew assembleDebug 再装
  python run_on_emulator.py --no-install    # 跳过安装，仅启动已安装的应用
  python run_on_emulator.py --avd MyAVD     # 指定其他 AVD
  注：切换语言请在 App 内操作（我的 → 语言），App 用 autoStoreLocales，
      adb 直接设 app locale 会被其持久化设置覆盖，故脚本不提供 --locale。
  python run_on_emulator.py --list-avds     # 列出已安装 AVD 后退出
"""

import argparse
import html
import os
import re
import subprocess
import sys
import time
from pathlib import Path

# ---------------- 配置 ----------------
PACKAGE = "com.qingshu.securitycenter"
ACTIVITY = f"{PACKAGE}/.MainActivity"

SDK = Path(os.environ.get("ANDROID_HOME", r"D:\Android\Sdk"))
ADB = SDK / "platform-tools" / "adb.exe"
EMULATOR = SDK / "emulator" / "emulator.exe"

# 默认 AVD；可由 --avd 或环境变量覆盖
DEFAULT_AVD = os.environ.get("QSC_AVD", "Resizable_Experimental")

APK_REL = Path("app/build/outputs/apk/debug/app-debug.apk")

BOOT_TIMEOUT_SEC = 180   # 等待开机的总超时
BOOT_POLL_SEC = 3        # 开机状态轮询间隔
DEVICE_TIMEOUT_SEC = 90  # 等待 adb 识别设备的超时

ENV_ROOT = os.environ.get("QINGSHU_ANDROID_ROOT")


def log(msg):
    print(msg, flush=True)


def find_root():
    """向上查找含 qsc/udb/qup/scan 四目录的工作区根。"""
    if ENV_ROOT:
        return Path(ENV_ROOT)
    cur = Path(__file__).resolve()
    for parent in cur.parents:
        if all((parent / d).is_dir() for d in ("qsc", "udb", "qup", "scan")):
            return parent
    raise RuntimeError("找不到工作区根（需同时含 qsc/udb/qup/scan 四目录），请用 QINGSHU_ANDROID_ROOT 指定")


def run(cmd, *, capture=True, check=False, timeout=None):
    """统一 subprocess 调用；capture=False 时输出直接透传到终端。"""
    log(f"  $ {' '.join(str(c) for c in cmd)}")
    kwargs = dict(check=check, timeout=timeout)
    if capture:
        kwargs.update(stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                      encoding="utf-8", errors="replace")
    proc = subprocess.run(cmd, **kwargs)
    if capture and proc.stdout:
        log(proc.stdout.rstrip())
    if check and proc.returncode != 0:
        raise RuntimeError(f"命令失败（退出码 {proc.returncode}）: {' '.join(str(c) for c in cmd)}")
    return proc


def adb(args, serial=None, **kwargs):
    """调 adb；serial 给定则插入 -s。"""
    cmd = [str(ADB)]
    if serial:
        cmd += ["-s", serial]
    return run(cmd + args, **kwargs)


def adb_output(args, serial=None):
    """调 adb 并返回 stdout 字符串（不打印）。"""
    cmd = [str(ADB)]
    if serial:
        cmd += ["-s", serial]
    proc = subprocess.run(cmd + args, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          text=True, encoding="utf-8", errors="replace")
    return proc.stdout or ""


def list_devices():
    """返回处于 device 状态的序列号列表。"""
    out = adb_output(["devices"])
    devs = []
    for line in out.splitlines():
        parts = line.split()
        if len(parts) >= 2 and parts[1] == "device":
            devs.append(parts[0])
    return devs


def list_avds():
    proc = subprocess.run([str(EMULATOR), "-list-avds"], stdout=subprocess.PIPE,
                          stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
    return [ln.strip() for ln in (proc.stdout or "").splitlines() if ln.strip()]


def ensure_emulator(avd):
    """确保有可用设备；没有就启动 AVD 并等待开机。返回设备序列号。"""
    devices = list_devices()
    if devices:
        serial = devices[0]
        log(f"[设备] 已有在线设备：{serial}")
        # 已有设备也确认开机完成
    else:
        avds = list_avds()
        if avd not in avds:
            raise RuntimeError(f"AVD '{avd}' 不存在。已安装：{avds or '（无）'}")
        log(f"[模拟器] 启动 AVD：{avd}")
        # 后台启动模拟器（不阻塞脚本）
        subprocess.Popen([str(EMULATOR), "-avd", avd, "-no-snapshot-load"],
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        # 等待 adb 识别设备
        serial = None
        deadline = time.time() + DEVICE_TIMEOUT_SEC
        while time.time() < deadline:
            devs = list_devices()
            if devs:
                serial = devs[0]
                log(f"[模拟器] 设备已识别：{serial}")
                break
            time.sleep(BOOT_POLL_SEC)
        if not serial:
            raise RuntimeError(f"等待模拟器设备超时（{DEVICE_TIMEOUT_SEC}s）")

    # 等待开机完成
    deadline = time.time() + BOOT_TIMEOUT_SEC
    while time.time() < deadline:
        boot = adb_output(["shell", "getprop", "sys.boot_completed"], serial).strip()
        if boot == "1":
            log("[模拟器] 开机完成")
            return serial
        time.sleep(BOOT_POLL_SEC)
    raise RuntimeError(f"等待开机完成超时（{BOOT_TIMEOUT_SEC}s）")


def build_apk(qsc_root):
    """调用 gradlew assembleDebug 构建 APK。"""
    gradlew = qsc_root / "gradlew.bat"
    if not gradlew.exists():
        raise RuntimeError(f"找不到 {gradlew}")
    # 先 stop 释放 Gradle 锁
    run(["cmd", "/c", "gradlew.bat", "--stop"], cwd=str(qsc_root))
    run(["cmd", "/c", "gradlew.bat", "assembleDebug", "--console=plain"],
        cwd=str(qsc_root), check=True, capture=False)


def dump_screen(serial):
    """抓取当前界面文字（uiautomator dump），输出非空 text。"""
    remote = "/data/local/tmp/qsc_run_dump.xml"
    adb(["shell", f"uiautomator dump {remote}"], serial)
    xml = adb_output(["shell", f"cat {remote}"], serial)
    adb(["shell", f"rm -f {remote}"], serial)
    texts = []
    for t in re.findall(r'text="([^"]+)"', xml):
        t = html.unescape(t).strip()
        if t and t not in texts:
            texts.append(t)
    return texts


def main():
    ap = argparse.ArgumentParser(description="在模拟器上打开 qsc 应用")
    ap.add_argument("--build", action="store_true", help="先 gradlew assembleDebug 构建 APK")
    ap.add_argument("--no-install", action="store_true", help="跳过安装，仅启动已安装的应用")
    ap.add_argument("--avd", default=DEFAULT_AVD, help=f"AVD 名称（默认 {DEFAULT_AVD}）")
    ap.add_argument("--list-avds", action="store_true", help="列出已安装 AVD 后退出")
    args = ap.parse_args()

    if args.list_avds:
        log("已安装 AVD：")
        for a in list_avds():
            log(f"  - {a}")
        return

    # 前置检查
    for tool in (ADB, EMULATOR):
        if not tool.exists():
            raise RuntimeError(f"找不到工具：{tool}（请检查 ANDROID_HOME={SDK}）")

    root = find_root()
    qsc_root = root / "qsc"
    apk = qsc_root / APK_REL
    log(f"[路径] 工作区根：{root}")
    log(f"[路径] APK：{apk}")

    # 1. 确保模拟器就绪
    serial = ensure_emulator(args.avd)

    # 2. 构建（可选）
    if args.build:
        log("[构建] gradlew assembleDebug ...")
        build_apk(qsc_root)

    # 3. 安装
    if not args.no_install:
        if not apk.exists():
            raise RuntimeError(f"APK 不存在：{apk}（可加 --build 先构建）")
        log(f"[安装] {apk.name} ...")
        adb(["install", "-r", str(apk)], serial, check=True)

    # 4. 启动（先 force-stop 确保冷启动，避免 App 在后台时 am start 不切前台）
    log(f"[启动] {ACTIVITY}")
    adb(["shell", "am", "force-stop", PACKAGE], serial)
    adb(["shell", "am", "start", "-n", ACTIVITY], serial, check=True)

    # 5. 确认前台（轮询等待，兼容冷启动较慢的设备）
    log("[确认] 前台 Activity：")
    foreground = ""
    deadline = time.time() + 20
    while time.time() < deadline:
        dumpsys = adb_output(["shell", "dumpsys", "activity", "activities"], serial)
        for line in dumpsys.splitlines():
            if ("topResumedActivity" in line or "mResumedActivity" in line) and PACKAGE in line:
                foreground = line.strip()
                break
        if foreground:
            break
        time.sleep(1)
    if foreground:
        log("  " + foreground)
    else:
        log("  [警告] 未检测到应用处于前台，界面抓取可能不是本应用")

    # 6. 抓界面
    time.sleep(1)
    log("[界面] 当前屏幕文字：")
    for t in dump_screen(serial):
        log("  " + t)

    log("\n[完成] 应用已在模拟器上打开。")


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        log(f"\n[错误] {e}")
        sys.exit(1)
