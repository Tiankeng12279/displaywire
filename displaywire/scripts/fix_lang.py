"""一次性整理 lang 文件：补缺失 key、修语义不符的文案、删除已不存在内容的 key。"""
import json
import os

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                    "src", "main", "resources", "assets", "displaywire", "lang")

NO_LINK = {
    "en_us": "No cable is driving this display block yet",
    "zh_cn": "这个显示方块还没有线缆连接",
    "zh_tw": "這個顯示方塊還沒有線纜連接",
}
UNLINKED = {
    "en_us": "Removed %s cable connection(s)",
    "zh_cn": "已断开 %s 条连接",
    "zh_tw": "已斷開 %s 條連接",
}

# 这些 key 对应的方块 / 界面已经从项目里删掉了。
# `block.displaywire.display_connector` 属于已废弃的 display_connector 方块设计
# （本模组没有任何方块，见 docs/scope.md）；旧存档 / 旧 lang 里可能还留着，一并清掉。
REMOVE = [
    "block.displaywire.display_connector",
    "displaywire.config.title",
    "displaywire.connector.hint",
    "displaywire.connector.mode_set",
    "displaywire.mode.source",
    "displaywire.mode.sink",
    "displaywire.client.need_connector",
    "displaywire.client.placed_connector",
]


def main():
    for lang in ("en_us", "zh_cn", "zh_tw"):
        path = os.path.join(BASE, lang + ".json")
        with open(path, encoding="utf-8") as handle:
            data = json.load(handle)
        for key in REMOVE:
            data.pop(key, None)
        data["displaywire.client.no_link"] = NO_LINK[lang]
        data["displaywire.cable.unlinked"] = UNLINKED[lang]
        ordered = dict(sorted(data.items()))
        with open(path, "w", encoding="utf-8", newline="\n") as handle:
            json.dump(ordered, handle, ensure_ascii=False, indent=2)
            handle.write("\n")
        print("updated", lang, len(ordered), "keys")


if __name__ == "__main__":
    main()
