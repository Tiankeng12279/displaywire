"""扫描 Create 的 DisplaySource 实现，找出它们读取的 sourceConfig NBT 键与配置控件。"""
import os
import re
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


KEY_RE = re.compile(r'sourceConfig\(\)\s*\.\s*get([A-Za-z]*)\("([A-Za-z0-9_]+)"')
WIDGET_RE = re.compile(r'builder\s*\.\s*(add[A-Za-z]+)\s*\(')


def main() -> int:
    zip_path = find_zip(sys.argv[1], sys.argv[2])
    if not zip_path:
        print("zip not found")
        return 1

    with zipfile.ZipFile(zip_path) as archive:
        names = sorted(n for n in archive.namelist()
                       if "/displayLink/source/" in n and n.endswith(".java"))
        for name in names:
            text = archive.read(name).decode("utf-8", "replace")
            keys = sorted(set(m.group(2) + ":" + m.group(1) for m in KEY_RE.finditer(text)))
            widgets = sorted(set(WIDGET_RE.findall(text)))
            if keys or widgets:
                print("### " + os.path.basename(name))
                if keys:
                    print("    config keys:", ", ".join(keys))
                if widgets:
                    print("    widgets    :", ", ".join(widgets))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
