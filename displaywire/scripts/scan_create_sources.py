"""从 Create 源码里提取「每个 DisplaySource 的配置项」：注册 id + NBT 键 + 选项文案前缀 + 选项列表。

用法: python scan_create_sources.py <zip> <root>
输出可直接粘进 SourceOptions 的 TABLE.put(...) 行。
"""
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


def main() -> int:
    zip_path = find_zip(sys.argv[1], sys.argv[2])
    archive = zipfile.ZipFile(zip_path)

    # 1) 类名 → 注册 id
    registry = [n for n in archive.namelist() if n.endswith("AllDisplaySources.java")][0]
    text = archive.read(registry).decode("utf-8", "replace")
    class_to_id = {}
    for match in re.finditer(r'\(\s*"([a-z_0-9]+)"\s*,\s*([A-Za-z0-9_]+)::new', text):
        class_to_id[match.group(2)] = match.group(1)

    # 2) 逐个源提取配置项
    for name in sorted(n for n in archive.namelist() if "/displayLink/source/" in n and n.endswith(".java")):
        cls = os.path.basename(name)[:-5]
        source_id = class_to_id.get(cls)
        body = archive.read(name).decode("utf-8", "replace")

        # 选项文案：translatedOptions("prefix", "a", "b", ...)
        options = re.findall(r'translatedOptions\(\s*"([a-zA-Z0-9_.]+)"\s*,([^)]*)\)', body)
        # 写进 sourceConfig 的键：addSelectionScrollInput(...) / addTextInput(...) 的最后一个字符串参数
        keys = re.findall(r'add(?:SelectionScrollInput|TextInput|IntegerInput)\([^;]*?"([A-Za-z0-9_]+)"\s*\)', body, re.S)
        # 读取键：sourceConfig().getXxx("Key")
        read_keys = re.findall(r'sourceConfig\(\)\s*\.\s*get[A-Za-z]*\("([A-Za-z0-9_]+)"', body)

        if not options and not keys:
            continue

        print("# %s  id=%s" % (cls, source_id or "?"))
        if keys:
            print("#   widget keys : %s" % ", ".join(sorted(set(keys))))
        if read_keys:
            print("#   read keys   : %s" % ", ".join(sorted(set(read_keys))))
        for prefix, rest in options:
            opts = re.findall(r'"([a-zA-Z0-9_]+)"', rest)
            print('#   options     : "%s" -> %s' % (prefix, opts))
        print()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
