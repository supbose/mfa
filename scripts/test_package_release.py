#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""package_release.py 纯函数单测（仅标准库，python -m unittest 即可跑）。

覆盖 rewrite_alt_download_urls：发版时把多地址列表里指向 .apk 的项转成以 / 结尾的
基地址，运行时由 AltDownloadSource.normalize 拼 version.json 的 downloadUrl 文件名。
基地址 / 无后缀直链 / 裸域名原样保留。
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from package_release import rewrite_alt_download_urls  # noqa: E402


class RewriteAltDownloadUrlsTest(unittest.TestCase):
    def test_single_apk_with_hash_fragment(self):
        # 用户实际配置：结尾 app-qsc.apk# 的空 fragment 不能干扰 .apk 判定，转基地址时丢弃
        raw = "https://1827033908.cdn.123clouddisk.com/1827033908/%E8%87%AA%E7%94%A8%E7%A9%BA%E9%97%B4/qcsm-service/qsc/app-qsc.apk#"
        self.assertEqual(
            rewrite_alt_download_urls(raw),
            "[https://1827033908.cdn.123clouddisk.com/1827033908/%E8%87%AA%E7%94%A8%E7%A9%BA%E9%97%B4/qcsm-service/qsc/]",
        )

    def test_multi_address_mixed_forms(self):
        # 多地址：完整 apk URL / 基地址 / 无后缀直链 / 带签名 query 混写
        raw = (
            "[https://backup1.example.com/down/app-old.apk,"
            "https://backup2.example.com/down/,"
            "https://pan.example.com/1827033908/66478534,"
            "https://backup3.example.com/f/app-qsc.apk?sign=abc123]"
        )
        self.assertEqual(
            rewrite_alt_download_urls(raw),
            "[https://backup1.example.com/down/,"
            "https://backup2.example.com/down/,"
            "https://pan.example.com/1827033908/66478534,"
            "https://backup3.example.com/f/]",
        )

    def test_bare_domain_and_trailing_slash_unchanged(self):
        raw = "[backup.example.com/down,https://cdn.example.com/down/]"
        self.assertEqual(rewrite_alt_download_urls(raw), raw)

    def test_no_brackets_single_apk(self):
        self.assertEqual(
            rewrite_alt_download_urls("https://x.example.com/down/app-qsc.apk"),
            "[https://x.example.com/down/]",
        )

    def test_case_insensitive_apk_suffix(self):
        self.assertEqual(
            rewrite_alt_download_urls("https://x.example.com/down/APP-QSC.APK"),
            "[https://x.example.com/down/]",
        )

    def test_empty_and_blank(self):
        self.assertEqual(rewrite_alt_download_urls(""), "")
        self.assertEqual(rewrite_alt_download_urls("   "), "")
        self.assertEqual(rewrite_alt_download_urls("[]"), "")

    def test_existing_version_filename_also_becomes_base(self):
        # 已带版本号的完整 apk URL 同样转基地址（幂等：再跑一次结果不变）
        once = rewrite_alt_download_urls("https://x.example.com/down/app-1.7.33.apk")
        self.assertEqual(once, "[https://x.example.com/down/]")
        self.assertEqual(rewrite_alt_download_urls(once), once)

    def test_apk_at_root_no_slash_unchanged(self):
        # apk 文件名在根（无 /），无法安全提取基地址，原样保留
        self.assertEqual(
            rewrite_alt_download_urls("app-qsc.apk"),
            "[app-qsc.apk]",
        )


if __name__ == "__main__":
    unittest.main()
