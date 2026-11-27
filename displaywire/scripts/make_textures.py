"""生成 DisplayWire 的占位贴图（16x16 PNG）。

产物：
  assets/displaywire/textures/item/data_cable.png
  assets/displaywire/textures/item/cable_cutter.png
  assets/displaywire/textures/item/display_wrench.png

历史：本脚本早期还会生成 `textures/block/display_connector.png`（配套一个已废弃的
`display_connector` 方块设计）。本模组没有任何方块，该产物已删除，见 `docs/scope.md`。
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                    "src", "main", "resources", "assets", "displaywire", "textures")


def ensure(path):
    os.makedirs(os.path.dirname(path), exist_ok=True)



def cable():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # 线身
    d.line([(3, 13), (8, 8), (13, 3)], fill=(150, 96, 52, 255), width=3)
    d.line([(3, 13), (8, 8), (13, 3)], fill=(196, 132, 74, 255), width=1)
    # 两端插头
    d.rectangle([1, 11, 5, 15], fill=(70, 76, 82, 255), outline=(20, 20, 20, 255))
    d.rectangle([11, 1, 15, 5], fill=(70, 76, 82, 255), outline=(20, 20, 20, 255))
    d.point((3, 13), fill=(94, 226, 214, 255))
    d.point((13, 3), fill=(94, 226, 214, 255))
    return img


def cutter():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # 两片刀刃
    d.line([(3, 12), (12, 3)], fill=(206, 210, 214, 255), width=2)
    d.line([(3, 3), (12, 12)], fill=(176, 180, 186, 255), width=2)
    # 铰链
    d.rectangle([7, 7, 9, 9], fill=(60, 64, 70, 255))
    # 手柄
    d.line([(3, 12), (1, 14)], fill=(176, 108, 62, 255), width=2)
    d.line([(3, 3), (1, 1)], fill=(176, 108, 62, 255), width=2)
    return img


def wrench():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # 扳手柄
    d.line([(4, 12), (11, 5)], fill=(176, 108, 62, 255), width=3)
    d.line([(4, 12), (11, 5)], fill=(214, 150, 92, 255), width=1)
    # 扳手头
    d.rectangle([10, 2, 14, 6], fill=(206, 210, 214, 255), outline=(70, 74, 80, 255))
    d.point((12, 4), fill=(94, 226, 214, 255))
    # 尾部环
    d.rectangle([2, 11, 6, 15], fill=(70, 76, 82, 255), outline=(20, 20, 20, 255))
    d.point((4, 13), fill=(94, 226, 214, 255))
    return img


def main():
    outputs = {
        os.path.join(ROOT, "item", "data_cable.png"): cable(),
        os.path.join(ROOT, "item", "cable_cutter.png"): cutter(),
        os.path.join(ROOT, "item", "display_wrench.png"): wrench(),
    }
    for path, image in outputs.items():
        ensure(path)
        image.save(path)
        print("wrote", path, image.size)


if __name__ == "__main__":
    main()
