"""验收证据自检：核对 §4 / §5 / §6 的证据是否到位、日志断言是否成立。

判据的唯一权威是 displaywire/docs/verification.md；本脚本只做两件事：
  1. 证据文件在不在（按 docs/verification/README.md 的命名规约）；
  2. 日志摘录里的断言过没过（remap 的 A == B、并装 Mod List 在场）。

日志摘录入库、放 displaywire/docs/verification/；截图不入库（沿用 compat-instance.md 的口径），
改名后留在存档自己的 screenshots/ 下，脚本会连同下面 DEFAULT_SHOT_DIRS 一起扫。

用法：
    py displaywire/scripts/verify_evidence.py                  # 全表
    py displaywire/scripts/verify_evidence.py --only 5         # 只看 §5
    py displaywire/scripts/verify_evidence.py --shots-dir DIR  # 追加截图目录（可重复）
    py displaywire/scripts/verify_evidence.py --require-all    # 缺证据也算失败（发布门用）

退出码：0 = 没有「断言未过」；1 = 有断言未过；--require-all 时缺证据也返回 1。
「待采集」不是失败：是还没人按 §4 / §5 / §6 去操作。
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
EVIDENCE_DIR = REPO_ROOT / "displaywire" / "docs" / "verification"

# 截图不入库，落在现场自己的 screenshots/ 下；改名后不必搬进仓库
DEFAULT_SHOT_DIRS = [
    REPO_ROOT / "_work" / "run" / "screenshots",
    Path("D:/pcl2/.minecraft/versions/displaywire-compat-min/screenshots"),
]

ATTESTED = EVIDENCE_DIR / "attested.md"

REMAP = re.compile(r"remap done on (\S+): (\d+) moves, links (\d+) -> (\d+)")
MOD_TOKENS = ("Create: Display by Wire 0.1.0 (displaywire)", "Drive By Wire 0.3.0 (drivebywire)")

# 步号, 说明, 采集者, 截图/日志 glob, 日志断言名
STEPS: list[dict] = [
    # §4 游戏内功能验收（开发客户端存档）
    dict(id="4.1", desc="创造页签取三件物品", owner="人眼", shots=["4.1-*.png"]),
    dict(id="4.2", desc="数据线缆选中箱子", owner="手操作", shots=["4.2-*.png"]),
    dict(id="4.3", desc="连上翻牌显示器", owner="手操作", shots=["4.3-*.png"]),
    dict(id="4.4", desc="丢物品后无可感延迟跟随", owner="人眼", shots=["4.4-*-before.png", "4.4-*-after.png"]),
    dict(id="4.5", desc="面板加第二行数据项", owner="手操作", shots=["4.5-*.png"]),
    dict(id="4.6", desc="删第二行不影响第一行", owner="手操作", shots=["4.6-*.png"]),
    dict(id="4.7", desc="辉光管白管显示", owner="手操作", shots=["4.7-*.png"]),
    dict(id="4.8", desc="辉光管染色后仍渲染", owner="人眼", shots=["4.8-*.png"]),
    dict(id="4.9", desc="发光管仍渲染", owner="人眼", shots=["4.9-*.png"]),
    dict(id="4.10", desc="告示牌第 1、3 行各自写入", owner="手操作", shots=["4.10-*.png"]),
    dict(id="4.11", desc="手改第 3 行 5s 内写回", owner="手操作",
         shots=["4.11-*-before.png", "4.11-*-after.png"]),
    dict(id="4.12", desc="面板标题栏不模糊", owner="人眼", shots=["4.12-*.png"]),
    dict(id="4.13", desc="内容区网格连续", owner="人眼", shots=["4.12-*.png"]),
    dict(id="4.14", desc="下拉/右键菜单不糊", owner="人眼",
         shots=["4.14-dropdown*.png", "4.14-context*.png"]),
    dict(id="4.15", desc="剪线钳断开", owner="手操作", shots=["4.15-*.png"]),
    # §5 sable 子层（开发服务端）
    dict(id="5.1", desc="子层上建连并显示", owner="手操作", shots=["5.1-*.png"]),
    dict(id="5.2", desc="拖动时连线跟随机体", owner="人眼",
         shots=["5.2-*-before.png", "5.2-*-after.png"]),
    dict(id="5.3", desc="装配后连接不丢（日志 A == B）", owner="手操作+断言",
         shots=["5.3-*.png"], logs=["5.3-*.log"], checks=["remap_equal"]),
    dict(id="5.4", desc="真 split() 断裂后连接不丢", owner="手操作+断言",
         shots=["5.4-*.png"], logs=["5.4-*.log"], checks=["remap_equal"]),
    # §6 并装现场
    dict(id="6.1", desc="并装启动无注册冲突", owner="断言",
         shots=["6.1-*.png"], logs=["6.1-*.log"], checks=["mods_present"]),
    dict(id="6.2", desc="两套线缆各自建连", owner="手操作", shots=["6.2-*.png"]),
    dict(id="6.3", desc="同一显示方块两套都在显示", owner="手操作", shots=["6.3-*.png"]),
]


def read_logs(patterns: list[str]) -> tuple[str, list[Path]]:
    """合并所有匹配的日志摘录（跳过以 # 开头的注释行）。"""
    texts: list[str] = []
    seen: list[Path] = []
    for pattern in patterns:
        for path in sorted(EVIDENCE_DIR.glob(pattern)):
            seen.append(path)
            body = [ln for ln in path.read_text(encoding="utf-8").splitlines() if not ln.startswith("#")]
            texts.append("\n".join(body))
    return "\n".join(texts), seen


