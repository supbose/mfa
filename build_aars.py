#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
build_aars.py —— qingshu.work / Android 工作区 AAR 闭环构建脚本

职责：
  1. 对三个独立库工程（udb / qup / scan）分别执行发布构建，产出 AAR：
       udb  -> :publishDefaultKvAar（P19 拆 kv/sql 双版本后，默认 udb-release.aar
               由该任务从 udb-kv-release.aar 复制生成；它已 dependsOn :assembleKvRelease）
       qup / scan -> :assembleRelease
  2. 将产物复制到宿主 qsc 的 app/libs/（覆盖），文件名按 qsc 的 build.gradle 引用约定映射：
       udb  -> udb-release.aar            （同名）
       qup  -> qup-release.aar            （同名）
       scan -> 源 qingshu-scan-release.aar 复制到 scan-release.aar（改名，见 qsc:332 注释）
  3. md5 校验：
       - 复制前后逐字节 md5 一致（保证复制完整性）；
       - 维护 qsc/app/libs/MD5SUMS.md5 清单，可供 --check 仅校验、不重新打包。

设计约定（来自《构建版本对齐约定》与项目记忆）：
  - udb / qup 必须 JDK21 编译（Kotlin toolchain 21），脚本自动探测本地 JDK21；
  - 工作区统一 Gradle 8.13，用各库自带 gradlew.bat；
  - 打包前调用 --stop 释放 Gradle 锁（journal 锁冲突）。

放置位置：
  - 本脚本可放在「工作区根」（D:\\WorkspaceProject\\cnb\\qingshu.work\\Android\\）或「qsc 工程内」
    （如 qsc/build_aars.py）。默认通过「向上查找同时含 qsc/udb/qup/scan 四目录的祖先目录」
    自动定位工作区根，因此放在哪里都能正确找到 qsc/app/libs。
  - 也可用环境变量 QINGSHU_ANDROID_ROOT 显式指定工作区根，优先级最高。

用法：
  python3 build_aars.py                 # 打包三库 + 覆盖 + 更新 md5 清单
  python3 build_aars.py --lib udb,qup  # 只打包指定库
  python3 build_aars.py --no-build     # 跳过 gradle 打包，直接用现有 build/outputs/aar 下产物覆盖 + 校验
  python3 build_aars.py --check        # 仅校验 qsc/app/libs 现有 AAR 与 MD5SUMS.md5 是否一致
  python3 build_aars.py --daemon       # 允许 Gradle 使用守护进程（默认 --no-daemon 避免锁冲突）

