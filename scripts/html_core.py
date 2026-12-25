#!/usr/bin/env python3
"""Shared pure-stdlib Markdown -> rich offline HTML engine for docs/ and history/.

Zero external dependencies or CDN URLs.
"""

import datetime
import hashlib
import html
import re
from pathlib import Path

INTERNAL_MD_LINKS = {
    "call_tree.md": "call_tree.html",
    "registry.md": "registry.html",
    "mapper_requests.md": "mapper_requests.html",
    "review_report.md": "review_report.html",
    "INDEX.md": "index.html",
}

BADGE_PATTERNS = [
    (r"^\[EX-PERF\]$", "t-ex"),
    (r"^\[EX-DYN\]$", "t-lv4"),
    (r"^\[EX-TX\]$", "t-tx"),
    (r"^\[EX-DBFUNC\]$", "t-info"),
    (r"^\[EX-DEAD\]$", "t-lv1"),
    (r"^1Lv$", "t-lv1"),
    (r"^2Lv$", "t-lv2"),
    (r"^3Lv$", "t-lv3"),
    (r"^4Lv$", "t-lv4"),
    (r"^(PASS|DONE|해결|VALID|검증)$", "t-ok"),
    (r"^(FAIL|REJECTED|ERROR)$", "t-ex"),
    (r"^(PENDING|OPEN|확인 필요|미해결|BLOCKED)$", "t-hold"),
    (r"^(NEW|초기화|분석|신규|개발)$", "t-info"),
    (r"^(RERUN|PARTIAL|FIX|변경)$", "t-tx"),
    (r"^(유지)$", "t-lv1"),
    (r"^(미존재|미존재 후보)$", "t-ex"),
]


def sha256_12(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()[:12]


def format_mtime_kst(path: Path) -> str:
    kst = datetime.timezone(datetime.timedelta(hours=9))
    dt = datetime.datetime.fromtimestamp(path.stat().st_mtime, tz=kst)
    return dt.strftime("%Y-%m-%d %H:%M:%S +09:00")


def slugify(text: str, idx: int = 0) -> str:
    s = re.sub(r"[`*_]", "", text).strip().lower()
    s = re.sub(r"[^a-z0-9가-힣]+", "-", s).strip("-")
    return s or f"sec-{idx}"


def strip_md(text: str) -> str:
    text = re.sub(r"<!--.*?-->", "", text)
    text = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", text)
    text = re.sub(r"`([^`]*)`", lambda m: m.group(1), text)
    text = re.sub(r"\*\*([^*]+)\*\*", r"\1", text)
    return text.strip()


def classify_badge(token: str):
    t = token.strip()
    for pat, cls in BADGE_PATTERNS:
        if re.match(pat, t, re.I):
            return cls
    return None


def render_inline(text: str, auto_badge: bool = False, extra_md_map=None) -> str:
    code_spans = []
    md_map = dict(INTERNAL_MD_LINKS)
    if extra_md_map:
        md_map.update(extra_md_map)

    def stash_code(m):
        inner = m.group(1)
        if auto_badge:
            cls = classify_badge(inner)
            if cls:
                code_spans.append(f'<span class="tag {cls}">{html.escape(inner)}</span>')
                return f"\x00CODE{len(code_spans) - 1}\x00"
        code_spans.append(f"<code>{html.escape(inner)}</code>")
        return f"\x00CODE{len(code_spans) - 1}\x00"

    text = re.sub(r"`([^`]+)`", stash_code, text)
    text = re.sub(r"<!--.*?-->", "", text)
    text = html.escape(text, quote=False)

    def replace_link(m):
        label = m.group(1)
        url = html.unescape(m.group(2))
        clean_url = url[2:] if url.startswith("./") else url
        if clean_url in md_map:
            url = md_map[clean_url]
        return f'<a href="{html.escape(url, quote=True)}">{label}</a>'

    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", replace_link, text)
    text = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"(?<!\*)\*([^*\n]+)\*(?!\*)", r"<em>\1</em>", text)

    if auto_badge:
        plain_stripped = re.sub(r"<[^>]+>", "", text).strip()
        if "\x00CODE" not in text and plain_stripped:
            cls = classify_badge(plain_stripped)
            if cls:
                text = f'<span class="tag {cls}">{text}</span>'

    for idx, span in enumerate(code_spans):
        text = text.replace(f"\x00CODE{idx}\x00", span)
    return text


