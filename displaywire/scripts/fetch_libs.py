#!/usr/bin/env python3
"""拉取 displaywire 的编译期第三方依赖（这些 jar 不入库）。

用法（本机没有 python 别名，用 py 启动器）：
  py -3 displaywire/scripts/fetch_libs.py            # 缺什么下什么；已存在且 sha1 对得上就跳过
  py -3 displaywire/scripts/fetch_libs.py --verify   # 只校验，不下载（提交前自检）
  py -3 displaywire/scripts/fetch_libs.py --force    # 全部重下

为什么不入库：见 docs/research/2026-11-27-third-party-jar-redistribution.md。
这里只解决「clone 之后 ./gradlew build 怎么才能跑」。

来源：Modrinth API（无需 API key）。版本按 version_number 精确钉住，下载后校验 sha1；
不匹配即删除并报错，绝不让错版本进 build。jar 内 META-INF/jarjar/ 的内嵌依赖会一并解出，
因为 build.gradle 需要它们参与编译（Create 的 flywheel / ponder / Registrate，Sable 的 companion）。

cdn.modrinth.com 被挡时：按报错给出的路径手放 jar，再跑 --verify。
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
import urllib.request
import zipfile
from pathlib import Path

LIBS = Path(__file__).resolve().parent.parent / "libs"
JARJAR = LIBS / "jarjar"
API = "https://api.modrinth.com/v2"
UA = "displaywire-fetch-libs/1 (Minecraft mod build helper)"

# 编译期依赖钉死的版本。升版本时同时改 build.gradle 与 gradle.properties 的 sable_mod_version。
DEPS = [
    {
        "project": "create",
        "version_number": "6.0.10+mc1.21.1",
        "filename": "create-1.21.1-6.0.10.jar",
        "sha1": "0e97e49837bed766e6f28a4c95b04885d6acc353",
        "size": 19123767,
    },
    {
        "project": "sable",
        "version_number": "2.0.5+mc1.21.1",
        "filename": "sable-neoforge-1.21.1-2.0.5.jar",
        "sha1": "05f666e973d32baaaf405acb9bbed6615b909971",
        "size": 12986136,
    },
]

# 从哪个 jar 里解出什么：build.gradle 直接读这些路径。
EXTRACT = [
    {"from": "create-1.21.1-6.0.10.jar", "pattern": "META-INF/jarjar/", "dest": "jarjar"},
    {"from": "sable-neoforge-1.21.1-2.0.5.jar", "pattern": "META-INF/jarjar/sable-companion-common-", "dest": ""},
]


def sha1_of(path: Path) -> str:
    h = hashlib.sha1()
    with path.open("rb") as fh:
        for chunk in iter(lambda: fh.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def get_json(url: str):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.load(resp)


def resolve_file(dep: dict) -> dict:
    """按钉住的 version_number 找到文件，返回 {url, filename, sha1}。"""
    versions = get_json(f"{API}/project/{dep['project']}/version")
    hit = next((v for v in versions if v["version_number"] == dep["version_number"]), None)
    if hit is None:
        near = ", ".join(v["version_number"] for v in versions[:8])
        raise SystemExit(f"[ERR] {dep['project']} 找不到版本 {dep['version_number']}（最近的：{near}）")
    files = hit["files"]
    f = next((x for x in files if x["filename"] == dep["filename"]), files[0])
    got = f["hashes"].get("sha1", "")
    if got and got != dep["sha1"]:
        raise SystemExit(
            f"[ERR] {dep['filename']} 的 sha1 变了：钉的是 {dep['sha1']}，Modrinth 给的是 {got}\n"
            f"      确认是有意升版本后再改本脚本里的 sha1。"
        )
    return {"url": f["url"], "filename": f["filename"]}


def download(url: str, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    tmp = dest.with_suffix(dest.suffix + ".part")
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=180) as resp, tmp.open("wb") as out:
        for chunk in iter(lambda: resp.read(1 << 20), b""):
            out.write(chunk)
    tmp.replace(dest)


def ensure_dep(dep: dict, *, force: bool, verify_only: bool) -> None:
    path = LIBS / dep["filename"]
    if not force and path.is_file() and sha1_of(path) == dep["sha1"]:
        print(f"[skip] {path.name} 已存在且 sha1 匹配")
        return
    if verify_only:
        raise SystemExit(f"[ERR] 缺 {path} 或 sha1 不匹配（--verify 不下载）")
    want = resolve_file(dep)
    print(f"[ get] {want['filename']} <- {want['url']}")
    download(want["url"], path)
    actual = sha1_of(path)
    if actual != dep["sha1"]:
        path.unlink(missing_ok=True)
        raise SystemExit(f"[ERR] 下载后 sha1 不符：{actual} != {dep['sha1']}，已删除")
    print(f"[ OK ] {path.name} ({path.stat().st_size:,} B)")


def ensure_extract(spec: dict, *, force: bool) -> None:
    src = LIBS / spec["from"]
    if not src.is_file():
        raise SystemExit(f"[ERR] 解包源缺失：{src}（先跑一次不带 --verify 的下载）")
    dest_dir = LIBS / spec["dest"] if spec["dest"] else LIBS
    with zipfile.ZipFile(src) as zf:
        members = [n for n in zf.namelist() if n.startswith(spec["pattern"]) and n.endswith(".jar")]
        if not members:
            print(f"[warn] {src.name} 里没有匹配 {spec['pattern']} 的 jar")
            return
        dest_dir.mkdir(parents=True, exist_ok=True)
        for name in members:
            out = dest_dir / Path(name).name
            if out.is_file() and not force:
                print(f"[skip] {out.relative_to(LIBS)} 已存在")
                continue
            with zf.open(name) as fh, out.open("wb") as oh:
                oh.write(fh.read())
            print(f"[ OK ] 解出 {out.relative_to(LIBS)} ({out.stat().st_size:,} B)")


def main() -> int:
    ap = argparse.ArgumentParser(description="拉取 displaywire 编译期依赖")
    ap.add_argument("--verify", action="store_true", help="只校验，不下载")
    ap.add_argument("--force", action="store_true", help="全部重下")
    args = ap.parse_args()

    LIBS.mkdir(parents=True, exist_ok=True)
    for dep in DEPS:
        ensure_dep(dep, force=args.force, verify_only=args.verify)

    need = [LIBS / d["filename"] for d in DEPS] + [
        LIBS / "sable-companion-common-1.21.1-1.6.0.jar",
        JARJAR / "flywheel-neoforge-1.21.1-1.0.6.jar",
        JARJAR / "ponder-neoforge-1.0.82+mc1.21.1.jar",
        JARJAR / "Registrate-MC1.21-1.3.0+67.jar",
    ]

    if args.verify:
        absent = [str(p.relative_to(LIBS.parent)) for p in need if not p.is_file()]
        if absent:
            raise SystemExit("[ERR] 仍缺：" + ", ".join(absent))
        print("[ OK ] 依赖齐了，可以 ./gradlew build")
        return 0

    for spec in EXTRACT:
        ensure_extract(spec, force=args.force)

    absent = [str(p.relative_to(LIBS.parent)) for p in need if not p.is_file()]
    if absent:
        print("[warn] build.gradle 需要的这些路径仍缺：" + ", ".join(absent))
        return 1
    print("[done] 依赖齐了，可以 ./gradlew build")
    return 0


if __name__ == "__main__":
    sys.exit(main())
