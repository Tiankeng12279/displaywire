"""列出 Create 源码 zip 里的 DisplaySource 实现，并打印 AllDisplaySources 的注册片段。"""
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


def main() -> int:
    root = sys.argv[1]
    zip_name = sys.argv[2]
    zip_path = find_zip(root, zip_name)
    if not zip_path:
        print("zip not found")
        return 1

    with zipfile.ZipFile(zip_path) as archive:
        sources = sorted(n for n in archive.namelist()
                         if "/displayLink/source/" in n and n.endswith(".java"))
        print("DisplaySource implementations:", len(sources))
        for name in sources:
            print("  ", os.path.basename(name))

        registry = [n for n in archive.namelist() if n.endswith("/AllDisplaySources.java")]
        if registry:
            lines = archive.read(registry[0]).decode("utf-8", "replace").splitlines()
            print("\n=== AllDisplaySources (first 120 lines) ===")
            for index, line in enumerate(lines[:120], 1):
                print("%d: %s" % (index, line))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