def split_table_row(line: str):
    stripped = line.strip()
    if stripped.startswith("|"):
        stripped = stripped[1:]
    if stripped.endswith("|") and not stripped.endswith(r"\|"):
        stripped = stripped[:-1]
    cells = re.split(r"(?<!\\)\|", stripped)
    return [c.strip().replace(r"\|", "|") for c in cells]


def is_table_sep(line: str) -> bool:
    s = line.strip()
    if "|" not in s:
        return False
    cells = split_table_row(s)
    return bool(cells) and all(re.match(r"^:?-{2,}:?$", c.replace(" ", "")) for c in cells)


def parse_markdown_sections(md_text: str):
    """Split Markdown into top-level doc metadata + list of ## sections.

    Returns dict:
      title: str
      preamble: list[str]
      sections: list[{title: str, id: str, lines: list[str]}]
    """
    lines = md_text.splitlines()
    title = ""
    preamble = []
    sections = []
    current = None
    in_fence = False

    for raw in lines:
        s = raw.strip()
        if s.startswith("```"):
            in_fence = not in_fence
        if not in_fence and not title and re.match(r"^#\s+", s):
            title = re.sub(r"^#\s+", "", s).strip()
            continue
        if not in_fence and re.match(r"^##\s+", s):
            sec_title = re.sub(r"^##\s+", "", s).strip()
            current = {"title": sec_title, "id": slugify(sec_title, len(sections) + 1), "lines": []}
            sections.append(current)
            continue
        if current is None:
            preamble.append(raw)
        else:
            current["lines"].append(raw)

    return {"title": title, "preamble": preamble, "sections": sections}


def extract_first_table(lines):
    """Return (headers, rows) for the first GFM table in lines, or (None, [])."""
    n = len(lines)
    i = 0
    while i < n:
        if "|" in lines[i] and i + 1 < n and is_table_sep(lines[i + 1]):
            headers = split_table_row(lines[i])
            i += 2
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rline = lines[i].strip()
                if not re.match(r"^\|\s*<!--.*-->\s*\|", rline):
                    rows.append(split_table_row(rline))
                i += 1
            return headers, rows
        i += 1
    return None, []


def render_table(
    headers,
    rows,
    *,
    search=True,
    chips=None,
    sticky_first=False,
    empty_title="등록된 항목이 없습니다",
    empty_desc="후속 Phase 실행 시 이곳에 자동으로 표시됩니다.",
    extra_md_map=None,
):
    if not rows:
        thead = "".join(f"<th>{render_inline(h)}</th>" for h in headers)
        return (
            f'<div class="table-wrap"><table><thead><tr>{thead}</tr></thead><tbody></tbody></table></div>'
            f'<div class="empty-state"><strong>{html.escape(empty_title)}</strong>'
            f'{html.escape(empty_desc)}</div>'
        )

    controls = ""
    if (search and len(rows) >= 3) or chips:
        chip_html = ""
        if chips:
            btns = []
            for idx, (label, val) in enumerate(chips):
                active = " active" if idx == 0 else ""
                btns.append(
                    f'<button type="button" class="chip{active}" '
                    f'data-filter="{html.escape(val, quote=True)}">{html.escape(label)}</button>'
                )
            chip_html = f'<div class="chip-group">{"".join(btns)}</div>'
        search_html = (
            '<input type="search" class="table-filter-input" placeholder="표 내 검색..." />'
            if search
            else ""
        )
        controls = (
            f'<div class="table-controls">{chip_html}'
            f'<div style="display:flex;align-items:center;gap:8px;">{search_html}'
            f'<span class="row-count">{len(rows)} / {len(rows)} 표시</span></div></div>'
        )

    cls = ' class="sticky-first"' if sticky_first else ""
    thead = "".join(f"<th>{render_inline(h)}</th>" for h in headers)
    tbody_rows = []
    for r in rows:
        padded = r + [""] * max(0, len(headers) - len(r))
        tds = "".join(
            f"<td>{render_inline(c, auto_badge=True, extra_md_map=extra_md_map)}</td>"
            for c in padded[: len(headers)]
        )
        tbody_rows.append(f"<tr>{tds}</tr>")
    return (
        f"{controls}"
        f'<div class="table-wrap"><table{cls}><thead><tr>{thead}</tr></thead>'
        f'<tbody>{"".join(tbody_rows)}</tbody></table></div>'
    )


