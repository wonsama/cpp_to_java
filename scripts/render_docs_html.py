#!/usr/bin/env python3
"""Tailored Markdown -> rich offline HTML renderer for state/ SSOT files.

Uses shared engine `scripts/html_core.py` and offline assets under `state/assets/`.
Zero external CDN dependencies, zero LLM tokens required on updates.

Usage:
  python3 scripts/render_docs_html.py          # render/sync all 5 state/*.html files
  python3 scripts/render_docs_html.py --check  # exit 1 if any HTML/asset is missing or stale
"""

import argparse
import html
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import html_core as core  # noqa: E402

SSOT_DOCS = [
    ("call_tree", "state/call_tree.md", "state/call_tree.html", "Call Tree & Labeling"),
    ("registry", "state/registry.md", "state/registry.html", "Central Registry (1Lv)"),
    ("mapper_requests", "state/mapper_requests.md", "state/mapper_requests.html", "Mapper Requests Queue"),
    ("review_report", "state/review_report.md", "state/review_report.html", "Quality Gate Report"),
]

NAV_LINKS = [
    ("index", "index.html", "State Hub"),
    ("call_tree", "call_tree.html", "Call Tree"),
    ("registry", "registry.html", "Registry"),
    ("mapper_requests", "mapper_requests.html", "Mapper Requests"),
    ("review_report", "review_report.html", "Review Report"),
    "|",
    ("history", "../history/index.html", "History ↗"),
]

ASSET_CSS = Path("state/assets/common.css")
ASSET_JS = Path("state/assets/common.js")
ASSET_MERMAID = Path("state/assets/mermaid.min.js")
FOOTER = "Auto-generated from Markdown SSOT by <code>scripts/render_docs_html.py</code> (offline, dark-default)"


def first_int(text: str, default: int = 0) -> int:
    m = re.search(r"\d+", text or "")
    return int(m.group(0)) if m else default


def extract_meta_bullets(preamble_lines):
    meta = {}
    for ln in preamble_lines:
        m = re.match(r"^-\s*\*\*([^*]+?):\*\*\s*(.*)$", ln.strip())
        if m:
            meta[m.group(1).strip()] = core.strip_md(m.group(2))
    return meta


def section_num(title: str) -> str:
    m = re.match(r"^(\d+(?:\.\d+)?)\b", title.strip())
    return m.group(1) if m else ""


