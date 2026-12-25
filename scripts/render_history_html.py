#!/usr/bin/env python3
"""Markdown -> rich offline HTML dashboard renderer for history/ logs and INDEX.md.

Uses shared engine `scripts/html_core.py` and offline assets under `history/assets/`.
Zero external CDN dependencies, zero LLM tokens required on updates.

Usage:
  python3 scripts/render_history_html.py          # render all history/*.md + history/index.html
  python3 scripts/render_history_html.py --check  # exit 1 if any history HTML/asset is missing or stale
"""

import argparse
import html
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import html_core as core  # noqa: E402

HISTORY_DIR = Path("history")
INDEX_MD = HISTORY_DIR / "INDEX.md"
INDEX_HTML = HISTORY_DIR / "index.html"
ASSET_CSS = HISTORY_DIR / "assets/common.css"
ASSET_JS = HISTORY_DIR / "assets/common.js"
FOOTER = "Auto-generated from Markdown logs by <code>scripts/render_history_html.py</code> (offline, dark-default)"

BASE_NAV = [
    ("index", "index.html", "History Hub"),
    "|",
    ("state", "../state/index.html", "State Hub ↗"),
    ("call_tree", "../state/call_tree.html", "Call Tree"),
    ("registry", "../state/registry.html", "Registry"),
    ("review", "../state/review_report.html", "Review Report"),
]


def parse_bullets(lines):
    data = {}
    for ln in lines:
        m = re.match(r"^-\s*\*\*([^*]+?):\*\*\s*(.*)$", ln.strip())
        if m:
            data[m.group(1).strip()] = core.strip_md(m.group(2))
    return data


def extract_metric_kpis(sections):
    """Extract compact KPI cards strictly from nested bullets under '**핵심 지표:**'."""
    kpis = []
    for s in sections:
        if "수행 결과" not in s["title"]:
            continue
        in_metrics = False
        for ln in s["lines"]:
            stripped = ln.strip()
            if "**핵심 지표:**" in stripped:
                in_metrics = True
                continue
            if not in_metrics:
                continue
            if ln.startswith("- ") and "**핵심 지표:**" not in ln:
                break
            m = re.match(r"^\s*-\s*([^:]+):\s*(.*)$", ln)
            if not m:
                continue
            label = core.strip_md(m.group(1)).strip()
            val_raw = core.strip_md(m.group(2)).strip()
            if "빌드/테스트" in label or "계층 분류" in label or val_raw.startswith("N/A"):
                continue
            nums = re.findall(r"\d+", val_raw)
            if not nums:
                continue
            # Prefer concise display value for pairs like "7개 / 21개" -> "7 / 21"
            if "/" in val_raw and len(nums) >= 2 and ("파일" in label or "테이블" in label):
                display_val = f"{nums[0]} / {nums[1]}"
            else:
                display_val = nums[0]
            tone = "primary"
            if "순환" in label and nums[0] == "0":
                tone = "ok"
            elif "확인 필요" in label or "에스컬레이션" in label:
                tone = "warn"
            elif "[EX-*]" in label:
                tone = "purple"
            kpis.append({"label": html.escape(label), "value": display_val, "sub": val_raw[:48], "tone": tone})
    return kpis[:6]