def render_blocks(lines, *, table_opts=None, extra_md_map=None):
    """Render Markdown lines into clean HTML blocks.

    Returns (html_str, has_mermaid).
    """
    out = []
    i = 0
    n = len(lines)
    has_mermaid = False
    tbl_idx = 0
    table_opts = table_opts or {}

    while i < n:
        raw = lines[i]
        stripped = raw.strip()

        if not stripped or re.match(r"^<!--.*-->$", stripped):
            i += 1
            continue

        fence = re.match(r"^```(\w*)", stripped)
        if fence:
            lang = fence.group(1) or "text"
            code_lines = []
            i += 1
            while i < n and not lines[i].strip().startswith("```"):
                code_lines.append(lines[i])
                i += 1
            if i < n:
                i += 1
            if lang.lower() == "mermaid":
                has_mermaid = True
                out.append(f'<div class="mermaid-card"><pre class="mermaid">{html.escape(chr(10).join(code_lines))}</pre></div>')
            else:
                out.append(
                    f'<div class="code-block"><div class="code-lang">{html.escape(lang)}</div>'
                    f'<pre>{html.escape(chr(10).join(code_lines))}</pre></div>'
                )
            continue

        if re.match(r"^-{3,}$", stripped) or re.match(r"^\*{3,}$", stripped):
            i += 1
            continue

        hm = re.match(r"^(#{3,4})\s+(.+)$", stripped)
        if hm:
            lvl = len(hm.group(1))
            out.append(f"<h{lvl}>{render_inline(hm.group(2).strip(), auto_badge=True, extra_md_map=extra_md_map)}</h{lvl}>")
            i += 1
            continue

        if stripped.startswith(">"):
            bq = []
            while i < n and lines[i].strip().startswith(">"):
                bq.append(re.sub(r"^>\s?", "", lines[i].strip()))
                i += 1
            out.append(
                "<blockquote>"
                + "".join(f"<p>{render_inline(x, extra_md_map=extra_md_map)}</p>" for x in bq if x.strip())
                + "</blockquote>"
            )
            continue

        if "|" in raw and i + 1 < n and is_table_sep(lines[i + 1]):
            headers = split_table_row(raw)
            i += 2
            rows = []
            while i < n and lines[i].strip().startswith("|"):
                rline = lines[i].strip()
                if not re.match(r"^\|\s*<!--.*-->\s*\|", rline):
                    rows.append(split_table_row(rline))
                i += 1
            opts = table_opts.get(tbl_idx, {})
            tbl_idx += 1
            out.append(render_table(headers, rows, extra_md_map=extra_md_map, **opts))
            continue

        if re.match(r"^[-*]\s+", stripped):
            items = []
            while i < n and re.match(r"^\s*[-*]\s+", lines[i]):
                item_txt = re.sub(r"^\s*[-*]\s+", "", lines[i]).strip()
                tm = re.match(r"^\[([ xX])\]\s+(.*)$", item_txt)
                if tm:
                    checked = "checked" if tm.group(1).lower() == "x" else ""
                    items.append(
                        f'<li class="task"><input type="checkbox" disabled {checked} />'
                        f'{render_inline(tm.group(2), auto_badge=True, extra_md_map=extra_md_map)}</li>'
                    )
                else:
                    items.append(f"<li>{render_inline(item_txt, auto_badge=True, extra_md_map=extra_md_map)}</li>")
                i += 1
            out.append("<ul>" + "".join(items) + "</ul>")
            continue

        if re.match(r"^\d+\.\s+", stripped):
            items = []
            while i < n and re.match(r"^\s*\d+\.\s+", lines[i]):
                item_txt = re.sub(r"^\s*\d+\.\s+", "", lines[i]).strip()
                items.append(f"<li>{render_inline(item_txt, auto_badge=True, extra_md_map=extra_md_map)}</li>")
                i += 1
            out.append("<ol>" + "".join(items) + "</ol>")
            continue

        para = [stripped]
        i += 1
        while (
            i < n
            and lines[i].strip()
            and not lines[i].strip().startswith(("#", ">", "```", "|", "- ", "* ", "---"))
            and not re.match(r"^\d+\.\s+", lines[i].strip())
        ):
            para.append(lines[i].strip())
            i += 1
        out.append(f"<p>{render_inline(' '.join(para), extra_md_map=extra_md_map)}</p>")

    return "\n".join(out), has_mermaid