def render_call_tree(doc, md_rel, digest, mtime):
    meta = extract_meta_bullets(doc["preamble"])
    sections = doc["sections"]
    by_num = {section_num(s["title"]): s for s in sections}

    # Parse live counts from §2 (detail rows), §5 ([EX-*]), §7 (escalations)
    _, ct_rows = core.extract_first_table(by_num.get("2", {}).get("lines", []))
    lv_counts = {"1Lv": 0, "2Lv": 0, "3Lv": 0, "4Lv": 0}
    cycle_cnt = 0
    ex_holder_cnt = 0
    ex_tags = {"[EX-PERF]": 0, "[EX-DBFUNC]": 0, "[EX-TX]": 0, "[EX-DYN]": 0, "[EX-DEAD]": 0}
    hold_rows = 0
    for r in ct_rows:
        if len(r) > 5:
            for lv in lv_counts:
                if lv in r[5]:
                    lv_counts[lv] += 1
                    break
        if len(r) > 9 and r[9].strip().upper().startswith("Y"):
            cycle_cnt += 1
        if len(r) > 18:
            matched_any = False
            for tag in ex_tags:
                if tag in r[18]:
                    ex_tags[tag] += 1
                    matched_any = True
            if matched_any:
                ex_holder_cnt += 1
        if len(r) > 20 and "확인 필요" in r[20]:
            hold_rows += 1

    _, esc_rows = core.extract_first_table(by_num.get("7", {}).get("lines", []))
    _, tbl_rows = core.extract_first_table(by_num.get("6", {}).get("lines", [])[:30])
    _, seq_rows = core.extract_first_table(by_num.get("6", {}).get("lines", [])[10:])

    status_text = meta.get("상태", "DONE")
    status_cls = "ok" if "DONE" in status_text or "PASS" in status_text else "warn"
    mode_text = meta.get("분석 모드", "DML-Only")
    mode_short = "DML-Only Blind Mode" if "DML-Only" in mode_text else mode_text[:32]

    hero = core.hero_html(
        "Call Tree &amp; Labeling — <code>state/call_tree.md</code>",
        "Oracle PL/SQL → Java(MyBatis) 4계층 호출 구조, 예외 라벨, 역추론 스키마 및 에스컬레이션 기준선",
        badges=[
            (f"상태: {status_text.split('(')[0].strip()}", status_cls),
            (mode_short, "warn" if "DML-Only" in mode_short else ""),
            (f"Agent: {meta.get('담당 Agent', '01_analyzer_labeler')}", ""),
        ],
        meta_rows=[
            ("최종 갱신", html.escape(meta.get("최종 갱신", "-"))),
            ("파일 수정", html.escape(mtime[:19] + " KST")),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", '<a href="call_tree.md">call_tree.md 보기</a>'),
        ],
    )

    kpis = core.kpi_grid_html(
        [
            {"label": "분석 대상 프로시저/함수", "value": len(ct_rows), "sub": f"확인 필요 상태 {hold_rows}건", "tone": "primary"},
            {"label": "순환 호출 건수", "value": cycle_cnt, "sub": "DFS 위상 정렬 검증", "tone": "ok" if cycle_cnt == 0 else "danger"},
            {"label": "[EX-*] 보유 대상", "value": ex_holder_cnt, "sub": f"태그 총 {sum(ex_tags.values())}건", "tone": "purple"},
            {"label": "확인 필요 에스컬레이션", "value": len(esc_rows), "sub": "§7 에스컬레이션 목록", "tone": "warn"},
            {"label": "역추론 테이블 / 시퀀스", "value": f"{len(tbl_rows)} / {len(seq_rows)}", "sub": "§6 DML-Only 추론", "tone": "teal"},
        ]
    )

    charts = (
        '<div class="grid-2">'
        + core.bar_chart_card_html(
            "목표 계층 분포",
            f"총 {len(ct_rows)}개 대상",
            [
                ("<code>1Lv</code> (~Select/~Update)", lv_counts["1Lv"], "#64748b"),
                ("<code>2Lv</code> (~Proc/~Func)", lv_counts["2Lv"], "#14b8a6"),
                ("<code>3Lv</code> (~Facade)", lv_counts["3Lv"], "#3b82f6"),
                ("<code>4Lv</code> (~Orchestrator)", lv_counts["4Lv"], "#8b5cf6"),
            ],
        )
        + core.bar_chart_card_html(
            "<code>[EX-*]</code> 예외 라벨 분포",
            f"태그 총 {sum(ex_tags.values())}건",
            [
                ("<code>[EX-DBFUNC]</code>", ex_tags["[EX-DBFUNC]"], "#3b82f6"),
                ("<code>[EX-TX]</code>", ex_tags["[EX-TX]"], "#f59e0b"),
                ("<code>[EX-PERF]</code>", ex_tags["[EX-PERF]"], "#ef4444"),
                ("<code>[EX-DYN]</code>", ex_tags["[EX-DYN]"], "#a855f7"),
                ("<code>[EX-DEAD]</code> 확정", ex_tags["[EX-DEAD]"], "#94a3b8"),
            ],
        )
        + "</div>"
    )

    toc = core.quick_toc_html(sections)
    notice, _ = core.render_blocks([ln for ln in doc["preamble"] if ln.strip().startswith(">")])

    rendered_sections = []
    any_mermaid = False
    for sec in sections:
        sec_num = section_num(sec["title"])
        table_opts = {}
        if sec_num == "2":
            table_opts[0] = {
                "sticky_first": True,
                "chips": [
                    ("전체", "ALL"),
                    ("1Lv", "1Lv"),
                    ("2Lv", "2Lv"),
                    ("3Lv", "3Lv"),
                    ("4Lv", "4Lv"),
                    ("[EX-*]", "[EX-"),
                    ("확인 필요", "확인 필요"),
                ],
            }
        elif sec_num == "7":
            table_opts[0] = {
                "sticky_first": True,
                "chips": [
                    ("전체", "ALL"),
                    ("DDL 미제공", "DDL 미제공"),
                    ("외부 호출", "외부 호출"),
                    (".pks 미제공", ".pks"),
                    ("업무 계약", "업무 계약"),
                ],
            }
        body, has_m = core.render_blocks(sec["lines"], table_opts=table_opts)
        if has_m:
            any_mermaid = True
        rendered_sections.append(
            f'<section class="card" id="{sec["id"]}">'
            f'<h2>{core.render_inline(sec["title"])}</h2>'
            f"{body}</section>"
        )

    return hero + notice + kpis + charts + toc + "".join(rendered_sections), any_mermaid


