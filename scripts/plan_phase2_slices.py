#!/usr/bin/env python3
"""Automatic Phase 2 domain slice distributor based on state/call_tree.md.

Parses §2 Call Tree table dynamically (resilient to added columns), identifies
Shared tables/procedures (referenced by >=2 non-common domains or `common`),
computes complexity weights per domain slice, balances them across N owners
using Greedy LPT bin packing, and generates:
  - state/phase2_plan.md
  - state/slices/<domain>.phase  (ready for `cp state/slices/<domain>.phase .phase && /phase`)

Usage:
  python3 scripts/plan_phase2_slices.py --owners alice,bob,carol
  python3 scripts/plan_phase2_slices.py --workers 3 --input-dir docs/sample/ --exclude-dir docs/sample/archived/
  python3 scripts/plan_phase2_slices.py --owners alice,bob --dry-run --json
"""

import argparse
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

CALL_TREE_DEFAULT = Path("state/call_tree.md")
PLAN_OUT_DEFAULT = Path("state/phase2_plan.md")
SLICES_DIR_DEFAULT = Path("state/slices")


def strip_md(text: str) -> str:
    return text.replace("`", "").strip()


def normalize_domain(pkg: str) -> str:
    p = strip_md(pkg).upper()
    if p in {"", "-", "(STANDALONE)"} or "COMMON" in p or "UTIL" in p:
        return "common"
    if p.startswith("PKG_"):
        p = p[4:]
    return re.sub(r"[^a-z0-9_]+", "_", p.lower()).strip("_") or "common"


def parse_loc(src_ref: str) -> int:
    m = re.search(r":(\d+)-(\d+)", src_ref)
    if m:
        return max(1, int(m.group(2)) - int(m.group(1)) + 1)
    return 10


def extract_tables(cell: str):
    return sorted(set(re.findall(r"\bTB_[A-Z0-9_]+\b", cell.upper())))


def extract_proc_refs(cell: str):
    """Extract referenced procedure/function identifiers from Caller/Callee cells."""
    refs = []
    for m in re.finditer(r"`([A-Z0-9_]+(?:\.[A-Z0-9_]+)?)`", cell):
        refs.append(m.group(1).upper())
    return refs


