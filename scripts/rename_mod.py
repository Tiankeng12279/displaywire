#!/usr/bin/env python3
"""按新名字整体重命名本仓库的 Minecraft 模组工程。

覆盖五层命名：
  1. mod id            displaywire  -> --mod-id
  2. Java 包名         net.yg.displaywire -> 新包名（--group + --mod-id）
  3. 类名前缀          DisplayWire -> --class-prefix（默认由 mod-id 推导）
  4. 资源命名空间/目录  assets|data/displaywire、displaywire.mixins.json
  5. 显示名/仓库名     gradle.properties 的 mod_name、GitHub 仓库（可选）

默认 dry-run 只打印计划；加 --apply 才落盘（优先 git mv 以保住历史）。

用法:
  py -3 scripts/rename_mod.py --mod-id wiredisplay
  py -3 scripts/rename_mod.py --mod-id wiredisplay --display-name "Create: Wired Display" --apply
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

for _stream in (sys.stdout, sys.stderr):
    try:
        _stream.reconfigure(encoding="utf-8")  # Windows 控制台默认 GBK，中文会乱码
    except Exception:
        pass

ROOT = Path(__file__).resolve().parent.parent
SUBPROJECT = "displaywire"

SKIP_DIRS = {".git", "build", ".gradle", "logs", "run", "_deps", "_work", "ref",
             "reports", "_sable_ref", "_sim_ref", "参考源代码", "node_modules",
             "src/generated", ".idea", "out"}
SKIP_SUFFIX = {".jar", ".class", ".log", ".png", ".zip", ".bin"}


def pascal(mod_id: str) -> str:
    return "".join(p[:1].upper() + p[1:] for p in re.split(r"[_\-\s]+", mod_id) if p)


def detect_prefix(base: Path, mod_id: str) -> str:
    """从 <Prefix>Mod.java 反推旧类名前缀，比从 mod id 猜可靠（DisplayWire != Displaywire）。"""
    java = base / "src/main/java"
    if java.exists():
        for p in java.rglob("*Mod.java"):
            stem = p.stem
            if stem.endswith("Mod") and len(stem) > 3:
                return stem[:-3]
    return pascal(mod_id)


def iter_files(base: Path):
    for dirpath, dirnames, filenames in os.walk(base):
        rel = Path(dirpath).relative_to(base).as_posix()
        dirnames[:] = [d for d in dirnames
                       if f"{rel}/{d}".lstrip("./") not in SKIP_DIRS and d not in SKIP_DIRS]
        for name in filenames:
            p = Path(dirpath) / name
            if p.suffix.lower() in SKIP_SUFFIX:
                continue
            yield p


def git(*args: str) -> bool:
    try:
        r = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True)
        return r.returncode == 0
    except FileNotFoundError:
        return False


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--mod-id", required=True, help="新 mod id，小写字母/数字/下划线")
    ap.add_argument("--display-name", default=None, help="新人类可读名，默认沿用旧值")
    ap.add_argument("--group", default=None, help="新包名前缀，默认沿用旧 group 去掉旧 mod id 的部分")
    ap.add_argument("--class-prefix", default=None, help="新 Java 类名前缀，默认由 mod-id 推导")
    ap.add_argument("--github-repo", default=None, help="新 GitHub 仓库名（需要 gh 已登录）")
    ap.add_argument("--keep-subproject-dir", action="store_true", help="不重命名子项目目录名")
    ap.add_argument("--apply", action="store_true", help="真正落盘（默认 dry-run）")
    args = ap.parse_args()

    new_id = args.mod_id.strip().lower()
    if not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", new_id):
        print(f"非法 mod id: {new_id}（要求 ^[a-z][a-z0-9_]{{1,63}}$）")
        return 2

    props = (ROOT / SUBPROJECT / "gradle.properties").read_text(encoding="utf-8")
    old_id = re.search(r"^mod_id=(.+)$", props, re.M).group(1).strip()
    old_group_id = re.search(r"^mod_group_id=(.+)$", props, re.M).group(1).strip()
    old_display = re.search(r"^mod_name=(.+)$", props, re.M).group(1).strip()

    old_prefix = detect_prefix(ROOT / SUBPROJECT, old_id)
    old_group = old_group_id.rsplit(".", 1)[0]
    new_group = (args.group or old_group).strip()
    new_prefix = args.class_prefix or pascal(new_id)
    new_display = args.display_name or old_display

    if old_id == new_id and old_prefix == new_prefix and old_group == old_group and new_display == old_display:
        print("没有任何命名变化，退出。")
        return 0

    # 替换表：长串优先，避免 net.yg.displaywire 被 displaywire 先吃掉
    subs = [
        (f"{old_group}.{old_id}", f"{new_group}.{new_id}"),
        (old_prefix, new_prefix),
        (old_id, new_id),
        (old_display, new_display),
    ]
    subs = [(a, b) for a, b in subs if a != b]

    print(f"mod id     : {old_id} -> {new_id}")
    print(f"包名       : {old_group}.{old_id} -> {new_group}.{new_id}")
    print(f"类前缀     : {old_prefix} -> {new_prefix}")
    print(f"显示名     : {old_display} -> {new_display}")
    print(f"子项目目录 : {SUBPROJECT} -> {new_id if not args.keep_subproject_dir else SUBPROJECT}")
    print(f"模式       : {'APPLY' if args.apply else 'DRY-RUN'}\n")

    # ---------- 1. 收集文本改动 ----------
    hits: list[tuple[Path, int]] = []
    edits: list[tuple[Path, str]] = []
    for base in [ROOT / SUBPROJECT, ROOT / "docs", ROOT / "scripts"]:
        if not base.exists():
            continue
        for p in iter_files(base):
            if p == Path(__file__).resolve():
                continue
            try:
                text = p.read_text(encoding="utf-8")
            except (UnicodeDecodeError, OSError):
                continue
            new = text
            for a, b in subs:
                new = new.replace(a, b)
            if new != text:
                edits.append((p, new))
                hits.append((p, len(re.findall("|".join(re.escape(a) for a, _ in subs), text))))
    for extra in [ROOT / "AGENTS.md", ROOT / "README.md"]:
        if extra.exists():
            text = extra.read_text(encoding="utf-8")
            new = text
            for a, b in subs:
                new = new.replace(a, b)
            if new != text:
                edits.append((extra, new))

    print(f"[文本] 待改文件 {len(edits)} 个，共 {sum(n for _, n in hits)} 处旧名")
    for p, _ in edits[:12]:
        print(f"   - {p.relative_to(ROOT).as_posix()}")
    if len(edits) > 12:
        print(f"   ... 其余 {len(edits) - 12} 个")

    # ---------- 2. 收集路径改名 ----------
    moves: list[tuple[Path, Path]] = []
    dirs = [
        f"{SUBPROJECT}/src/main/java/{old_group_id.replace('.', '/')}",
        f"{SUBPROJECT}/src/create/java/{old_group_id.replace('.', '/')}",
        f"{SUBPROJECT}/src/sable/java/{old_group_id.replace('.', '/')}",
        f"{SUBPROJECT}/src/main/resources/assets/{old_id}",
        f"{SUBPROJECT}/src/main/resources/data/{old_id}",
    ]
    for d in dirs:
        src = ROOT / d
        if src.exists():
            dst = ROOT / d.replace(old_id, new_id).replace(old_group_id.replace('.', '/'),
                                                          f"{new_group}.{new_id}".replace('.', '/'))
            moves.append((src, dst))

    for base in [ROOT / SUBPROJECT / "src", ROOT / SUBPROJECT / "docs"]:
        if not base.exists():
            continue
        for p in base.rglob("*"):
            if p.is_file() and old_id in p.name or (p.is_file() and old_prefix in p.name):
                new_name = p.name.replace(old_id, new_id).replace(old_prefix, new_prefix)
                if new_name != p.name:
                    moves.append((p, p.with_name(new_name)))

    print(f"\n[路径] 待改名 {len(moves)} 项")
    for a, b in moves:
        print(f"   {a.relative_to(ROOT).as_posix()} -> {b.relative_to(ROOT).as_posix()}")

    if not args.apply:
        print("\nDRY-RUN 结束。确认无误后加 --apply 执行。")
        return 0

    # ---------- 3. 落盘 ----------
    os.chdir(ROOT)
    # 3.1 文本
    for p, new in edits:
        p.write_text(new, encoding="utf-8")
    # 3.2 显式改 gradle.properties 的三行（防止旧的 mod_name 未命中替换表）
    gp = ROOT / SUBPROJECT / "gradle.properties"
    t = gp.read_text(encoding="utf-8")
    t = re.sub(r"^mod_id=.*$", f"mod_id={new_id}", t, flags=re.M)
    t = re.sub(r"^mod_group_id=.*$", f"mod_group_id={new_group}.{new_id}", t, flags=re.M)
    t = re.sub(r"^mod_name=.*$", f"mod_name={new_display}", t, flags=re.M)
    gp.write_text(t, encoding="utf-8")
    sg = ROOT / SUBPROJECT / "settings.gradle"
    st = sg.read_text(encoding="utf-8")
    st = re.sub(r"rootProject\.name\s*=\s*'[^']*'", f"rootProject.name = '{new_id}'", st)
    sg.write_text(st, encoding="utf-8")

    # 3.3 路径（先深后浅，避免父目录先消失）
    moves.sort(key=lambda ab: len(ab[0].parts), reverse=True)
    for a, b in moves:
        b.parent.mkdir(parents=True, exist_ok=True)
        rel_a, rel_b = a.relative_to(ROOT).as_posix(), b.relative_to(ROOT).as_posix()
        if not git("mv", "-f", rel_a, rel_b):
            shutil.move(str(a), str(b))

    # 3.4 子项目目录改名（最后做）
    if not args.keep_subproject_dir and SUBPROJECT != new_id:
        a, b = ROOT / SUBPROJECT, ROOT / new_id
        if not git("mv", SUBPROJECT, new_id):
            shutil.move(str(a), str(b))

    print("\n已完成。后续:")
    print(f"  1) cd {new_id if not args.keep_subproject_dir else SUBPROJECT} && ./gradlew build")
    print("  2) 检查 src/generated/resources 若存在需重新 runData")
    if args.github_repo:
        print(f"  3) gh repo rename {args.github_repo} && git remote set-url origin "
              f"https://github.com/<owner>/{args.github_repo}.git")
    return 0


if __name__ == "__main__":
    sys.exit(main())
