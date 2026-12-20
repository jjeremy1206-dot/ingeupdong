#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""인급동 앱 아이콘 생성 스크립트 (PIL).

홈 화면의 작은 크기에서도 선명하게 보이도록
코랄 레드 그라데이션 배경 위에 굵고 단순한 '불꽃 + 재생(플레이) 버튼' 실루엣을 그린다.
불꽃 = 인기 급상승, 가운데 재생 버튼 = 유튜브 영상.

산출물:
  app/src/main/res/mipmap-*/ic_launcher.png, ic_launcher_round.png
  app/src/main/res/mipmap-*/ic_launcher_foreground.png  (어댑티브 아이콘 전경)
  app/src/main/res/drawable-*/ic_brand_logo.png          (앱 안 헤더용 로고)
  design/icon_preview.png                                (확인용 미리보기)
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"

# 코랄 레드 팔레트
CORAL_LIGHT = (255, 122, 89)
CORAL_MID = (255, 72, 58)
CORAL_DEEP = (222, 35, 30)
WHITE = (255, 255, 255)


def _cubic(p0, p1, p2, p3, n=24):
    pts = []
    for i in range(n + 1):
        t = i / n
        mt = 1 - t
        x = mt**3 * p0[0] + 3 * mt * mt * t * p1[0] + 3 * mt * t * t * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt * mt * t * p1[1] + 3 * mt * t * t * p2[1] + t**3 * p3[1]
        pts.append((x, y))
    return pts


def flame_polygon(cx: float, cy: float, w: float, h: float):
    """정규화 좌표(0..1)의 불꽃 외곽선을 (cx,cy,w,h) 박스에 맞춰 반환."""
    segs = [
        # tip -> right shoulder
        ((0.50, 0.04), (0.58, 0.20), (0.87, 0.36), (0.87, 0.58)),
        # right shoulder -> right bottom
        ((0.87, 0.58), (0.87, 0.78), (0.72, 0.97), (0.50, 0.97)),
        # right bottom -> left bottom
        ((0.50, 0.97), (0.28, 0.97), (0.13, 0.80), (0.13, 0.58)),
        # left bottom -> left shoulder
        ((0.13, 0.58), (0.13, 0.44), (0.22, 0.34), (0.33, 0.27)),
        # notch inward (small inner flame curl)
        ((0.33, 0.27), (0.35, 0.36), (0.42, 0.40), (0.45, 0.42)),
        # inner curl -> tip
        ((0.45, 0.42), (0.48, 0.28), (0.46, 0.14), (0.50, 0.04)),
    ]
    pts = []
    for p0, p1, p2, p3 in segs:
        pts += _cubic(p0, p1, p2, p3, 28)[:-1]
    out = []
    for x, y in pts:
        out.append((cx - w / 2 + x * w, cy - h / 2 + y * h))
    return out


def play_triangle(cx: float, cy: float, w: float, h: float):
    """불꽃 안을 뚫는 재생(플레이) 삼각형."""
    pts = [
        (cx - w * 0.20, cy - h * 0.30),
        (cx - w * 0.20, cy + h * 0.30),
        (cx + w * 0.30, cy),
    ]
    return pts


def linear_gradient(size: int, c1, c2, angle_deg: float = 135.0) -> Image.Image:
    """c1 -> c2 대각선 그라데이션 이미지."""
    img = Image.new("RGB", (size, size))
    px = img.load()
    ang = math.radians(angle_deg)
    dx, dy = math.cos(ang), math.sin(ang)
    for y in range(size):
        for x in range(size):
            t = ((x / (size - 1)) * dx + (y / (size - 1)) * dy)
            t = max(0.0, min(1.0, (t + abs(dx) * 0 + abs(dy) * 0) / (abs(dx) + abs(dy))))
            r = int(c1[0] + (c2[0] - c1[0]) * t)
            g = int(c1[1] + (c2[1] - c1[1]) * t)
            b = int(c1[2] + (c2[2] - c1[2]) * t)
            px[x, y] = (r, g, b)
    return img