退出码：0 全部成功；1 有库打包失败或 md5 校验不通过；2 用法/环境错误。
"""

import argparse
import hashlib
import os
import subprocess
import sys
from pathlib import Path

# ----------------------------------------------------------------------------
# 路径推导
# ----------------------------------------------------------------------------
# 脚本可放在工作区根，也可放在 qsc 工程内（如 qsc/build_aars.py）。
# 默认通过「向上查找同时含 qsc/udb/qup/scan 四目录的祖先」自动定位工作区根；
# 也可用环境变量 QINGSHU_ANDROID_ROOT 直接指定工作区根。
def _find_workspace_root(start: Path) -> Path | None:
    """从 start 向上至多 6 层，返回同时包含 qsc/udb/qup/scan 四目录的祖先目录。"""
    cur = start.resolve()
    for _ in range(6):
        if all((cur / name).is_dir() for name in ("qsc", "udb", "qup", "scan")):
            return cur
        parent = cur.parent
        if parent == cur:
            break
        cur = parent
    return None


ENV_ROOT = os.environ.get("QINGSHU_ANDROID_ROOT")
if ENV_ROOT:
    ROOT = Path(ENV_ROOT).resolve()
else:
    ROOT = _find_workspace_root(Path(__file__).resolve().parent) or Path(__file__).resolve().parent
QSC_LIBS = ROOT / "qsc" / "app" / "libs"
MD5_FILE = QSC_LIBS / "MD5SUMS.md5"

# ----------------------------------------------------------------------------
# 库配置：源产物文件名（精确匹配，避免选中旧的 scan-release.aar 残留）、目标文件名、是否需 JDK21
# ----------------------------------------------------------------------------
LIBS = [
    {
        "key": "udb",
        "root": ROOT / "udb",
        # P19 起 udb 有 kv/sql 双 flavor：udb-release.aar 由 publishDefaultKvAar
        # 从 udb-kv-release.aar 复制产出，:assembleRelease 只产出两个带 flavor 名的 AAR。
        "task": ":publishDefaultKvAar",
        "jdk21": True,
        "src_name": "udb-release.aar",
        "dest": "udb-release.aar",
    },
    {
        "key": "qup",
        "root": ROOT / "qup",
        "task": ":assembleRelease",
        "jdk21": True,
        "src_name": "qup-release.aar",
        "dest": "qup-release.aar",
    },
    {
        "key": "scan",
        "root": ROOT / "scan",
        "task": ":assembleRelease",
        "jdk21": True,
        "src_name": "qingshu-scan-release.aar",
        "dest": "scan-release.aar",
    },
]

# JDK21 自动探测候选根（递归向下最多 4 层查找 bin/java.exe）
JDK_CANDIDATE_ROOTS = [
    r"C:\Users\Administrator\.jdks",
    r"C:\Program Files\Java",
    r"C:\Program Files\Eclipse Adoptium",
    r"C:\Android",
]
GIT_USR_BIN_CANDIDATES = [
    r"C:\Program Files\Git\usr\bin",
    r"C:\Users\Administrator\.workbuddy\binaries\PortableGit\versions\1.2.0\bin",
]


# ----------------------------------------------------------------------------
# 工具函数
# ----------------------------------------------------------------------------
def log(msg: str) -> None:
    print(msg, flush=True)


def md5_of(path: Path) -> str:
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def detect_jdk21() -> Path | None:
    """递归探测本地 JDK21：返回第一个含 bin/java.exe 且版本为 21.x 的目录。"""
    best = None
    for base in JDK_CANDIDATE_ROOTS:
        base_p = Path(base)
        if not base_p.exists():
            continue
        for java in sorted(base_p.glob("**/bin/java.exe")):
            java_dir = java.parent.parent
            try:
                out = subprocess.run(
                    [str(java), "-version"],
                    capture_output=True, text=True, timeout=30,
                ).stderr
            except Exception:
                continue
            # 形如 "openjdk version \"21.0.12.1\" 2026-08-18 LTS"
            if '"21.' in out or "version \"21" in out:
                # 优先选最浅 / 名称含 21 的；这里取第一个命中即可
                if best is None:
                    best = java_dir
    return best


def build_env(jdk_home: Path | None) -> dict:
    """构造传给 gradlew 的环境变量：追加 JDK bin 到 PATH，设 JAVA_HOME。"""
    env = os.environ.copy()
    extra_paths = []
    if jdk_home is not None:
        extra_paths.append(str(jdk_home / "bin"))
    for g in GIT_USR_BIN_CANDIDATES:
        if Path(g).exists():
            extra_paths.append(g)
    if extra_paths:
        env["PATH"] = ";".join(extra_paths) + ";" + env.get("PATH", "")
    if jdk_home is not None:
        env["JAVA_HOME"] = str(jdk_home)
    return env


def run_gradle(lib: dict, jdk_home: Path | None, use_daemon: bool) -> bool:
    """执行某库的发布构建任务（见 LIBS[*].task）。成功返回 True。"""
    root = lib["root"]
    gradlew = root / "gradlew.bat"
    if not gradlew.exists():
        log(f"  [ERROR] 找不到 {gradlew}")
        return False

    # 释放 Gradle 锁（journal 锁冲突防护）
    stop = ["cmd", "/c", "gradlew.bat", "--stop"]
    try:
        subprocess.run(stop, cwd=str(root), env=build_env(jdk_home),
                       capture_output=True, text=True, timeout=120)
    except Exception as e:
        log(f"  [WARN] --stop 失败（可忽略）：{e}")

    cmd = ["cmd", "/c", "gradlew.bat", lib["task"], "--console=plain"]
    if not use_daemon:
        cmd.append("--no-daemon")
    if jdk_home is not None:
        cmd.append(f"-Dorg.gradle.java.home={jdk_home.as_posix()}")

    log(f"  [BUILD] {' '.join(cmd)}")
    log(f"          cwd={root}")
    try:
        proc = subprocess.run(
            cmd, cwd=str(root), env=build_env(jdk_home),
            timeout=1800,  # 单库最长 30 分钟
        )
    except subprocess.TimeoutExpired:
        log(f"  [ERROR] {lib['key']} 打包超时（>30min）")
        return False
    except Exception as e:
        log(f"  [ERROR] {lib['key']} 打包异常：{e}")
        return False
    if proc.returncode != 0:
        log(f"  [ERROR] {lib['key']} gradle 返回非零：{proc.returncode}")
        return False
    return True


def locate_source(lib: dict) -> Path | None:
    """在库工程下递归查找精确命名的源 AAR。"""
    # 优先精确匹配 src_name；scan 目录另有旧 scan-release.aar 残留，必须按全名排除
    matches = sorted(lib["root"].glob(f"**/build/outputs/aar/{lib['src_name']}"),
                     key=lambda p: p.stat().st_mtime, reverse=True)
    if not matches:
        return None
    return matches[0]


def copy_and_verify(src: Path, dst: Path) -> bool:
    import shutil
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(src, dst)
    s_md5, d_md5 = md5_of(src), md5_of(dst)
    if s_md5 != d_md5:
        log(f"  [ERROR] 复制后 md5 不一致！src={s_md5} dst={d_md5}")
        return False
    log(f"  [OK] 复制 {src.name} -> {dst.name}  (md5 {d_md5})")
    return True


# ----------------------------------------------------------------------------
# MD5SUMS.md5 清单维护
# ----------------------------------------------------------------------------
def load_md5sums() -> dict:
    d = {}
    if MD5_FILE.exists():
        for line in MD5_FILE.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if not line:
                continue
            # 格式：<hash>  <filename> 或  <hash> *<filename>
            parts = line.split(None, 1)
            if len(parts) == 2:
                h = parts[0].strip().lower()
                name = parts[1].strip().lstrip("*")
                d[name] = h
    return d


def save_md5sums(d: dict) -> None:
    QSC_LIBS.mkdir(parents=True, exist_ok=True)
    lines = [f"{h}  {name}" for name, h in sorted(d.items())]
    MD5_FILE.write_text("\n".join(lines) + "\n", encoding="utf-8")


# ----------------------------------------------------------------------------
# 主流程
# ----------------------------------------------------------------------------
def do_build(keys: list[str], jdk_home: Path | None, build: bool, use_daemon: bool) -> int:
    failures = 0
    md5sums = load_md5sums()
    for lib in LIBS:
        if lib["key"] not in keys:
            continue
        log(f"\n=== [{lib['key']}] 目标 {lib['dest']} ===")
        if build:
            ok = run_gradle(lib, jdk_home, use_daemon)
            if not ok:
                failures += 1
                continue
        src = locate_source(lib)
        if src is None:
            log(f"  [ERROR] 找不到源 AAR：{lib['root']}/**/build/outputs/aar/{lib['src_name']}")
            failures += 1
            continue
        log(f"  [SRC] {src}  ({src.stat().st_size} bytes)")
        dst = QSC_LIBS / lib["dest"]
        if not copy_and_verify(src, dst):
            failures += 1
            continue
        md5sums[lib["dest"]] = md5_of(dst)

    save_md5sums(md5sums)
    log(f"\nmd5 清单已更新：{MD5_FILE}")
    return failures


def do_check() -> int:
    if not MD5_FILE.exists():
        log(f"[ERROR] 找不到清单 {MD5_FILE}，请先执行一次构建生成")
        return 2
    md5sums = load_md5sums()
    log(f"校验 {MD5_FILE} 中的 {len(md5sums)} 项：")
    bad = 0
    for name, expected in sorted(md5sums.items()):
        p = QSC_LIBS / name
        if not p.exists():
            log(f"  [FAIL] {name} 不存在")
            bad += 1
            continue
        actual = md5_of(p)
        status = "OK  " if actual == expected else "FAIL"
        if actual != expected:
            bad += 1
        log(f"  [{status}] {name}  expect={expected}  actual={actual}")
    if bad:
        log(f"\n校验未通过：{bad} 项异常")
        return 1
    log("\n全部一致，md5 校验通过 ✅")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="qingshu Android AAR 闭环构建 + md5 校验")
    ap.add_argument("--lib", default="udb,qup,scan",
                    help="逗号分隔要处理的库（udb/qup/scan），默认全部")
    ap.add_argument("--no-build", action="store_true",
                    help="跳过 gradle 打包，直接用现有 build/outputs/aar 下产物覆盖 + 校验")
    ap.add_argument("--check", action="store_true",
                    help="仅校验 qsc/app/libs 现有 AAR 与 MD5SUMS.md5 是否一致，不打包")
    ap.add_argument("--daemon", action="store_true",
                    help="允许 Gradle 使用守护进程（默认 --no-daemon）")
    ap.add_argument("--jdk21", default=None,
                    help="强制指定 JDK21 路径（否则自动探测）")
    args = ap.parse_args()

    keys = [k.strip() for k in args.lib.split(",") if k.strip()]
    unknown = [k for k in keys if k not in {l["key"] for l in LIBS}]
    if unknown:
        log(f"[ERROR] 未知库：{unknown}（可选：udb/qup/scan）")
        return 2

    if args.check:
        return do_check()

    jdk_home = None
    if args.jdk21:
        jdk_home = Path(args.jdk21)
        if not (jdk_home / "bin" / "java.exe").exists():
            log(f"[ERROR] 指定 JDK21 无效：{jdk_home}")
            return 2
    else:
        jdk_home = detect_jdk21()
        if jdk_home is None:
            log("[WARN] 未探测到本地 JDK21，将用默认 JAVA_HOME 运行 gradle（udb/qup 可能触发 toolchain 自动下载）")
        else:
            log(f"[INFO] 探测到 JDK21：{jdk_home}")

    log(f"工作区根：{ROOT}")
    log(f"qsc libs：{QSC_LIBS}")
    log(f"处理库：{keys}   打包={'否(--no-build)' if args.no_build else '是'}")

    failures = do_build(keys, jdk_home, build=not args.no_build, use_daemon=args.daemon)
    if failures:
        log(f"\n完成，但有 {failures} 个库处理失败 ❌")
        return 1
    log("\n全部完成 ✅")
    return 0


if __name__ == "__main__":
    sys.exit(main())