def render_log_page(md_path: Path):
    raw = md_path.read_bytes()
    digest = core.sha256_12(raw)
    mtime = core.format_mtime_kst(md_path)
    doc = core.parse_markdown_sections(raw.decode("utf-8"))
    sections = doc["sections"]

    meta = {}
    for s in sections:
        if "메타" in s["title"]:
            meta = parse_bullets(s["lines"])
            break

    stage = meta.get("수행 단계 (stage)", md_path.stem)
    agent = meta.get("투입 Agent", "-")
    run_type = meta.get("실행 유형 (자동 추론)", meta.get("실행 유형", "-")).split()[0]
    status = meta.get("결과 상태", "DONE").split()[0]
    ts = meta.get("실행 일시 (KST)", mtime)
    prev = meta.get("이전 참조 이력 (자동 조회)", meta.get("이전 참조 이력", "none"))

    status_cls = "ok" if status in {"DONE", "PASS"} else ("danger" if status == "FAIL" else "warn")

    hero = core.hero_html(
        f"Execution Report — <code>{html.escape(stage)}</code>",
        f"원본 로그: <code>history/{html.escape(md_path.name)}</code> 기반 자동 생성 대시보드",
        badges=[
            (f"상태: {status}", status_cls),
            (f"유형: {run_type}", ""),
            (f"Agent: {agent}", ""),
        ],
        meta_rows=[
            ("실행 일시", html.escape(ts)),
            ("이전 이력", html.escape(prev)),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", f'<a href="{html.escape(md_path.name)}">{html.escape(md_path.name)}</a>'),
        ],
    )

    kpis = extract_metric_kpis(sections)
    kpi_html = core.kpi_grid_html(kpis) if kpis else ""

    toc = core.quick_toc_html(sections)
    quick_links = (
        '<section class="card">'
        '<h2>연관 SSOT 대시보드 바로가기</h2>'
        '<div style="display:flex;flex-wrap:wrap;gap:8px;">'
        '<a class="btn primary" href="../state/call_tree.html">Call Tree</a>'
        '<a class="btn" href="../state/registry.html">Registry</a>'
        '<a class="btn" href="../state/mapper_requests.html">Mapper Requests</a>'
        '<a class="btn" href="../state/review_report.html">Review Report</a>'
        '<a class="btn" href="./index.html">전체 실행 이력</a>'
        '</div></section>'
    )

    rendered_sections = []
    any_mermaid = False
    for sec in sections:
        body, has_m = core.render_blocks(sec["lines"])
        if has_m:
            any_mermaid = True
        rendered_sections.append(
            f'<section class="card" id="{sec["id"]}">'
            f'<h2>{core.render_inline(sec["title"])}</h2>'
            f"{body}</section>"
        )

    nav = BASE_NAV + [("raw", md_path.name, "Raw .md")]
    page_html = core.wrap_page(
        title=f"{md_path.stem} — cpp_to_java history",
        brand="cpp_to_java · history",
        nav_links=nav,
        active_key="",
        meta_comment=f"source_sha256:{digest} source:history/{md_path.name} renderer:v2",
        body_html=hero + kpi_html + toc + "".join(rendered_sections) + quick_links,
        asset_prefix="./assets",
        mermaid_path="../state/assets/mermaid.min.js" if any_mermaid else "",
        footer_note=FOOTER,
    )
    return digest, page_html