def parse_call_tree(md_path: Path):
    lines = md_path.read_text(encoding="utf-8").splitlines()
    in_sec2 = False
    headers = []
    rows = []

    for ln in lines:
        s = ln.strip()
        if re.match(r"^##\s+2\.\s+", s):
            in_sec2 = True
            continue
        if in_sec2 and re.match(r"^##\s+\d+\.", s):
            break
        if not in_sec2 or not s.startswith("|"):
            continue
        if re.match(r"^\|\s*:?---", s):
            continue
        cols = [c.strip() for c in s.strip("|").split("|")]
        if not headers:
            headers = cols
            continue
        if len(cols) < 6:
            continue
        row = {headers[i]: (cols[i] if i < len(cols) else "") for i in range(len(headers))}
        rows.append(row)

    items = []
    for r in rows:
        def get_col(*substrs):
            for k, v in r.items():
                if any(sub in k for sub in substrs):
                    return v
            return ""

        pid = strip_md(get_col("ID"))
        pkg = strip_md(get_col("패키지"))
        proc = strip_md(get_col("프로시저"))
        if not pid.startswith("CT-") or not proc:
            continue
        src = get_col("원본 파일")
        layer = strip_md(get_col("목표 계층"))
        depth_raw = get_col("Depth")
        depth = int(re.search(r"\d+", depth_raw).group(0)) if re.search(r"\d+", depth_raw) else 0
        callees = extract_proc_refs(get_col("하위 호출"))
        callers = extract_proc_refs(get_col("상위 호출"))
        tables = extract_tables(get_col("Main Table"))
        ex_text = get_col("예외 라벨")
        ex_tags = re.findall(r"\[EX-[A-Z]+\]", ex_text)
        cursor_flag = get_col("커서").strip().upper().startswith("Y")
        dyn_flag = get_col("동적 SQL").strip().upper().startswith("Y")
        loc = parse_loc(src)
        domain = normalize_domain(pkg)
        weight = 10 + (loc // 10) + len(ex_tags) * 5 + (3 if cursor_flag else 0) + (3 if dyn_flag else 0)
        fqn = f"{pkg.upper()}.{proc.upper()}" if pkg and pkg != "(STANDALONE)" else proc.upper()
        items.append(
            {
                "id": pid,
                "pkg": pkg,
                "proc": proc,
                "fqn": fqn,
                "domain": domain,
                "layer": layer,
                "depth": depth,
                "loc": loc,
                "tables": tables,
                "callees": callees,
                "callers": callers,
                "ex_tags": ex_tags,
                "cursor": cursor_flag,
                "dyn_sql": dyn_flag,
                "weight": weight,
            }
        )
    return items


def build_plan(items, owners, input_dir: str, exclude_dir: str):
    # Map proc short/fqn -> domain
    proc_domain = {}
    for it in items:
        proc_domain[it["fqn"]] = it["domain"]
        proc_domain[it["proc"].upper()] = it["domain"]

    # Shared tables: referenced by >= 2 distinct non-common domains OR referenced by common
    table_domains = defaultdict(set)
    for it in items:
        for t in it["tables"]:
            table_domains[t].add(it["domain"])
    shared_tables = sorted(
        t for t, ds in table_domains.items()
        if "common" in ds or len(ds) >= 2
    )

    shared_items = [it for it in items if it["domain"] == "common"]
    domain_items = defaultdict(list)
    for it in items:
        if it["domain"] != "common":
            domain_items[it["domain"]].append(it)

    # Compute cross-domain Read-Only dependencies
    slice_summaries = []
    for dom in sorted(domain_items.keys()):
        d_items = domain_items[dom]
        dom_tables = sorted(set(t for it in d_items for t in it["tables"]))
        owned_tables = sorted(t for t in dom_tables if t not in shared_tables)
        ro_tables = sorted(t for t in dom_tables if t in shared_tables)
        ro_domains = set()
        for it in d_items:
            for c in it["callees"]:
                cd = proc_domain.get(c) or proc_domain.get(c.split(".")[-1])
                if cd and cd != dom:
                    ro_domains.add(cd)
        pkgs = sorted(set(it["pkg"] for it in d_items if it["pkg"] and it["pkg"] != "(STANDALONE)"))
        total_weight = sum(it["weight"] for it in d_items)
        slice_summaries.append(
            {
                "domain": dom,
                "packages": pkgs,
                "items": d_items,
                "proc_count": len(d_items),
                "total_loc": sum(it["loc"] for it in d_items),
                "weight": total_weight,
                "owned_tables": owned_tables,
                "shared_tables_used": ro_tables,
                "read_only_domains": sorted(ro_domains | ({"shared"} if ro_tables or "common" in ro_domains else set())),
                "owner": None,
            }
        )

    # Greedy LPT assignment across owners
    owner_loads = {o: 0 for o in owners}
    owner_domains = {o: [] for o in owners}
    for sl in sorted(slice_summaries, key=lambda x: (-x["weight"], x["domain"])):
        target_owner = min(owners, key=lambda o: (owner_loads[o], o))
        sl["owner"] = target_owner
        owner_loads[target_owner] += sl["weight"]
        owner_domains[target_owner].append(sl["domain"])

    return {
        "owners": owners,
        "input_dir": input_dir,
        "exclude_dir": exclude_dir,
        "shared": {
            "tables": shared_tables,
            "items": shared_items,
            "proc_count": len(shared_items),
            "weight": sum(it["weight"] for it in shared_items),
        },
        "slices": sorted(slice_summaries, key=lambda x: x["domain"]),
        "owner_loads": [
            {"owner": o, "weight": owner_loads[o], "domains": owner_domains[o]}
            for o in owners
        ],
    }


def render_slice_phase(sl, input_dir: str, exclude_dir: str) -> str:
    allow_parts = sl["owned_tables"] + sl["packages"]
    allow_str = ", ".join(allow_parts) if allow_parts else sl["domain"]
    ro_str = ", ".join(sl["read_only_domains"]) if sl["read_only_domains"] else "shared"
    ids_str = ", ".join(it["id"] for it in sl["items"])
    return "\n".join(
        [
            "[Phase 2 실행]",
            "- Agents: 04_facade_lv3 (도메인 슬라이스 내 전용 1Lv→2Lv→3Lv→4Lv 완주) + 요청 시 02_core_mapper_lv1",
            f"- Owner: {sl['owner']}",
            f"- Domain: {sl['domain']}",
            f"- Allow Write: {sl['domain']} ({allow_str})",
            f"- Read-Only: {ro_str}",
            f"- Input Dir: {input_dir}",
            f"- Exclude Dir: {exclude_dir}",
            "",
            "지시사항:",
            f"1. Phase 1(Shared) 완료를 확인하고, 할당된 {sl['domain']} 슬라이스({ids_str})만 수행하세요.",
            f"2. Allow Write({allow_str}) 및 본인 이력(history/works/*_{sl['owner']}.md) 외 파일 수정 금지. Shared/타 도메인은 Read-Only 재사용만 하세요.",
            f"3. 누락 쿼리는 단일 파일 대신 state/requests/REQ-{sl['domain']}-<seq>.md 로 등록하세요.",
            f"4. 브랜치 시작/종료는 scripts/phase_git.py 를 사용하고, 개인 브랜치에서 state/*.html·history/*.html·history/INDEX.md 는 커밋하지 마세요.",
            f"5. 단위 테스트 통과 후 Gate 2 점검 기준(CALLABLE=0, Oracle 9i, Read/CUD 분리, 순환=0)을 확인하고 history/works/YYYYMMDD_HHMMSS_phase2_slice_{sl['owner']}.md 를 기록하세요.",
            "",
        ]
    )


def render_plan_md(plan) -> str:
    lines = [
        "# Phase 2 Domain Slice Plan (`state/phase2_plan.md`)",
        "",
        "> `scripts/plan_phase2_slices.py`가 `state/call_tree.md` 기준으로 자동 생성한 작업 분배 초안입니다. 리드 1명이 최종 확인·확정 후 `main`에 반영하세요.",
        "",
        "## 1. Phase 1 (`Shared` 선행 / Read-Only 기반)",
        "",
        f"- **공유 테이블 (`Fan-in ≥ 2` 또는 `common` 참조):** {', '.join(f'`{t}`' for t in plan['shared']['tables']) or '없음'}",
        f"- **공유 프로시저/함수 (`{plan['shared']['proc_count']}건`, 가중치 `{plan['shared']['weight']}`):**",
    ]
    for it in plan["shared"]["items"]:
        lines.append(f"  - `{it['id']}` `{it['fqn']}` ({it['layer']}, D={it['depth']}, LOC≈{it['loc']})")

    lines += [
        "",
        "## 2. 담당자별 부하 균형 요약",
        "",
        "| 담당자 (`Owner`) | 할당 도메인 | 총 가중치 |",
        "| :--- | :--- | ---: |",
    ]
    for ol in plan["owner_loads"]:
        doms = ", ".join(f"`{d}`" for d in ol["domains"]) or "-"
        lines.append(f"| `{ol['owner']}` | {doms} | {ol['weight']} |")

    lines += [
        "",
        "## 3. 도메인 슬라이스 상세 & 개별 실행 파일",
        "",
        "| 도메인 | 담당자 | 프로시저 수 | 예상 LOC | 가중치 | 전용 테이블 (`Allow Write`) | Read-Only 의존 | `.phase` 템플릿 |",
        "| :--- | :--- | ---: | ---: | ---: | :--- | :--- | :--- |",
    ]
    for sl in plan["slices"]:
        owned = ", ".join(f"`{t}`" for t in sl["owned_tables"]) or "-"
        ro = ", ".join(f"`{d}`" for d in sl["read_only_domains"]) or "-"
        lines.append(
            f"| `{sl['domain']}` | `{sl['owner']}` | {sl['proc_count']} | {sl['total_loc']} | {sl['weight']} | "
            f"{owned} | {ro} | `state/slices/{sl['domain']}.phase` |"
        )

    lines += [
        "",
        "## 4. 개별 로컬 실행 방법",
        "",
        "```bash",
        "# 1) 본인 담당 슬라이스 브랜치 생성",
        "python3 scripts/phase_git.py start --phase 2 --owner <owner> --domain <domain>",
        "",
        "# 2) 설정 파일 복사 및 실행",
        "cp state/slices/<domain>.phase .phase",
        "# 이후 /phase 실행 (단일 실행 또는 자동 검증)",
        "",
        "# 3) 쓰기 범위 검증 후 커밋 / Push / PR 생성",
        "python3 scripts/phase_git.py finish --owner <owner> --allow src/main/,src/test/,state/requests/ --message \"feat(phase2): migrate <domain> slice\" --push --pr",
        "```",
        "",
    ]
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description="Distribute Phase 2 domain slices evenly across owners.")
    parser.add_argument("--call-tree", default=str(CALL_TREE_DEFAULT), help="Path to state/call_tree.md")
    parser.add_argument("--owners", default="", help="Comma-separated owner IDs (e.g. alice,bob,carol)")
    parser.add_argument("--workers", type=int, default=3, help="Number of owners when --owners is omitted (default: 3)")
    parser.add_argument("--input-dir", default="docs/sample/", help="Input Dir written into slice .phase files")
    parser.add_argument("--exclude-dir", default="docs/sample/archived/", help="Exclude Dir written into slice .phase files")
    parser.add_argument("--plan-out", default=str(PLAN_OUT_DEFAULT), help="Output plan markdown path")
    parser.add_argument("--slices-dir", default=str(SLICES_DIR_DEFAULT), help="Output directory for *.phase files")
    parser.add_argument("--dry-run", action="store_true", help="Do not write files; print summary only")
    parser.add_argument("--json", action="store_true", help="Output plan as JSON")
    args = parser.parse_args()

    ct_path = Path(args.call_tree)
    if not ct_path.is_file():
        print(f"[ERROR] call_tree 파일이 없습니다: {ct_path}", file=sys.stderr)
        sys.exit(1)

    if args.owners.strip():
        owners = [o.strip() for o in args.owners.split(",") if o.strip()]
    else:
        owners = [f"dev-{i+1}" for i in range(max(1, args.workers))]

    items = parse_call_tree(ct_path)
    if not items:
        print("[ERROR] state/call_tree.md §2에서 CT-* 항목을 찾지 못했습니다.", file=sys.stderr)
        sys.exit(1)

    plan = build_plan(items, owners, args.input_dir, args.exclude_dir)

    if not args.dry_run:
        plan_path = Path(args.plan_out)
        plan_path.parent.mkdir(parents=True, exist_ok=True)
        plan_path.write_text(render_plan_md(plan), encoding="utf-8")

        slices_dir = Path(args.slices_dir)
        slices_dir.mkdir(parents=True, exist_ok=True)
        for sl in plan["slices"]:
            (slices_dir / f"{sl['domain']}.phase").write_text(
                render_slice_phase(sl, args.input_dir, args.exclude_dir),
                encoding="utf-8",
            )

    if args.json:
        # Strip heavy item dicts for concise JSON if needed? Keep full but clean
        print(json.dumps(plan, ensure_ascii=False, indent=2))
        return

    print(f"[DONE] Phase 2 슬라이스 분배 완료 — 총 {len(items)}건 (Shared {plan['shared']['proc_count']}건, 도메인 슬라이스 {len(plan['slices'])}개)")
    print(f"  - Shared 테이블 ({len(plan['shared']['tables'])}개): {', '.join(plan['shared']['tables'])}")
    for sl in plan["slices"]:
        print(
            f"  - {sl['domain']:<12} -> owner={sl['owner']:<10} | procs={sl['proc_count']} | "
            f"LOC≈{sl['total_loc']:<4} | weight={sl['weight']:<3} | file=state/slices/{sl['domain']}.phase"
        )
    if not args.dry_run:
        print(f"  - Plan 문서: {args.plan_out}")


if __name__ == "__main__":
    main()
