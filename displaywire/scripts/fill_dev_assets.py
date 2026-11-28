"""把本机 PCL2 的完整 assets（index 17）按哈希补进 NeoForge NFRT 的 dev assets 缓存。

**为什么需要**：`_work/run` 的 dev 客户端读的是
`C:/Users/tiankeng/.gradle/caches/neoformruntime/assets`。某次 `downloadAssets` 只落了
509/3911 个对象，于是 1.21.1 的 `zh_cn.json`（8801 条键）、音效、全景图都读不到：
界面回退成英文、日志刷 `Failed to load translations for en_us` + 一堆 `Missing sound for event`。
assets 是 sha1 内容寻址，按索引补齐不会覆盖或污染已有内容，补完重启客户端即可。

**用途**：dev 客户端出现「英文界面 / 没声音 / 全景图黑」时先跑它，再 `./gradlew runClient`。

用法：
    py displaywire/scripts/fill_dev_assets.py
    py displaywire/scripts/fill_dev_assets.py --dry-run
"""

from __future__ import annotations

import argparse
import json
import os
import shutil
from pathlib import Path

SOURCE_ASSETS = Path("D:/pcl2/.minecraft/assets")
TARGET_ASSETS = Path("C:/Users/tiankeng/.gradle/caches/neoformruntime/assets")
INDEX = "17.json"


def main() -> int:
    parser = argparse.ArgumentParser(description="补齐 dev 环境 assets 缓存")
    parser.add_argument("--source", default=str(SOURCE_ASSETS), help="完整 assets 根目录（PCL2）")
    parser.add_argument("--target", default=str(TARGET_ASSETS), help="NFRT assets 根目录")
    parser.add_argument("--index", default=INDEX, help="资产索引文件名，1.21.1 用 17.json")
    parser.add_argument("--dry-run", action="store_true", help="只统计，不复制")
    args = parser.parse_args()

    source = Path(args.source)
    target = Path(args.target)
    index_path = source / "indexes" / args.index
    if not index_path.is_file():
        print(f"找不到索引：{index_path}")
        return 2

    objects = json.loads(index_path.read_text(encoding="utf-8"))["objects"]
    copied = skipped = absent = failed = 0
    total_mb = 0.0

    for name, info in objects.items():
        digest = info["hash"]
        sub = digest[:2]
        src = source / "objects" / sub / digest
        dst = target / "objects" / sub / digest
        if dst.exists():
            skipped += 1
            continue
        if not src.exists():
            absent += 1
            print(f"源里也没有：{name}")
            continue
        if not args.dry_run:
            try:
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(src, dst)
                copied += 1
                total_mb += info.get("size", 0) / 1048576
            except OSError as error:
                failed += 1
                print(f"复制失败 {name}: {error}")
        else:
            copied += 1
            total_mb += info.get("size", 0) / 1048576

    print(f"索引对象 {len(objects)}：已存在 {skipped}，{'待补' if args.dry_run else '已补'} {copied}"
          f"（约 {total_mb:.0f} MB），源缺失 {absent}，失败 {failed}")
    if copied and not args.dry_run:
        print("补完重启 dev 客户端（./gradlew runClient）即生效。")
    return 0 if failed == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