def render_registry(doc, md_rel, digest, mtime):
    meta = extract_meta_bullets(doc["preamble"])
    sections = doc["sections"]
    by_num = {section_num(s["title"]): s for s in sections}

    _, tbl_rows = core.extract_first_table(by_num.get("1", {}).get("lines", []))
    _, dbf_rows = core.extract_first_table(by_num.get("1.1", {}).get("lines", []))
    _, m_rows = core.extract_first_table(by_num.get("2", {}).get("lines", []))
    _, dto_rows = core.extract_first_table(by_num.get("3", {}).get("lines", []))

    hero = core.hero_html(
        "Central Registry — <code>state/registry.md</code>",
        "Main Table 기준 1Lv Mapper · Service 메서드 · DTO 중앙 레지스트리 (중복 생성 방지 SSOT)",
        badges=[
            (f"초기화: {meta.get('초기화 담당', '01_analyzer_labeler').split('(')[0].strip()}", ""),
            (f"갱신: {meta.get('갱신 담당', '02_core_mapper_lv1').split('(')[0].strip()}", "ok"),
        ],
        meta_rows=[
            ("최종 갱신", html.escape(meta.get("최종 갱신", "-"))),
            ("파일 수정", html.escape(mtime[:19] + " KST")),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", '<a href="registry.md">registry.md 보기</a>'),
        ],
    )

    kpis = core.kpi_grid_html(
        [
            {"label": "Main Table 인덱스", "value": len(tbl_rows), "sub": "§1 도메인별 1Lv 매핑", "tone": "primary"},
            {"label": "시퀀스 / DB함수", "value": len(dbf_rows), "sub": "§1.1 [EX-DBFUNC] 체크리스트", "tone": "warn"},
            {"label": "1Lv 등록 메서드", "value": len(m_rows), "sub": "§2 RG-* (Phase 1 갱신)", "tone": "teal"},
            {"label": "등록 DTO", "value": len(dto_rows), "sub": "§3 *Cond / *Req / *Res", "tone": "purple"},
        ]
    )

    toc = core.quick_toc_html(sections)
    notice, _ = core.render_blocks([ln for ln in doc["preamble"] if ln.strip().startswith(">")])

    rendered_sections = []
    for sec in sections:
        sec_num = section_num(sec["title"])
        table_opts = {}
        if sec_num == "1":
            table_opts[0] = {
                "sticky_first": True,
                "chips": [("전체", "ALL"), ("common", "common"), ("inventory", "inventory"), ("order", "order"), ("settlement", "settlement")],
            }
        elif sec_num == "2":
            table_opts[0] = {
                "sticky_first": True,
                "chips": [("전체", "ALL"), ("R", "|R|"), ("CUD", "CUD")],
                "empty_title": "아직 등록된 1Lv 메서드가 없습니다",
                "empty_desc": "Phase 1 (02_core_mapper_lv1) 실행 시 RG-001부터 자동 등록됩니다.",
            }
        elif sec_num == "3":
            table_opts[0] = {
                "sticky_first": True,
                "chips": [("전체", "ALL"), ("Cond", "Cond"), ("Req", "Req"), ("Res", "Res")],
                "empty_title": "아직 등록된 DTO가 없습니다",
                "empty_desc": "Phase 1 (02_core_mapper_lv1) 실행 시 역할 기반 DTO(*Cond/*Req/*Res)가 등록됩니다.",
            }
        body, _ = core.render_blocks(sec["lines"], table_opts=table_opts)
        rendered_sections.append(
            f'<section class="card" id="{sec["id"]}">'
            f'<h2>{core.render_inline(sec["title"])}</h2>'
            f"{body}</section>"
        )

    return hero + notice + kpis + toc + "".join(rendered_sections), False


