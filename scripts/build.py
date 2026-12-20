#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
qsc 发布打包助手（一体式）：自动升版本 -> 同步 -> 构建 -> 生成 version.json

默认行为（不带任何参数）即「一体」流程：
  1. 读取 gradle.properties 的 QSC_VERSION_NAME，自动 +1（patch 进位，1.0.5 -> 1.0.6）；
  2. 同步：写回 gradle.properties，并把同目录 release_config.json 的 version_name 一并更新；
  3. 构建 release APK（gradlew :app:assembleRelease，已签名则产出可安装包）；
  4. 计算 APK 的 fileSha256 / fileSize，按 qup VersionInfo 约定写出 version.json。

可选参数（均可省略，省略即走默认一体流程）：
  --no-bump          不自动升版本，沿用 gradle.properties 当前版本
  --version-name X   显式指定版本（写入 gradle.properties，不自动 +1）
  --bump-part p      升版粒度：patch（默认，+1 末位）或 minor（+1 中间位并清零末位）
  --no-sync          不回写 gradle.properties / release_config.json
  --no-build         跳过 gradle 构建，使用已有 APK（仅重新生成 version.json）
  --apk PATH         指定 APK 路径（绝对或相对 qsc 根）
  --out PATH         指定输出 version.json 路径
  --download-url U   覆盖下载地址（支持 {versionName} 占位符）
  --changelog "..."  覆盖更新日志（\\n 换行）
  --force            置 isForceUpdate=true
  --auto-update      置 autoUpdate=true

versionCode 始终由 versionName 派生（规则与宿主 build.gradle 一致：
major*10000 + minor*100 + patch），保证 APK 实际版本号与 version.json 始终同步。

运行方式（纯 Python，无需 PowerShell 包装层）：
  cd <qsc 仓库根目录>
  python scripts/package_release.py            # 一体流程：升版 + 同步 + 构建 + 生成
  python scripts/package_release.py --no-build # 仅用已有 APK 重新生成 version.json
  python scripts/package_release.py --help     # 查看全部参数
