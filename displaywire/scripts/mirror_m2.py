#!/usr/bin/env python3
"""把本机 Gradle 缓存里的 maven 构件镜像成本地 maven 仓库（跳过大体积无关组）。

用法: python mirror_m2.py <cache_root> <dst_root>
"""
import os
import shutil
import sys

SKIP_PREFIXES = (
    "androidx.", "com.android.", "org.jetbrains.kotlin", "com.google.android.",
    "android.arch.", "com.google.guava",
)
EXTS = (".jar", ".pom", ".module", ".zip", ".txt", ".json")


def main() -> int:
    src = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser(
        "~/.gradle/caches/modules-2/files-2.1")
    dst = sys.argv[2] if len(sys.argv) > 2 else os.path.join(
        os.path.dirname(os.path.abspath(__file__)), "..", "libs", "m2")
    dst = os.path.abspath(dst)
    copied = 0
    skipped = 0
    for group in sorted(os.listdir(src)):
        if group.startswith(SKIP_PREFIXES):
            continue
        gpath = os.path.join(src, group)
        if not os.path.isdir(gpath):
            continue
        for root, _dirs, files in os.walk(gpath):
            for name in files:
                if not name.endswith(EXTS):
                    continue
                full = os.path.join(root, name)
                rel = os.path.relpath(full, src).replace("\\", "/").split("/")
                if len(rel) < 5:
                    continue
                grp, art, ver = rel[0], rel[1], rel[2]
                target_dir = os.path.join(dst, *grp.split("."), art, ver)
                target = os.path.join(target_dir, name)
                if os.path.exists(target):
                    skipped += 1
                    continue
                os.makedirs(target_dir, exist_ok=True)
                shutil.copy2(full, target)
                copied += 1
    print(f"copied={copied} skipped={skipped} dst={dst}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
