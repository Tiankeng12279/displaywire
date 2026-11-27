"""从 Create 源码 zip 里按行输出某个文件。

用法: python peek_create.py <zip> <文件名> [起始行] [行数]
路径全部由命令行传入，避免在脚本里写非 ASCII 路径。
"""
import sys
import zipfile


def main() -> int:
    if len(sys.argv) < 3:
        print("usage: peek_create.py <zip> <file-name> [start] [count]")
        return 2

    zip_path, target = sys.argv[1], sys.argv[2]
    start = int(sys.argv[3]) if len(sys.argv) > 3 else 1
    count = int(sys.argv[4]) if len(sys.argv) > 4 else 150

    archive = zipfile.ZipFile(zip_path)
    matches = [n for n in archive.namelist() if n.endswith("/" + target)]
    if not matches:
        matches = [n for n in archive.namelist() if n.endswith(target)]
    if not matches:
        print("NOT FOUND:", target)
        for name in archive.namelist():
            if "isplayLink" in name:
                print(" ", name)
        return 1

    lines = archive.read(matches[0]).decode("utf-8", "replace").splitlines()
    print("### " + matches[0] + "  (total " + str(len(lines)) + " lines)")
    for index in range(start - 1, min(start - 1 + count, len(lines))):
        print(str(index + 1) + ": " + lines[index])
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