def render_mapper_requests(doc, md_rel, digest, mtime):
    sections = doc["sections"]
    _, req_rows = core.extract_first_table(sections[0]["lines"] if sections else [])
    cnt = {"OPEN": 0, "DONE": 0, "REJECTED": 0}
    for r in req_rows:
        st = r[1].upper() if len(r) > 1 else ""
        for k in cnt:
            if k in st:
                cnt[k] += 1

    hero = core.hero_html(
        "Mapper Requests Queue — <code>state/mapper_requests.md</code>",
        "2Lv~4Lv Agent의 누락 쿼리 요청을 02_core_mapper_lv1이 일괄 반영하는 비동기 작업 큐",
        badges=[
            (f"OPEN: {cnt['OPEN']}", "warn" if cnt["OPEN"] else "ok"),
            ("요청: 03~05 / 처리: 02", ""),
        ],
        meta_rows=[
            ("파일 수정", html.escape(mtime[:19] + " KST")),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", '<a href="mapper_requests.md">mapper_requests.md 보기</a>'),
        ],
    )

    kpis = core.kpi_grid_html(
        [
            {"label": "전체 요청", "value": len(req_rows), "sub": "누적 큐 항목", "tone": "primary"},
            {"label": "OPEN (미처리)", "value": cnt["OPEN"], "sub": "Gate 통과 기준: 0건", "tone": "warn" if cnt["OPEN"] else "ok"},
            {"label": "DONE (완료)", "value": cnt["DONE"], "sub": "registry.md 반영 완료", "tone": "ok"},
            {"label": "REJECTED (반려)", "value": cnt["REJECTED"], "sub": "사유 확인 필요", "tone": "danger" if cnt["REJECTED"] else ""},
        ]
    )

    body, _ = core.render_blocks(
        sections[0]["lines"] if sections else [],
        table_opts={
            0: {
                "sticky_first": True,
                "chips": [("전체", "ALL"), ("OPEN", "OPEN"), ("DONE", "DONE"), ("REJECTED", "REJECTED")],
                "empty_title": "현재 대기 중인 쿼리 요청이 없습니다",
                "empty_desc": "Phase 1~3에서 03~05 Agent가 누락 쿼리를 발견하면 이곳에 OPEN 상태로 등록됩니다.",
            }
        },
    )
    card = f'<section class="card"><h2>요청 목록 <small>총 {len(req_rows)}건</small></h2>{body}</section>'
    return hero + kpis + card, False


def render_review_report(doc, md_rel, digest, mtime):
    sections = doc["sections"]
    _, gate_rows = core.extract_first_table(sections[0]["lines"] if sections else [])

    def gate_status_class(s: str) -> str:
        u = s.upper()
        if "PASS" in u:
            return "pass"
        if "FAIL" in u:
            return "fail"
        return "pending"

    # Checklist counts from detailed section
    detail_text = "\n".join(sections[1]["lines"]) if len(sections) > 1 else ""
    checked_cnt = len(re.findall(r"^\s*-\s*\[[xX]\]", detail_text, re.M))
    unchecked_cnt = len(re.findall(r"^\s*-\s*\[\s\]", detail_text, re.M))
    total_chk = checked_cnt + unchecked_cnt

    overall_pass = bool(gate_rows) and all("PASS" in (r[2].upper() if len(r) > 2 else "") for r in gate_rows)
    any_fail = any("FAIL" in (r[2].upper() if len(r) > 2 else "") for r in gate_rows)
    hero_cls = "ok" if overall_pass else ("danger" if any_fail else "warn")

    hero = core.hero_html(
        "Quality Gate Review Report — <code>state/review_report.md</code>",
        "Gate 1~3 정적 규칙 검사 · 계층 위반 탐지 · Oracle-Java Diff 검증 및 수정 지시서",
        badges=[
            ("전체 게이트: " + ("ALL PASS" if overall_pass else ("FAIL 존재" if any_fail else "IN PROGRESS")), hero_cls),
            ("담당: 06_reviewer_verifier", ""),
        ],
        meta_rows=[
            ("체크리스트 진행", f"{checked_cnt} / {total_chk}"),
            ("파일 수정", html.escape(mtime[:19] + " KST")),
            ("SHA-256", f"<code>{digest}</code>"),
            ("원본", '<a href="review_report.md">review_report.md 보기</a>'),
        ],
    )

    # Gate timeline cards
    gate_cards = []
    for r in gate_rows:
        gname = core.strip_md(r[0]) if len(r) > 0 else "Gate"
        wave = core.strip_md(r[1]) if len(r) > 1 else ""
        res = core.strip_md(r[2]) if len(r) > 2 else "PENDING"
        callable_c = core.strip_md(r[3]) if len(r) > 3 else "-"
        viol_c = core.strip_md(r[4]) if len(r) > 4 else "-"
        open_c = core.strip_md(r[5]) if len(r) > 5 else "-"
        ts = core.strip_md(r[6]) if len(r) > 6 else "-"
        gcls = gate_status_class(res)
        tcls = "t-ok" if gcls == "pass" else ("t-ex" if gcls == "fail" else "t-hold")
        gate_cards.append(
            f'<div class="gate-card {gcls}">'
            f'<div class="gate-head"><span class="gate-title">{html.escape(gname)}</span>'
            f'<span class="tag {tcls}">{html.escape(res)}</span></div>'
            f'<div class="gate-meta">{html.escape(wave)}</div>'
            f'<div class="gate-meta">CALLABLE: <strong>{html.escape(callable_c)}</strong> · '
            f'계층 위반: <strong>{html.escape(viol_c)}</strong> · '
            f'미처리 요청: <strong>{html.escape(open_c)}</strong></div>'
            f'<div class="gate-meta">검증 일시: {html.escape(ts)}</div>'
            f"</div>"
        )
    timeline = f'<div class="grid-3">{"".join(gate_cards)}</div>' if gate_cards else ""

    progress = core.bar_chart_card_html(
        "체크리스트 완료 현황",
        f"{checked_cnt} / {total_chk} 완료",
        [
            ("완료됨", checked_cnt, "#4ade80"),
            ("대기 중", unchecked_cnt, "#fbbf24"),
        ],
    )

    toc = core.quick_toc_html(sections)
    rendered_sections = []
    for sec in sections:
        body, _ = core.render_blocks(sec["lines"])
        rendered_sections.append(
            f'<section class="card" id="{sec["id"]}">'
            f'<h2>{core.render_inline(sec["title"])}</h2>'
            f"{body}</section>"
        )
    return hero + timeline + progress + toc + "".join(rendered_sections), False