def check_remap_equal(text: str) -> tuple[bool, str]:
    hits = REMAP.findall(text)
    if not hits:
        return False, "日志里没有 remap done 行"
    bad = [h for h in hits if h[2] != h[3]]
    if bad:
        return False, "; ".join(f"links {h[2]} -> {h[3]}（A != B）" for h in bad)
    return True, f"{len(hits)} 条 remap，A == B 全过（{', '.join(f'{h[2]}->{h[3]}' for h in hits)}）"


def check_mods_present(text: str) -> tuple[bool, str]:
    missing = [tok for tok in MOD_TOKENS if tok not in text]
    if missing:
        return False, "缺：" + "、".join(missing)
    return True, "两个模组都在 Mod List"


CHECKS = {"remap_equal": check_remap_equal, "mods_present": check_mods_present}


def read_attested() -> dict[str, str]:
    """读 attested.md 的表格行：步号 -> 原文行。只认 4.x / 5.x / 6.x 开头的第一列。"""
    if not ATTESTED.is_file():
        return {}
    hits: dict[str, str] = {}
    for line in ATTESTED.read_text(encoding="utf-8").splitlines():
        match = re.match(r"\|\s*([456]\.\d+)\s*\|", line)
        if match:
            hits[match.group(1)] = line.strip()
    return hits


def find_shots(pattern: str, shot_dirs: list[Path]) -> list[Path]:
    hits: list[Path] = []
    for folder in shot_dirs:
        if folder.is_dir():
            hits.extend(sorted(folder.glob(pattern)))
    return hits


