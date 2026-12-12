"""Пустое поле слева и справа от нарисованного значка в клетке 24 dp: по векторным рисункам core/ui.

Запуск без аргументов печатает строки таблицы для GlyphInset.kt. Нужен cairosvg (только для пересчёта).
"""
import io
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
UI = ROOT / "core/ui/src/main"
ANDROID = "{http://schemas.android.com/apk/res/android}"
SIZE = 960


def kinds():
    text = (UI / "kotlin/com/solthariel/pawchan/core/ui/RoundedIconResources.kt").read_text(encoding="utf-8")
    return re.findall(r"UiIconKind\.(\w+) to R\.drawable\.(\w+)", text)


def svg_of(drawable):
    root = ET.parse(UI / "res/drawable" / (drawable + ".xml")).getroot()
    view = float(root.get(ANDROID + "viewportWidth"))
    parts = []

    def walk(node, tx, ty):
        for child in node:
            tag = child.tag
            if tag == "group":
                walk(child, tx + float(child.get(ANDROID + "translateX", 0)), ty + float(child.get(ANDROID + "translateY", 0)))
            elif tag == "path":
                rule = "evenodd" if child.get(ANDROID + "fillType") == "evenOdd" else "nonzero"
                parts.append(f'<path transform="translate({tx} {ty})" fill-rule="{rule}" d="{child.get(ANDROID + "pathData")}"/>')

    walk(root, 0.0, 0.0)
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {view} {view}" width="{SIZE}" height="{SIZE}">' + "".join(parts) + "</svg>", view


def insets():
    import cairosvg
    from PIL import Image
    import numpy as np

    table = {}
    for kind, drawable in kinds():
        svg, view = svg_of(drawable)
        png = cairosvg.svg2png(bytestring=svg.encode("utf-8"))
        alpha = np.array(Image.open(io.BytesIO(png)).convert("RGBA"))[:, :, 3]
        columns = np.where(alpha.max(axis=0) > 40)[0]
        left = columns.min() / SIZE * 24
        right = (SIZE - 1 - columns.max()) / SIZE * 24
        table[kind] = (round(left, 1), round(right, 1))
    return table


if __name__ == "__main__":
    for kind, (start, end) in insets().items():
        sys.stdout.write(f"        {kind} {start} {end}\n")
