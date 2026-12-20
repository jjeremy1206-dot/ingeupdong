#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""인급동 Play Store 그래픽 생성 스크립트 (PIL).

design/make_icon.py 의 불꽃+재생 로고 렌더러를 그대로 재사용한다.

출력:
  - store/icon-512.png                 (512×512, Play Store 등록용 앱 아이콘)
  - store/feature-graphic-1024x500.png (1024×500, Play Store 그래픽 이미지)

실행: python3 store/make_store_graphics.py
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(ROOT / "design"))

import make_icon as mi  # noqa: E402

FONT_REGULAR = "/usr/share/fonts/pickle-hwp/NotoSansCJKkr-Regular.ttf"
ICON_OUT = HERE / "icon-512.png"
FEATURE_OUT = HERE / "feature-graphic-1024x500.png"

FEATURE_W, FEATURE_H = 1024, 500
TITLE = "인급동"
SUBTITLE = "유튜브 인기 급상승 랭킹"
TAGLINE = "국내·국외 · 일간·주간·월간 · 일반·쇼츠 한눈에"


def make_icon() -> None:
    """512×512 아이콘: 꽉 찬 사각형(Play Store 가 모양을 잘라 씀)으로 렌더링."""
    grad = mi.linear_gradient(256, mi.CORAL_LIGHT, mi.CORAL_DEEP, angle_deg=135)
    icon = mi.draw_shape(512, 0.78, True, False, grad).convert("RGB")
    icon.save(ICON_OUT, format="PNG", optimize=True)
    print(f"wrote {ICON_OUT} {icon.size} {ICON_OUT.stat().st_size / 1024:.1f}KB")


def draw_shadow_text(canvas: Image.Image, pos, text, font, fill, stroke: int, shadow=(110, 30, 12, 120)) -> None:
    x, y = pos
    shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow_layer)
    sd.text((x, y + 6), text, font=font, fill=shadow, stroke_width=stroke, stroke_fill=shadow)
    shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(6))
    canvas.paste(Image.alpha_composite(canvas.convert("RGBA"), shadow_layer).convert("RGB"), (0, 0))
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)
    ld.text((x, y), text, font=font, fill=fill, stroke_width=stroke, stroke_fill=fill)
    canvas.paste(Image.alpha_composite(canvas.convert("RGBA"), layer).convert("RGB"), (0, 0))


def make_feature_graphic() -> None:
    grad = mi.linear_gradient(256, mi.CORAL_LIGHT, mi.CORAL_DEEP, angle_deg=135)
    canvas = grad.resize((FEATURE_W, FEATURE_H), Image.LANCZOS).convert("RGB")

    # 왼쪽: 흰색 둥근 사각형 타일 위에 불꽃+재생 로고
    tile = 320
    tx, ty = 66, (FEATURE_H - tile) // 2
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [tx + 6, ty + 12, tx + tile + 6, ty + tile + 12], radius=72, fill=(90, 20, 10, 110)
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(16))
    canvas = Image.alpha_composite(canvas.convert("RGBA"), shadow).convert("RGB")

    tile_img = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    td = ImageDraw.Draw(tile_img)
    td.rounded_rectangle([tx, ty, tx + tile, ty + tile], radius=72, fill=(255, 255, 255, 255))
    canvas = Image.alpha_composite(canvas.convert("RGBA"), tile_img).convert("RGB")

    logo_grad = mi.linear_gradient(256, mi.CORAL_LIGHT, mi.CORAL_DEEP, angle_deg=135)
    logo = mi.draw_shape(tile - 44, 0.80, True, True, logo_grad)
    canvas.paste(logo, (tx + 22, ty + 22), logo)

    draw = ImageDraw.Draw(canvas)

    text_left = tx + tile + 46
    text_right = FEATURE_W - 40
    max_text_w = text_right - text_left

    def fit_font(text: str, start: int, min_size: int, stroke: int) -> ImageFont.FreeTypeFont:
        size = start
        while size > min_size:
            f = ImageFont.truetype(FONT_REGULAR, size)
            bbox = draw.textbbox((0, 0), text, font=f, stroke_width=stroke)
            if bbox[2] - bbox[0] <= max_text_w:
                return f
            size -= 1
        return ImageFont.truetype(FONT_REGULAR, min_size)

    title_font = fit_font(TITLE, 128, 64, stroke=4)
    sub_font = fit_font(SUBTITLE, 46, 26, stroke=1)
    tag_font = fit_font(TAGLINE, 26, 18, stroke=0)

    tb = draw.textbbox((0, 0), TITLE, font=title_font, stroke_width=4)
    sb = draw.textbbox((0, 0), SUBTITLE, font=sub_font, stroke_width=1)
    gb = draw.textbbox((0, 0), TAGLINE, font=tag_font)
    gap1, gap2 = 22, 26
    total_h = (tb[3] - tb[1]) + gap1 + (sb[3] - sb[1]) + gap2 + (gb[3] - gb[1])
    top = (FEATURE_H - total_h) // 2

    title_y = top - tb[1]
    sub_y = top + (tb[3] - tb[1]) + gap1 - sb[1]
    tag_y = top + (tb[3] - tb[1]) + gap1 + (sb[3] - sb[1]) + gap2 - gb[1]

    # 왼쪽 정렬
    title_x = text_left - tb[0]
    sub_x = text_left - sb[0]
    tag_x = text_left - gb[0]

    draw_shadow_text(canvas, (title_x, title_y), TITLE, title_font, (255, 255, 255, 255), stroke=4)
    draw_shadow_text(canvas, (sub_x, sub_y), SUBTITLE, sub_font, (255, 255, 255, 245), stroke=1)
    # 태그라인: 반투명 흰색 라운드 배지 위에 올린다
    pad_x, pad_y = 14, 8
    badge_w = (gb[2] - gb[0]) + pad_x * 2
    badge_h = (gb[3] - gb[1]) + pad_y * 2
    badge = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(badge).rounded_rectangle(
        [text_left - 2, tag_y + gb[1] - pad_y, text_left - 2 + badge_w, tag_y + gb[1] - pad_y + badge_h],
        radius=badge_h // 2,
        fill=(255, 255, 255, 46),
    )
    canvas = Image.alpha_composite(canvas.convert("RGBA"), badge).convert("RGB")
    draw = ImageDraw.Draw(canvas)
    draw.text((tag_x, tag_y), TAGLINE, font=tag_font, fill=(255, 255, 255, 250))

    canvas.save(FEATURE_OUT, format="PNG", optimize=True)
    print(f"wrote {FEATURE_OUT} {canvas.size} {FEATURE_OUT.stat().st_size / 1024:.1f}KB")


def main() -> int:
    if not Path(FONT_REGULAR).exists():
        print(f"한글 폰트가 없습니다: {FONT_REGULAR}", file=sys.stderr)
        return 1
    make_icon()
    make_feature_graphic()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