def render_index_page():
    raw = INDEX_MD.read_bytes()
    digest = core.sha256_12(raw)
    mtime = core.format_mtime_kst(INDEX_MD)
    doc = core.parse_markdown_sections(raw.decode("utf-8"))
    headers, rows = core.extract_first_table(doc["preamble"] + sum((s["lines"] for s in doc["sections"]), []))
    headers = headers or ["실행 일시 (KST)", "단계", "Agent", "유형", "결과", "입력 모드 / 경로", "이전 이력", "로그 (.md)", "리포트 (.html)"]

    cnt_done = sum(1 for r in rows if len(r) > 4 and ("DONE" in r[4].upper() or "PASS" in r[4].upper()))
    cnt_fail = sum(1 for r in rows if len(r) > 4 and "FAIL" in r[4].upper())
    cnt_rerun = sum(1 for r in rows if len(r) > 3 and any(t in r[3].upper() for t in ("RERUN", "PARTIAL", "FIX")))

    hero = core.hero_html(
        "Execution History Hub — <code>history/INDEX.md</code>",
        "Phase / Gate / 비교 검증 실행 이력 타임라인 및 오프라인 HTML 리포트 허브",
        badges=[
            (f"총 실행: {len(rows)}회", "ok" if rows else "warn"),
            ("Dark/Light 테마 지원", ""),
        ],
        meta_rows=[
            ("최종 수정", html.escape(mtime[:19] + " KST")),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", '<a href="INDEX.md">INDEX.md 보기</a>'),
        ],
    )

    kpis = core.kpi_grid_html(
        [
            {"label": "누적 실행 횟수", "value": len(rows), "sub": "Phase / Gate 전체", "tone": "primary"},
            {"label": "DONE / PASS", "value": cnt_done, "sub": "정상 완료 건수", "tone": "ok"},
            {"label": "FAIL", "value": cnt_fail, "sub": "반려/재검증 필요", "tone": "danger" if cnt_fail else ""},
            {"label": "재수행 (RERUN/PARTIAL/FIX)", "value": cnt_rerun, "sub": "혼합·보완 실행", "tone": "warn"},
        ]
    )

    tbl_html = core.render_table(
        headers,
        rows,
        sticky_first=True,
        chips=[("전체", "ALL"), ("DONE/PASS", "DONE|PASS"), ("FAIL", "FAIL"), ("NEW", "NEW"), ("RERUN/PARTIAL", "RERUN|PARTIAL|FIX")],
        empty_title="아직 기록된 실행 이력이 없습니다",
        empty_desc="docs/example/GUIDE.md 또는 /phase 스킬 실행 시 자동으로 이곳에 누적됩니다.",
    )
    body = hero + kpis + f'<section class="card"><h2>누적 실행 이력 <small>{len(rows)}건</small></h2>{tbl_html}</section>'
    page_html = core.wrap_page(
        title="History Hub — cpp_to_java",
        brand="cpp_to_java · history",
        nav_links=BASE_NAV,
        active_key="index",
        meta_comment=f"source_sha256:{digest} source:history/INDEX.md renderer:v2",
        body_html=body,
        asset_prefix="./assets",
        footer_note=FOOTER,
    )
    return digest, page_html


def main():
    parser = argparse.ArgumentParser(description="Render history/*.md and INDEX.md to rich offline HTML.")
    parser.add_argument("--check", action="store_true", help="Exit 1 if any history HTML or asset is missing/stale.")
    args = parser.parse_args()

    stale = []
    if args.check:
        for asset in (ASSET_CSS, ASSET_JS):
            if not asset.is_file():
                stale.append(f"MISSING: {asset}")

    log_mds = sorted(
        p for p in HISTORY_DIR.glob("*.md")
        if p.name not in {"INDEX.md", "_template.md"}
    )

    generated = []
    for md_path in log_mds:
        html_path = md_path.with_suffix(".html")
        digest, page_html = render_log_page(md_path)
        if args.check:
            if not html_path.is_file():
                stale.append(f"MISSING: {html_path}")
            else:
                existing = html_path.read_text(encoding="utf-8", errors="ignore")
                if f"source_sha256:{digest}" not in existing or "renderer:v2" not in existing:
                    stale.append(f"STALE:   {html_path} (expected {digest})")
        else:
            html_path.write_text(page_html, encoding="utf-8")
            generated.append(str(html_path))

    if INDEX_MD.is_file():
        digest, idx_html = render_index_page()
        if args.check:
            if not INDEX_HTML.is_file():
                stale.append(f"MISSING: {INDEX_HTML}")
            else:
                existing = INDEX_HTML.read_text(encoding="utf-8", errors="ignore")
                if f"source_sha256:{digest}" not in existing or "renderer:v2" not in existing:
                    stale.append(f"STALE:   {INDEX_HTML} (expected {digest})")
        else:
            INDEX_HTML.write_text(idx_html, encoding="utf-8")
            generated.append(str(INDEX_HTML))

    if args.check:
        if stale:
            print("[FAIL] history HTML 동기화 누락:")
            for s in stale:
                print(f"  - {s}")
            print("실행: python3 scripts/render_history_html.py")
            sys.exit(1)
        print(f"[PASS] history/*.html {len(log_mds) + 1}개 및 공용 assets 모두 최신 상태입니다.")
        return

    print(f"[DONE] Generated {len(generated)} rich HTML files in history/:")
    for g in generated:
        print(f"  - {g}")


if __name__ == "__main__":
    main()