VIEW_RENDERERS = {
    "call_tree": render_call_tree,
    "registry": render_registry,
    "mapper_requests": render_mapper_requests,
    "review_report": render_review_report,
}


def build_hub_meta_hash(doc_hashes):
    return core.sha256_12("|".join(f"{k}:{h}" for k, h in doc_hashes).encode("utf-8"))


def main():
    parser = argparse.ArgumentParser(description="Render state/ SSOT Markdown files to rich offline HTML.")
    parser.add_argument("--check", action="store_true", help="Exit 1 if any HTML or shared asset is missing/stale.")
    args = parser.parse_args()

    stale = []
    doc_summaries = []
    doc_hashes = []
    any_mermaid = False

    if args.check:
        for asset in (ASSET_CSS, ASSET_JS):
            if not asset.is_file():
                stale.append(f"MISSING: {asset}")

    for key, md_rel, html_rel, title in SSOT_DOCS:
        md_path = Path(md_rel)
        html_path = Path(html_rel)
        if not md_path.is_file():
            print(f"[ERROR] Missing source file: {md_rel}", file=sys.stderr)
            sys.exit(1)

        raw = md_path.read_bytes()
        digest = core.sha256_12(raw)
        doc_hashes.append((key, digest))
        md_text = raw.decode("utf-8")
        mtime = core.format_mtime_kst(md_path)
        doc = core.parse_markdown_sections(md_text)
        body_html, has_mermaid = VIEW_RENDERERS[key](doc, md_rel, digest, mtime)
        if has_mermaid:
            any_mermaid = True

        # Summary stats for hub card
        tbl_rows_total = sum(len(core.extract_first_table(s["lines"])[1]) for s in doc["sections"])
        doc_summaries.append(
            {
                "key": key,
                "title": title,
                "md_name": md_path.name,
                "html_name": html_path.name,
                "digest": digest,
                "lines": len(md_text.splitlines()),
                "sections": len(doc["sections"]),
                "rows": tbl_rows_total,
                "mtime": mtime[:19] + " KST",
            }
        )

        if args.check:
            if not html_path.is_file():
                stale.append(f"MISSING: {html_rel}")
            else:
                existing = html_path.read_text(encoding="utf-8", errors="ignore")
                if f"source_sha256:{digest}" not in existing:
                    stale.append(f"STALE:   {html_rel} (expected {digest})")
                elif "./assets/common.css" not in existing or "./assets/common.js" not in existing:
                    stale.append(f"STALE:   {html_rel} (missing shared assets)")
                elif has_mermaid and "./assets/mermaid.min.js" not in existing:
                    stale.append(f"STALE:   {html_rel} (missing mermaid.min.js)")
        else:
            page_html = core.wrap_page(
                title=f"{title} — cpp_to_java state",
                brand="cpp_to_java · state",
                nav_links=NAV_LINKS,
                active_key=key,
                meta_comment=f"source_sha256:{digest} source:{md_rel} renderer:v2",
                body_html=body_html,
                asset_prefix="./assets",
                mermaid_path="./assets/mermaid.min.js" if has_mermaid else "",
                footer_note=FOOTER,
            )
            html_path.write_text(page_html, encoding="utf-8")

    hub_digest = build_hub_meta_hash(doc_hashes)
    hub_path = Path("state/index.html")
    if args.check:
        if any_mermaid and not ASSET_MERMAID.is_file():
            stale.append(f"MISSING: {ASSET_MERMAID}")
        if not hub_path.is_file():
            stale.append("MISSING: state/index.html")
        else:
            existing = hub_path.read_text(encoding="utf-8", errors="ignore")
            if f"source_sha256:{hub_digest}" not in existing:
                stale.append(f"STALE:   state/index.html (expected {hub_digest})")
        if stale:
            print("[FAIL] state HTML 동기화 누락:")
            for s in stale:
                print(f"  - {s}")
            print("실행: python3 scripts/render_docs_html.py")
            sys.exit(1)
        print("[PASS] state/*.html 5개 및 공용 assets 모두 최신 상태입니다.")
        return

    hub_hero = core.hero_html(
        "state/ SSOT 문서 뷰어 허브",
        "4개 공유 상태 문서(call_tree, registry, mapper_requests, review_report)의 실시간 오프라인 대시보드",
        badges=[("Oracle 9i 기준", ""), ("CALLABLE 0건 목표", "ok"), ("Dark/Light 테마 지원", "")],
        meta_rows=[
            ("SSOT 문서", "4개"),
            ("렌더러", "<code>render_docs_html.py</code>"),
            ("실행 이력", '<a href="../history/index.html">history/index.html ↗</a>'),
        ],
    )
    cards = []
    for d in doc_summaries:
        cards.append(
            f'<div class="hub-card">'
            f'<h2>{html.escape(d["title"])}</h2>'
            f'<div class="stats">'
            f'원본: <code>state/{html.escape(d["md_name"])}</code><br />'
            f'섹션: <strong>{d["sections"]}</strong> · 줄 수: <strong>{d["lines"]}</strong> · 주요 표 행: <strong>{d["rows"]}</strong><br />'
            f'SHA-256: <code>{d["digest"]}</code><br />'
            f'수정: {html.escape(d["mtime"])}'
            f'</div>'
            f'<div class="actions">'
            f'<a class="btn primary" href="{html.escape(d["html_name"])}">HTML 대시보드</a>'
            f'<a class="btn" href="{html.escape(d["md_name"])}">Markdown</a>'
            f'</div></div>'
        )
    hub_body = (
        hub_hero
        + f'<div class="hub-grid">{"".join(cards)}</div>'
        + '<section class="card" style="margin-top:18px;">'
        '<h2>빠른 이동</h2>'
        '<div style="display:flex;flex-wrap:wrap;gap:10px;">'
        '<a class="btn primary" href="../history/index.html">실행 이력 대시보드 (history/index.html) ↗</a>'
        '<a class="btn" href="../docs/example/GUIDE.md">GUIDE.md</a>'
        '<a class="btn" href="../AGENTS.md">AGENTS.md</a>'
        '</div></section>'
    )
    hub_html = core.wrap_page(
        title="SSOT State Hub — cpp_to_java",
        brand="cpp_to_java · state",
        nav_links=NAV_LINKS,
        active_key="index",
        meta_comment=f"source_sha256:{hub_digest} source:state-ssot-hub renderer:v2",
        body_html=hub_body,
        asset_prefix="./assets",
        footer_note=FOOTER,
    )
    hub_path.write_text(hub_html, encoding="utf-8")

    print("[DONE] Generated 5 rich HTML files in state/:")
    for _, _, html_rel, _ in SSOT_DOCS:
        print(f"  - {html_rel}")
    print("  - state/index.html")


if __name__ == "__main__":
    main()