def draw_shape(size: int, flame_scale: float, with_bg: bool, rounded_bg: bool, bg_gradient: Image.Image | None = None) -> Image.Image:
    """size×size 아이콘 이미지를 그린다."""
    S = size * 2  # 슈퍼샘플링
    if with_bg:
        bg = (bg_gradient or linear_gradient(256, CORAL_LIGHT, CORAL_DEEP)).resize((S, S), Image.LANCZOS).convert("RGBA")
        if rounded_bg:
            mask = Image.new("L", (S, S), 0)
            md = ImageDraw.Draw(mask)
            radius = int(S * 0.22)
            md.rounded_rectangle([0, 0, S - 1, S - 1], radius=radius, fill=255)
            bg.putalpha(mask)
        img = bg
    else:
        img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    # 불꽃 실루엣 (흰색)
    fw = S * 0.72 * flame_scale
    fh = S * 0.80 * flame_scale
    cx, cy = S * 0.5, S * 0.50
    mask = Image.new("L", (S, S), 0)
    md = ImageDraw.Draw(mask)
    md.polygon(flame_polygon(cx, cy, fw, fh), fill=255)
    # 안쪽 재생 삼각형 뚫기 (약간 둥글게 보이도록 살짝 축소)
    md.polygon(play_triangle(cx + S * 0.035 * flame_scale, cy + S * 0.11 * flame_scale, fw, fh), fill=0)
    # 부드러운 가장자리
    mask = mask.filter(ImageFilter.GaussianBlur(S * 0.004))
    white_layer = Image.new("RGBA", (S, S), WHITE + (255,))
    img = Image.composite(white_layer, img, mask)

    # 살짝 아래 그림자 (입체감)
    return img.resize((size, size), Image.LANCZOS)


def save_all():
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    fg_sizes = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

    bg_grad = linear_gradient(256, CORAL_LIGHT, CORAL_DEEP, angle_deg=135)

    for dpi, px in sizes.items():
        d = RES / f"mipmap-{dpi}"
        d.mkdir(parents=True, exist_ok=True)
        # 둥근 사각형 레거시 아이콘
        icon = draw_shape(px, 0.78, True, True, bg_grad)
        icon.save(d / "ic_launcher.png")
        # 라운드(원형) 아이콘
        S = px * 2
        bg = bg_grad.resize((S, S), Image.LANCZOS).convert("RGBA")
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, S - 1, S - 1], fill=255)
        bg.putalpha(mask)
        round_icon = draw_shape(px, 0.74, False, False)  # shape only
        # draw_shape(with_bg=False) 은 흰 실루엣만 담고 있으므로 합성
        base = bg.resize((px, px), Image.LANCZOS)
        base.alpha_composite(round_icon)
        base.save(d / "ic_launcher_round.png")

    for dpi, px in fg_sizes.items():
        d = RES / f"mipmap-{dpi}"
        d.mkdir(parents=True, exist_ok=True)
        # 어댑티브 전경: 전체 108dp 중 중앙 66dp 안전영역 → 실루엣을 0.66 비율로
        fg = draw_shape(px, 0.66, False, False)
        fg.save(d / "ic_launcher_foreground.png")

    # 헤더용 로고 (48dp)
    for dpi, px in sizes.items():
        d = RES / f"drawable-{dpi}"
        d.mkdir(parents=True, exist_ok=True)
        logo = draw_shape(px, 0.80, True, True, bg_grad)
        logo.save(d / "ic_brand_logo.png")

    # 미리보기 (여러 크기)
    preview = Image.new("RGBA", (720, 260), (250, 246, 242, 255))
    x = 24
    for s in (192, 144, 96, 72, 48):
        ic = draw_shape(s, 0.78, True, True, bg_grad)
        preview.alpha_composite(ic, (x, 30))
        x += s + 22
    preview.save(ROOT / "design" / "icon_preview.png")
    print("icons written")


if __name__ == "__main__":
    save_all()