def hero_html(title: str, subtitle: str, badges=None, meta_rows=None) -> str:
    badge_html = ""
    if badges:
        items = [
            f'<span class="hbadge {html.escape(cls)}">{html.escape(lbl)}</span>'
            for lbl, cls in badges
        ]
        badge_html = f'<div class="badges">{"".join(items)}</div>'
    meta_html = ""
    if meta_rows:
        rows = [
            f"<div><span>{html.escape(k)}</span><strong>{v}</strong></div>"
            for k, v in meta_rows
        ]
        meta_html = f'<div class="meta-box">{"".join(rows)}</div>'
    return (
        '<header class="hero"><div class="hero-top">'
        f"<div><h1>{title}</h1><p>{subtitle}</p>{badge_html}</div>"
        f"{meta_html}</div></header>"
    )


def kpi_grid_html(kpis) -> str:
    cards = []
    for k in kpis:
        cls = f' {k.get("tone", "")}'.rstrip()
        sub = f'<div class="sub">{html.escape(k["sub"])}</div>' if k.get("sub") else ""
        cards.append(
            f'<div class="kpi{cls}">'
            f'<div class="label">{k["label"]}</div>'
            f'<div class="value">{html.escape(str(k["value"]))}</div>'
            f"{sub}</div>"
        )
    return f'<div class="kpi-grid">{"".join(cards)}</div>'


def bar_chart_card_html(title: str, subtitle: str, items, hint: str = "") -> str:
    max_val = max((v for _, v, _ in items), default=1) or 1
    rows = []
    for label, val, color in items:
        pct = round((val / max_val) * 100, 1) if max_val > 0 else 0
        rows.append(
            f'<div class="bar-row">'
            f"<span>{label}</span>"
            f'<div class="bar-track"><div class="bar-fill" style="width:{pct}%;background:{color}"></div></div>'
            f'<span class="bar-count">{val}</span>'
            f"</div>"
        )
    hint_html = f'<p class="card-hint">{hint}</p>' if hint else ""
    return (
        f'<section class="card"><h2>{title} <small>{html.escape(subtitle)}</small></h2>'
        f'{"".join(rows)}{hint_html}</section>'
    )


def quick_toc_html(sections) -> str:
    links = [
        f'<a href="#{s["id"]}">{html.escape(strip_md(s["title"]))}</a>'
        for s in sections
    ]
    return f'<div class="toc-bar"><span class="toc-label">목차</span>{"".join(links)}</div>'


def build_topbar(brand: str, links, active_key: str) -> str:
    items = []
    for item in links:
        if item == "|":
            items.append('<span class="nav-sep">|</span>')
            continue
        key, href, label = item
        cls = ' class="active"' if key == active_key else ""
        items.append(f'<a href="{html.escape(href, quote=True)}"{cls}>{html.escape(label)}</a>')
    return (
        '<nav class="topbar"><div class="topbar-inner">'
        f'<span class="brand">{html.escape(brand)}</span>'
        f'{"".join(items)}'
        '<button type="button" id="theme-toggle" class="theme-toggle" aria-label="Switch theme">☀ Light</button>'
        "</div></nav>"
    )


def wrap_page(
    *,
    title: str,
    brand: str,
    nav_links,
    active_key: str,
    meta_comment: str,
    body_html: str,
    asset_prefix: str = "./assets",
    mermaid_path: str = "",
    footer_note: str = "",
) -> str:
    mermaid_tag = f'\n<script src="{html.escape(mermaid_path, quote=True)}"></script>' if mermaid_path else ""
    pre_paint = (
        '<script>try{if(localStorage.getItem("cpp_to_java_theme")==="light")'
        'document.documentElement.setAttribute("data-theme","light");}catch(e){}</script>'
    )
    return (
        f"<!DOCTYPE html>\n<!-- {meta_comment} -->\n"
        f'<html lang="ko" data-theme="dark">\n<head>\n<meta charset="UTF-8" />\n'
        f'<meta name="viewport" content="width=device-width, initial-scale=1.0" />\n'
        f"<title>{html.escape(title)}</title>\n"
        f"{pre_paint}\n"
        f'<link rel="stylesheet" href="{html.escape(asset_prefix, quote=True)}/common.css" />\n'
        f"</head>\n<body>\n"
        f"{build_topbar(brand, nav_links, active_key)}\n"
        f'<div class="container">\n{body_html}\n'
        f"<footer>{footer_note}</footer>\n"
        f"</div>{mermaid_tag}\n"
        f'<script src="{html.escape(asset_prefix, quote=True)}/common.js"></script>\n'
        f"</body>\n</html>\n"
    )
