#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""카테고리 오분류 보정 규칙표 (영상 단위, 보수적).

기본값은 항상 채널 카테고리(channels.json)를 유지한다.
제목·채널명이 아주 분명한 경우에만 아래 표의 규칙으로 카테고리를 보정하고,
어느 규칙에도 해당하지 않거나 애매하면 보정하지 않는다.

각 규칙은 source_categories(이 채널 카테고리일 때만),
channel_pattern(채널명), title_all(모두 만족), title_any(하나 이상 만족) 조건을
가진다. 조건이 하나도 없는 규칙은 적용하지 않는다.
"""
from __future__ import annotations

import re
from dataclasses import dataclass
from typing import Optional, Tuple


@dataclass(frozen=True)
class CategoryRule:
    rule_id: str
    description: str
    target: str  # 보정 후 카테고리
    source_categories: frozenset[str]  # 빈 집합이면 채널 카테고리 제한 없음
    channel_pattern: Optional[re.Pattern[str]] = None  # 채널명 search
    title_all: Tuple[re.Pattern[str], ...] = ()  # 제목에 모두 있어야 함
    title_any: Tuple[re.Pattern[str], ...] = ()  # 제목에 하나 이상 있어야 함 (빈 = 조건 없음)


CATEGORY_RULES: Tuple[CategoryRule, ...] = (
    CategoryRule(
        rule_id="movie_review",
        description=(
            "영화가 아닌 채널이어도 제목에 영화/영화 제목 키워드와 "
            "리뷰·예고편·티저·해석 같은 영화 콘텐츠 신호가 함께 있으면 영화"
        ),
        target="영화",
        source_categories=frozenset({"먹방·일상", "예능·토크", "이슈·정보", "여행", "게임", "스포츠·기타"}),
        channel_pattern=None,
        title_all=(
            re.compile(r"어벤져스|마블|둠스데이|스파이더맨|아이언맨|캡틴 아메리카|\bMCU\b|영화"),
            re.compile(r"리뷰|예고편|티저|해석|결말|쿠키영상|스포일러"),
        ),
    ),
    CategoryRule(
        rule_id="broadcast_drama",
        description=(
            "방송사 드라마 채널(KBS Drama·MBCdrama·SBS Drama·tvN DRAMA)의 "
            "제목에 드라마·선공개·회차(41화 등)·예고가 있으면 드라마"
        ),
        target="드라마",
        source_categories=frozenset({"예능·토크"}),
        channel_pattern=re.compile(r"(?:KBS Drama|MBC\s*drama|SBS Drama|tvN DRAMA)", re.I),
        title_any=(
            re.compile(r"드라마"),
            re.compile(r"선공개"),
            re.compile(r"\d{1,3}화"),
            re.compile(r"예고"),
            re.compile(r"EP\.?\s*\d+", re.I),
        ),
    ),
    CategoryRule(
        rule_id="kids_channel",
        description="핑크퐁·뽀로로 같은 유아 채널이 스포츠·기타로 묶여 있으면 키즈",
        target="키즈",
        source_categories=frozenset({"스포츠·기타", "예능·토크", "먹방·일상"}),
        channel_pattern=re.compile(r"^(?:핑크퐁|뽀로로)"),
    ),
    CategoryRule(
        rule_id="recipe_title",
        description=(
            "요리·레시피·셰프 계열 채널명인데 먹방·일상 등으로 묶인 채널의 영상 제목에 "
            "레시피·만드는 법 같은 조리법 신호와 음식 신호가 함께 있으면 요리"
        ),
        target="요리",
        source_categories=frozenset({"먹방·일상", "예능·토크", "이슈·정보", "스포츠·기타"}),
        channel_pattern=re.compile(r"(?:요리|레시피|셰프|쿡|베이킹|집밥|주방|조리)"),
        title_all=(
            re.compile(r"레시피|만드는\s*법|만들기|끓이는\s*법|굽는\s*법|조리법|황금\s*비율"),
            re.compile(
                r"요리|반찬|국|찌개|탕|빵|케이크|쿠키|소스|양념|밥|면|고기|생선|채소|김치|"
                r"디저트|간식|도시락|재료|밀프렙|집밥"
            ),
        ),
    ),
)


def classify_category(title: str, channel_name: str, channel_category: str) -> Tuple[str, str]:
    """영상 하나의 (카테고리, categorySource)를 돌려준다.

    - 규칙에 맞으면 (보정 카테고리, "rule")
    - 아니면 (채널 카테고리 그대로, "channel")
    """
    base = (channel_category or "").strip()
    t = (title or "").strip()
    c = (channel_name or "").strip()
    for rule in CATEGORY_RULES:
        # 조건이 하나도 없는 규칙은 무시한다
        if rule.channel_pattern is None and not rule.title_all and not rule.title_any:
            continue
        if rule.source_categories and base not in rule.source_categories:
            continue
        if rule.channel_pattern is not None and not rule.channel_pattern.search(c):
            continue
        if rule.title_all and not all(p.search(t) for p in rule.title_all):
            continue
        if rule.title_any and not any(p.search(t) for p in rule.title_any):
            continue
        return rule.target, "rule"
    return base, "channel"
