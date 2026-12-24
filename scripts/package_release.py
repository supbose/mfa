#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
qsc 发布打包助手（一体式）：自动升版本 -> 同步 -> 构建 -> 生成 version.json

默认行为（不带任何参数）即「一体」流程：
  1. 读取 gradle.properties 的 QSC_VERSION_NAME，自动 +1（patch 进位，1.0.5 -> 1.0.6）；
  2. 同步：写回 gradle.properties，并把同目录 release_config.json 的 version_name 一并更新；
  3. 构建 release APK（gradlew :app:assembleRelease，已签名则产出可安装包）；
  4. 计算 APK 的 fileSha256 / fileSize，并把产物 APK 重命名为 app-{versionName}.apk（与 downloadUrl 对应），按 qup VersionInfo 约定写出 version.json。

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

version.json 的两个策略字段可在密钥仓库 key.yml 裸名配置（脚本直读环境变量，
优先级：命令行 --force/--auto-update > key.yml > release_config.json）：
  QSC_IS_FORCE_UPDATE   true/false -> isForceUpdate（这个版本是否强制升级）
  QSC_AUTO_UPDATE       true/false -> autoUpdate（自动检查时弹框还是 toast）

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
import re
import subprocess
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
PROJECT_ROOT = os.path.dirname(SCRIPT_DIR)  # qsc/
GRADLE_PROPS = os.path.join(PROJECT_ROOT, "gradle.properties")
CONFIG_PATH = os.path.join(SCRIPT_DIR, "release_config.json")


def log(msg: str) -> None:
    print(f"[package_release] {msg}")


def env_bool(name: str, default: bool) -> bool:
    """读裸环境变量并按布尔解析；未设置/空串回退 default，非法值直接报错。

    key.yml 由 CI imports 注入为环境变量；YAML 的 true/false 注入后是字符串，
    这里统一接受 true/false/1/0/yes/no/on/off（大小写不敏感）。非法值快速失败，
    避免把「强制升级」这类开关误判成默认 false 而静默发布。
    """
    raw = os.environ.get(name)
    if raw is None or not str(raw).strip():
        return default
    val = str(raw).strip().lower()
    if val in ("true", "1", "yes", "on"):
        return True
    if val in ("false", "0", "no", "off"):
        return False
    raise SystemExit(f"[ERROR] 环境变量 {name} 必须是 true/false，当前：{raw!r}")


def derive_version_code(version_name: str) -> int:
    parts = version_name.split(".")
    if len(parts) != 3 or not all(p.isdigit() for p in parts):
        raise SystemExit(f"[ERROR] versionName 必须是 major.minor.patch 三段整数，当前：{version_name}")
    nums = [int(p) for p in parts]
    if nums[1] >= 100 or nums[2] >= 100:
        raise SystemExit(f"[ERROR] minor / patch 必须小于 100，当前：{version_name}")
    return nums[0] * 10000 + nums[1] * 100 + nums[2]


def rewrite_alt_download_urls(raw: str) -> str:
    """把备用下载源列表里「指向 apk 文件」的地址转成以 / 结尾的基地址。

    为什么不做成 app-{version}.apk（上一版做法，已废弃）：
    QSC_ALT_DOWNLOAD_URLS 是**编译进 APK** 的 BuildConfig，不是运行时从服务器读。
    若写死版本号，v1.7.37 包里的 ALT 永远指向 app-1.7.37.apk，用户从 1.7.37 升级到
    1.7.38 时长按切备用源 → 下载到的还是 1.7.37 同版本，原地踏步。
    正确做法：ALT 只提供**基地址**，文件名交给运行时 version.json 的 downloadUrl
    （AltDownloadSource.normalize 对以 / 结尾的基地址会拼 downloadUrl 文件名）。

    背景：QSC_ALT_DOWNLOAD_URLS 是逗号分隔的多地址列表（可选 [] 包裹），每项两种形态
    （与 app/build.gradle.kts 的 altDownloadUrls、ui/update/AltDownloadSource.kt 对齐）：
      - 完整文件 URL（含 :// 且剥掉 ?query/#fragment 后不以 / 结尾）→ 运行期原样使用；
      - 基地址（裸域名，或含 :// 且以 / 结尾）→ 运行期拼 version.json 的文件名。
    发版时把形态①里 .apk 结尾的项去掉文件名、补尾 /，转成形态②；形态②（已以 / 结尾）
    与无后缀网盘直链（文件名在 Content-Disposition，URL 上无后缀）原样保留。

    ⚠️ 判断 .apk 结尾前必须先剥 ?query 与 #fragment（如 app-qsc.apk# 的空 fragment），
    顺序与 AltDownloadSource.fileNameOf 一致。转基地址时 query/fragment 一并丢弃：
    拼上新文件名后旧签名参数失效，留着反而污染 URL。
    """
    text = (raw or "").strip()
    if not text:
        return ""
    # 与 build.gradle.kts 的 removeSurrounding("[", "]") 对齐
    body = text[1:-1] if text.startswith("[") and text.endswith("]") else text
    items = [s.strip() for s in body.split(",") if s.strip()]
    if not items:
        return ""

    out = []
    for item in items:
        # 剥 ?query / #fragment 得到纯路径，顺序与 AltDownloadSource.fileNameOf 一致
        path = item.split("?", 1)[0].split("#", 1)[0]
        last_slash = path.rfind("/")
        filename = path[last_slash + 1:] if last_slash >= 0 else path
        # 只有 .apk 结尾的文件 URL 才转基地址；基地址（以 / 结尾→filename 空）、
        # 无后缀直链（如 .../66478534）、裸域名（无 /）都不动。
        if filename.lower().endswith(".apk") and last_slash >= 0:
            new_item = path[:last_slash + 1]  # 去文件名，保留尾 /，丢 query/fragment
            log(f"  备用下载源转基地址: {item} -> {new_item}")
            out.append(new_item)
        else:
            out.append(item)
    return "[" + ",".join(out) + "]"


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


