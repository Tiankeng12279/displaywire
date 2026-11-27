"""在指定盘符下找到 Create 源码 zip 并打印某个文件的行。

所有路径都从 os.walk 结果里拼出来，脚本内不写非 ASCII 字面量。
用法: python find_and_peek.py <root> <zip-name> <file-name> [start] [count]
"""
import os
import sys
import zipfile


def find_zip(root: str, name: str, max_depth: int = 4):
    base_depth = root.rstrip("/").count("/")
    for dirpath, dirnames, filenames in os.walk(root):
        depth = dirpath.rstrip("/").count("/") - base_depth
        if depth >= max_depth:
            dirnames[:] = []
        if name in filenames:
            return os.path.join(dirpath, name)
    return None


def main() -> int:
    root = sys.argv[1]
    zip_name = sys.argv[2]
    target = sys.argv[3]
    start = int(sys.argv[4]) if len(sys.argv) > 4 else 1
    count = int(sys.argv[5]) if len(sys.argv) > 5 else 120

    zip_path = find_zip(root, zip_name)
    if not zip_path:
        print("zip not found under", root)
        return 1
    print("ZIP:", zip_path)

    with zipfile.ZipFile(zip_path) as archive:
        matches = [n for n in archive.namelist() if n.endswith("/" + target)]
        if not matches:
            print("file not found:", target)
            for name in archive.namelist():
                if "isplayLink" in name:
                    print("  candidate:", name)
            return 2
        lines = archive.read(matches[0]).decode("utf-8", "replace").splitlines()
        print("###", matches[0], "total", len(lines), "lines")
        for index in range(start - 1, min(start - 1 + count, len(lines))):
            print("%d: %s" % (index + 1, lines[index]))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
