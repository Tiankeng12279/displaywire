"""打印指定 DisplaySource 的 initConfigurationWidgets 片段（含选项定义）。"""
import os
import sys
import zipfile


def find_zip(root: str, name: str, max_depth: int = 4):
    base = root.rstrip("/").count("/")
    for dirpath, dirnames, filenames in os.walk(root):
        if dirpath.rstrip("/").count("/") - base >= max_depth:
            dirnames[:] = []
        if name in filenames:
            return os.path.join(dirpath, name)
    return None


FILES = [
    "FillLevelDisplaySource.java",
    "KineticSpeedDisplaySource.java",
    "KineticStressDisplaySource.java",
    "RedstonePowerDisplaySource.java",
    "TimeOfDayDisplaySource.java",
    "ValueListDisplaySource.java",
]


def main() -> int:
    zip_path = find_zip(sys.argv[1], sys.argv[2])
    with zipfile.ZipFile(zip_path) as archive:
        for target in FILES:
            matches = [n for n in archive.namelist() if n.endswith("/" + target)]
            if not matches:
                continue
            lines = archive.read(matches[0]).decode("utf-8", "replace").splitlines()
            print("=" * 60)
            print(target)
            for index, line in enumerate(lines):
                if "initConfigurationWidgets" in line:
                    for offset in range(index, min(index + 34, len(lines))):
                        print("%d: %s" % (offset + 1, lines[offset]))
                    break
            # 同时打印选项文字定义（如 "static final ... = List.of"）
            for index, line in enumerate(lines):
                if "addSelectionScrollInput" in line or "forOptions" in line:
                    start = max(0, index - 12)
                    print("  --- options context ---")
                    for offset in range(start, min(index + 3, len(lines))):
                        print("  %d: %s" % (offset + 1, lines[offset]))
                    break
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