"""
import argparse
import hashlib
import json
import os
import subprocess
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_ROOT = os.path.dirname(SCRIPT_DIR)  # qsc/
GRADLE_PROPS = os.path.join(PROJECT_ROOT, "gradle.properties")
CONFIG_PATH = os.path.join(SCRIPT_DIR, "release_config.json")


def log(msg: str) -> None:
    print(f"[package_release] {msg}")


def derive_version_code(version_name: str) -> int:
    parts = version_name.split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        raise SystemExit(f"[ERROR] versionName 必须是 major.minor.patch 三段整数，当前：{version_name}")
    nums = [int(p) for p in parts]
    if nums[1] >= 100 or nums[2] >= 100:
        raise SystemExit(f"[ERROR] minor / patch 必须小于 100，当前：{version_name}")
    return nums[0] * 10000 + nums[1] * 100 + nums[2]


def bump_version(version_name: str, part: str) -> str:
    parts = version_name.split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        raise SystemExit(f"[ERROR] 无法升版，versionName 必须是 major.minor.patch，当前：{version_name}")
    nums = [int(p) for p in parts]
    if part == "minor":
        nums[1] += 1
        nums[2] = 0
        if nums[1] >= 100:
            nums[0] += 1
            nums[1] = 0
    else:  # patch
        nums[2] += 1
        if nums[2] >= 100:
            nums[1] += 1
            nums[2] = 0
            if nums[1] >= 100:
                nums[0] += 1
                nums[1] = 0
    return f"{nums[0]}.{nums[1]}.{nums[2]}"


def read_prop(path: str, key: str):
    if not os.path.exists(path):
        return None
    with open(path, "r", encoding="utf-8") as f:
        for line in f:
            s = line.strip()
            if s.startswith("#") or "=" not in s:
                continue
            k, _, v = s.partition("=")
            if k.strip() == key:
                return v.strip()
    return None


def write_prop(path: str, key: str, value: str) -> None:
    lines = []
    if os.path.exists(path):
        with open(path, "r", encoding="utf-8") as f:
            lines = f.readlines()
    out, found = [], False
    for line in lines:
        s = line.strip()
        if s.startswith("#"):
            out.append(line.rstrip("\n"))
            continue
        if "=" in s:
            k, _, _ = s.partition("=")
            if k.strip() == key:
                out.append(f"{key}={value}")
                found = True
                continue
        out.append(line.rstrip("\n"))
    if not found:
        out.append(f"{key}={value}")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")


def load_config() -> dict:
    if not os.path.exists(CONFIG_PATH):
        raise SystemExit(f"[ERROR] 缺少配置文件：{CONFIG_PATH}")
    with open(CONFIG_PATH, "r", encoding="utf-8") as f:
        return json.load(f)


def save_config(cfg: dict) -> None:
    with open(CONFIG_PATH, "w", encoding="utf-8") as f:
        json.dump(cfg, f, ensure_ascii=False, indent=2)
        f.write("\n")


def sha256_of(path: str) -> str:
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def build_apk() -> None:
    if os.name == "nt":
        # Windows 上 CreateProcess 不能直接启动 .bat，须经 cmd /c
        cmd = ["cmd", "/c", "gradlew.bat", ":app:assembleRelease", "--no-daemon"]
    else:
        cmd = ["./gradlew", ":app:assembleRelease", "--no-daemon"]
    log(f"构建 release APK: {' '.join(cmd)}  (cwd={PROJECT_ROOT})")
    subprocess.run(cmd, cwd=PROJECT_ROOT, check=True)


def main() -> None:
    cfg = load_config()
    p = argparse.ArgumentParser(description="qsc 发布打包：升版 + 同步 + 构建 + 生成 version.json")
    p.add_argument("--no-bump", action="store_true", help="不自动升版，沿用当前版本")
    p.add_argument("--version-name", help="显式指定版本（写入 gradle.properties，不自动+1）")
    p.add_argument("--bump-part", choices=["patch", "minor"], default="patch", help="升版粒度（默认 patch）")
    p.add_argument("--no-sync", action="store_true", help="不回写 gradle.properties / release_config.json")
    p.add_argument("--no-build", action="store_true", help="跳过 gradle 构建，使用已有 APK")
    p.add_argument("--apk")
    p.add_argument("--out")
    p.add_argument("--download-url")
    p.add_argument("--changelog")
    p.add_argument("--force", action="store_true")
    p.add_argument("--auto-update", action="store_true")
    args = p.parse_args()

    # ---- 1. 决定版本 ----
    current = read_prop(GRADLE_PROPS, "QSC_VERSION_NAME")
    if not current:
        raise SystemExit(f"[ERROR] gradle.properties 缺少 QSC_VERSION_NAME")
    if args.version_name:
        new_version = args.version_name
        log(f"使用显式版本：{new_version}（不做自动+1）")
    elif args.no_bump:
        new_version = current
        log(f"沿用当前版本：{new_version}（--no-bump）")
    else:
        new_version = bump_version(current, args.bump_part)
        log(f"自动升版：{current} -> {new_version}")

    # ---- 2. 构建（先构建，成功后再回写版本号，避免失败污染版本） ----
    if args.no_build:
        log("跳过构建（--no-build）")
    else:
        build_apk()

    # ---- 3. 同步版本号（仅构建成功才执行） ----
    if args.no_sync:
        log("跳过同步（--no-sync）")
    else:
        write_prop(GRADLE_PROPS, "QSC_VERSION_NAME", new_version)
        log(f"已同步 gradle.properties QSC_VERSION_NAME={new_version}")
        cfg["version_name"] = new_version
        save_config(cfg)
        log(f"已同步 release_config.json version_name={new_version}")

    # ---- 4. 生成 version.json ----
    version_code = derive_version_code(new_version)
    download_url = args.download_url or cfg.get("download_url", "")
    if download_url:
        download_url = download_url.replace("{versionName}", new_version)
    changelog = args.changelog if args.changelog is not None else cfg.get("changelog", "")
    is_force = args.force or bool(cfg.get("is_force_update", False))
    auto_update = args.auto_update or bool(cfg.get("auto_update", True))

    apk_path = os.path.join(PROJECT_ROOT, (args.apk or cfg.get("apk_path", "app/build/outputs/apk/release/app-release.apk")))
    out_path = os.path.join(PROJECT_ROOT, (args.out or cfg.get("output_path", "app/build/outputs/apk/release/version.json")))

    if not os.path.exists(apk_path):
        raise SystemExit(
            f"[ERROR] 找不到 APK：{apk_path}\n"
            f"请先构建（去掉 --no-build）或检查 release_config.json 的 apk_path。"
        )

    file_sha256 = sha256_of(apk_path)
    file_size = os.path.getsize(apk_path)

    payload = {
        "versionCode": int(version_code),
        "versionName": new_version,
        "downloadUrl": download_url,
        "changelog": changelog,
        "isForceUpdate": bool(is_force),
        "fileSha256": file_sha256,
        "fileSize": int(file_size),
        "autoUpdate": bool(auto_update),
    }

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)
        f.write("\n")

    log(f"已生成 {out_path}")
    log(f"  versionCode = {version_code}   versionName = {new_version}")
    log(f"  downloadUrl = {download_url}")
    log(f"  fileSize    = {file_size} bytes")
    log(f"  fileSha256  = {file_sha256}")
    log(f"  isForceUpdate = {is_force}   autoUpdate = {auto_update}")


if __name__ == "__main__":
    main()