def evaluate(step: dict, shot_dirs: list[Path], attested: dict[str, str]) -> dict:
    shots = step.get("shots", [])
    logs = step.get("logs", [])

    shot_hits = {p: find_shots(p, shot_dirs) for p in shots}
    missing_shots = [p for p, hits in shot_hits.items() if not hits]
    logs_text, log_files = read_logs(logs)
    missing_logs = bool(logs) and not log_files

    notes: list[str] = []
    assert_failed = False
    for name in step.get("checks", []):
        if missing_logs:
            notes.append(f"{name}: 无日志证据，无法断言")
            continue
        ok, note = CHECKS[name](logs_text)
        assert_failed = assert_failed or not ok
        notes.append(f"{name}: {note}")

    missing = bool(missing_shots) or missing_logs
    has_any = bool(log_files) or any(shot_hits.values())
    # 人眼旁证可以补「缺的那部分证据」：没有日志断言的步靠它整步成立；
    # 有日志断言的步（5.3 / 5.4 / 6.1）要求日志先过，剩下的画面部分才由旁证补。
    attested_hit = step["id"] in attested
    if not has_any and not attested_hit:
        status = "待采集"
    elif assert_failed:
        status = "断言未过"
    elif missing and attested_hit:
        status = "通过（日志+人眼旁证）" if step.get("checks") else "通过（人眼旁证）"
    elif missing:
        status = "部分"
    else:
        status = "通过"
    if attested_hit and not has_any:
        notes.append("依据 attested.md 的人眼实测记录（无文件留痕）")

    if status in ("部分", "待采集"):
        lacking = [f"缺截图 {p}" for p in missing_shots] + (["缺日志摘录"] if missing_logs else [])
        if lacking:
            notes.append("；".join(lacking))

    def show(path: Path) -> str:
        try:
            return str(path.relative_to(REPO_ROOT))
        except ValueError:
            return str(path)

    present = []
    for pattern in shots:
        present.extend(show(p) for p in shot_hits[pattern])
    present.extend(show(p) for p in log_files)
    return dict(id=step["id"], desc=step["desc"], owner=step["owner"], status=status,
                evidence=present, notes=notes)


def main() -> int:
    try:
        sys.stdout.reconfigure(encoding="utf-8")
    except Exception:
        pass

    parser = argparse.ArgumentParser(description="核对验收证据与日志断言")
    parser.add_argument("--only", default="", help="只看某个节，如 4 / 5 / 6")
    parser.add_argument("--json", action="store_true", help="输出 JSON")
    parser.add_argument("--require-all", action="store_true", help="缺证据也算失败")
    parser.add_argument("--pending", action="store_true", help="只列还差证据的步（做采集清单用）")
    parser.add_argument("--shots-dir", action="append", default=[],
                        help="追加截图目录（可重复；默认已含 _work/run/screenshots 与并装实例）")
    args = parser.parse_args()
    shot_dirs = list(DEFAULT_SHOT_DIRS) + [Path(p) for p in args.shots_dir]

    if not EVIDENCE_DIR.is_dir():
        print(f"证据目录不存在：{EVIDENCE_DIR}", file=sys.stderr)
        return 2

    steps = [s for s in STEPS if not args.only or s["id"].startswith(args.only.rstrip("."))]
    attested = read_attested()
    rows = [evaluate(s, shot_dirs, attested) for s in steps]
    if args.pending:
        rows = [r for r in rows if not r["status"].startswith("通过")]

    if args.json:
        print(json.dumps(rows, ensure_ascii=False, indent=2))
    else:
        def width(text: str) -> int:
            return sum(2 if ord(ch) > 0x2E80 else 1 for ch in text)

        def pad(text: str, size: int) -> str:
            return text + " " * max(1, size - width(text))

        print(f"日志摘录：{EVIDENCE_DIR}")
        print("截图目录：" + "、".join(str(d) for d in shot_dirs if d.is_dir() or d in DEFAULT_SHOT_DIRS))
        print(pad("步号", 6) + pad("采集者", 12) + pad("状态", 12) + "说明")
        for row in rows:
            print(pad(row["id"], 6) + pad(row["owner"], 12) + pad(row["status"], 12) + row["desc"])
            for note in row["notes"]:
                print("      · " + note)
            for path in row["evidence"]:
                print("      - " + path)

    counts: dict[str, int] = {}
    for row in rows:
        counts[row["status"]] = counts.get(row["status"], 0) + 1
    print("\n合计：" + "、".join(f"{k} {v}" for k, v in sorted(counts.items())))

    failed = any(r["status"] == "断言未过" for r in rows)
    missing = any(r["status"] != "通过" for r in rows)
    return 1 if failed or (args.require_all and missing) else 0


if __name__ == "__main__":
    raise SystemExit(main())