# CHANGELOG.md 条目里的提交链接前缀：- [2a7bb65](/-/commit/全hash) 主题 (文件清单)
_CHANGELOG_BULLET_LINK = re.compile(r"^\s*[-*]\s+\[?([0-9a-f]{7,40})\]?\([^)]*\)\s+(.*)$")
# 末尾文件清单：(scripts/package_release.py, app/libs/x.aar) 等，仅 ASCII 路径字符，
# 避免误剥主题里含中文的括号补充说明
_CHANGELOG_FILELIST = re.compile(r"\s+\([A-Za-z0-9_.,/\- ]+\)$")
# Conventional-Commits 风格的 scope 前缀：新增(release): xxx -> 新增: xxx
# （scope 是开发者视角，对终端用户是噪音；type 保留以区分变更性质）
_CHANGELOG_SCOPE = re.compile(r"^([\w\u4e00-\u9fff]{1,12})\(([^)]{1,40})\):\s+")
# 单版本条目行数上限：超出截断，避免设备升级弹窗展示过长
_CHANGELOG_MAX_LINES = 10


def extract_changelog(version_name: str, changelog_path: str = None):
    """从 CHANGELOG.md 提取指定版本的变更记录，自动补齐 version.json 的 changelog 字段。

    - 兼容 Keep-a-Changelog 风格标题 `## [x.y.z] - 日期`（也容忍无方括号 / v 前缀）；
    - 条目缺失或无内容返回 None（调用方自行回退），文件不存在 / 解析异常同样返回
      None —— 任何情况下都不抛异常，保证构建流程不中断；
    - 输出纯文本多行：每行一条主题（不带列表符号，端上 UpdateDrawer 渲染时自带
      「•」圆点），剥离提交链接前缀、末尾文件清单与 scope 前缀；
      超过 10 条截断并标注总项数；
    - 幂等：每次全量重提取，写 version.json 时整体替换 changelog 字段，
      重复构建不会追加或残留旧内容。
    """
    path = changelog_path or os.path.join(PROJECT_ROOT, "CHANGELOG.md")
    try:
        if not os.path.exists(path):
            log(f"[WARN] 未找到 {path}，changelog 走回退来源")
            return None
        header = re.compile(
            r"^\s*##+\s*\[?\s*v?" + re.escape(version_name.strip()) + r"\s*\]?(?=\s|$)"
        )
        entry_lines, in_entry = [], False
        with open(path, "r", encoding="utf-8-sig") as f:  # utf-8-sig：容忍生成工具输出 BOM
            for line in f:
                if header.match(line):
                    in_entry = True
                    continue
                if in_entry:
                    if re.match(r"^\s*##(?!#)", line):  # 下一个版本条目（##）开始；### 是条目内小节标题
                        break
                    entry_lines.append(line.rstrip("\n"))
        if not in_entry:
            log(f"[WARN] CHANGELOG.md 中没有版本 {version_name} 的条目，changelog 走回退来源")
            return None

        out = []
        for raw in entry_lines:
            s = raw.strip()
            if not s or s.startswith("###") or s.startswith("##"):
                continue  # 空行与「### 分类」小节标题不进 changelog
            m = _CHANGELOG_BULLET_LINK.match(s)
            if m:
                s = m.group(2).strip()
                while True:  # 剥离末尾文件清单（可能不止一段括号说明）
                    s2 = _CHANGELOG_FILELIST.sub("", s)
                    if s2 == s:
                        break
                    s = s2.strip()
            s = _CHANGELOG_SCOPE.sub(r"\1: ", s)  # 新增(release): xxx -> 新增: xxx
            # 生成器噪音定向折叠：合并提交条目形如「合并来自: 合并来自 feat/...」→「合并来自 feat/...」
            if s.startswith("合并来自:"):
                s = s[len("合并来自:"):].strip()
            # 不带 "- " 前缀：UpdateDrawer 渲染时每行已自带「•」圆点，避免出现「• -」双重标记
            out.append(s)
        if not out:
            log(f"[WARN] 版本 {version_name} 的 CHANGELOG 条目为空，changelog 走回退来源")
            return None
        if len(out) > _CHANGELOG_MAX_LINES:
            total = len(out)
            out = out[:_CHANGELOG_MAX_LINES]
            out.append(f"…等共 {total} 项更新")
        return "\n".join(out)
    except Exception as e:  # noqa: BLE001 —— 兜底：changelog 属锦上添花，绝不中断构建
        log(f"[WARN] 提取 changelog 异常（{e}），changelog 走回退来源")
        return None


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
    # 生产 API 地址注入：gradle.properties 里的默认值是内网 http（本地联调用），
    # 发版应显式提供生产地址 —— 由密钥仓库以环境变量 QSC_BASE_URL 提供，
    # 避免把生产域名硬编码进脚本或仓库。
    # 协议不再强制：http 地址也能打 release 包（默认 QSC_REQUIRE_HTTPS=false）。
    prod_url = os.environ.get("QSC_BASE_URL", "").strip()
    if prod_url:
        cmd.append(f"-PQSC_BASE_URL={prod_url}")
        log(f"注入生产 API 地址: {prod_url}")
    else:
        log("[WARN] 未设置环境变量 QSC_BASE_URL：将使用 gradle.properties 的默认值，"
            "建议显式注入生产地址")
    # 严格模式（可选）：置 true 时 release 构建会拒绝非 https 地址并禁止明文流量。
    require_https = os.environ.get("QSC_REQUIRE_HTTPS", "").strip().lower()
    if require_https in ("true", "1", "yes"):
        cmd.append("-PQSC_REQUIRE_HTTPS=true")
        log("已开启 QSC_REQUIRE_HTTPS：release 强制 https 并禁止明文")
    # 隐藏功能开关（可选）：「关于」长按 10 秒进应用配置查看页，默认关闭。
    # 由密钥仓库 key.yml 注入环境变量 QSC_ENABLE_CONFIG_VIEWER=true 开启。
    enable_config_viewer = os.environ.get("QSC_ENABLE_CONFIG_VIEWER", "").strip().lower()
    if enable_config_viewer in ("true", "1", "yes"):
        cmd.append("-PQSC_ENABLE_CONFIG_VIEWER=true")
        log("已开启 QSC_ENABLE_CONFIG_VIEWER：「关于」长按隐藏配置入口生效")
    else:
        log("QSC_ENABLE_CONFIG_VIEWER 未开启：隐藏配置入口保持关闭（默认）")
    # 升级容灾 / 官网下载页地址 / 强制更新开关（可选）：同样支持密钥仓库 key.yml 以
    # 同名环境变量注入覆盖，脚本统一转发为 -P；未设置的项沿用 gradle.properties 默认值。
    # URL 合法性由 app/build.gradle.kts 的构建期护栏统一校验（坏地址直接构建失败）。
    # QSC_UPDATE_ENABLE_FORCE 与 QSC_ALLOW_SCREENSHOT 为布尔项（true/false），
    # 由 gradle 侧 boolProp 校验取值；后者放行后令牌页可被截屏/录屏，生产包慎用。
    # QSC_MIN_SPLASH_DURATION_MS 为整数毫秒项（建议 key.yml 写成带引号字符串），
    # 由 gradle 侧 intProp 解析并硬锁 >= 2000。
    for prop_name in (
        "QSC_UPDATE_SERVER_URLS",
        "QSC_UPDATE_SERVER_URL_FALLBACK",
        "QSC_OFFICIAL_SITE_URL",
        "QSC_OFFICIAL_SITE_URL_FALLBACK",
        "QSC_CDN_BASE_URL",
        "QSC_CDN_BASE_URL_FALLBACK",
        "QSC_UPDATE_ENABLE_FORCE",
        "QSC_ALLOW_SCREENSHOT",
        "QSC_ALT_DOWNLOAD_URLS",
        "QSC_MIN_SPLASH_DURATION_MS",
    ):
        val = os.environ.get(prop_name, "").strip()
        if val:
            if prop_name == "QSC_ALT_DOWNLOAD_URLS":
                # 多地址列表里指向 .apk 的项转成以 / 结尾的基地址：ALT 编译进 APK，
                # 写死版本号会导致升级时下载同版本；文件名交给运行时 version.json 的
                # downloadUrl（AltDownloadSource.normalize 拼基地址 + 文件名）。
                val = rewrite_alt_download_urls(val)
            cmd.append(f"-P{prop_name}={val}")
            log(f"注入 {prop_name}: {val}")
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
    p.add_argument("--changelog",
                   help="覆盖更新日志（\\n 换行）；缺省时自动从 CHANGELOG.md 提取当前版本条目，"
                        "提取不到再回退 release_config.json 的 changelog，最终为空也不中断构建")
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

    # ---- 2. 同步版本号（构建前写回，使 Gradle 把 APK 编译为目标版本，保证与 version.json 一致） ----
    if args.no_sync:
        log("跳过同步（--no-sync）：APK 将沿用 gradle.properties 当前版本号")
    else:
        write_prop(GRADLE_PROPS, "QSC_VERSION_NAME", new_version)
        cfg["version_name"] = new_version
        save_config(cfg)
        log(f"已同步 gradle.properties / release_config.json -> {new_version}")

    # ---- 3. 构建（失败则回滚版本号，避免污染） ----
    if args.no_build:
        log("跳过构建（--no-build）")
    else:
        try:
            build_apk()
        except Exception:
            if not args.no_sync:
                write_prop(GRADLE_PROPS, "QSC_VERSION_NAME", current)
                cfg["version_name"] = current
                save_config(cfg)
                log(f"构建失败，已回滚版本号到 {current}")
            raise

    # ---- 4. 生成 version.json ----
    version_code = derive_version_code(new_version)
    download_url = args.download_url or cfg.get("download_url", "")
    if download_url:
        download_url = download_url.replace("{versionName}", new_version)
    # changelog 三级来源（幂等：version.json 每次整体重写该字段，重复构建不会追加）：
    #   1) --changelog 显式覆盖；2) CHANGELOG.md 当前版本条目自动提取；3) config 静态兜底
    changelog, changelog_src = args.changelog, "--changelog 参数"
    if changelog is None:
        changelog, changelog_src = extract_changelog(new_version), "CHANGELOG.md 自动提取"
        if changelog is None:
            changelog, changelog_src = cfg.get("changelog", ""), "release_config.json 兜底"
    if not changelog:
        changelog, changelog_src = "", "（最终为空）"
    # 策略字段优先级：命令行 --force/--auto-update（只能置 true） > key.yml 裸环境变量 > release_config.json
    is_force = env_bool("QSC_IS_FORCE_UPDATE", bool(cfg.get("is_force_update", False)))
    auto_update = env_bool("QSC_AUTO_UPDATE", bool(cfg.get("auto_update", True)))
    if args.force:
        is_force = True
    if args.auto_update:
        auto_update = True

    apk_path = os.path.join(PROJECT_ROOT, (args.apk or cfg.get("apk_path", "app/build/outputs/apk/release/app-release.apk")))
    out_path = os.path.join(PROJECT_ROOT, (args.out or cfg.get("output_path", "app/build/outputs/apk/release/version.json")))

    if not os.path.exists(apk_path):
        raise SystemExit(
            f"[ERROR] 找不到 APK：{apk_path}\n"
            f"请先构建（去掉 --no-build）或检查 release_config.json 的 apk_path。"
        )

    # 将产物 APK 重命名为带版本号的发布文件名，使其与 downloadUrl 中的 {versionName} 对应
    if args.apk is None:
        apk_dir = os.path.dirname(apk_path)
        apk_ext = os.path.splitext(apk_path)[1]
        target_name = f"app-{new_version}{apk_ext}"
        target_path = os.path.join(apk_dir, target_name)
        if os.path.abspath(target_path) != os.path.abspath(apk_path):
            if os.path.exists(target_path):
                os.remove(target_path)
            os.replace(apk_path, target_path)
            log(f"已重命名 APK: {os.path.basename(apk_path)} -> {target_name}")
            apk_path = target_path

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
    log(f"  changelog   = {changelog_src}，{len(changelog)} 字符，首行：{changelog.splitlines()[0] if changelog else '（空）'}")
    log(f"  fileSize    = {file_size} bytes")
    log(f"  fileSha256  = {file_sha256}")
    log(f"  isForceUpdate = {is_force}   autoUpdate = {auto_update}")


if __name__ == "__main__":
    main()
