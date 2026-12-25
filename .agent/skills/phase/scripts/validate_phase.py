#!/usr/bin/env python3
"""Deterministic validator & context auto-detector for root `.phase` files.

Required user-facing variables are intentionally minimized to:
  - Input Dir   (대상 경로)
  - Exclude Dir (제외 경로, use 'none' when unused)

Optional multi-developer Phase 2 slice fields:
  - Owner       (담당자 ID, e.g. alice)
  - Domain      (할당 도메인, e.g. order)
  - Allow Write (쓰기 허용 도메인/테이블/패키지)
  - Read-Only   (읽기 전용 참조 도메인/공유 계층)

`Mode`, `Profile`, `Target Scope`, `Run Type`, and `Prev History` are optional
(backward-compatible) and automatically inferred from Input Dir, environment,
state/call_tree.md §8 snapshot, and history/INDEX.md.

Exit codes:
  0 : PASS (valid and no prior execution of this stage in history/INDEX.md)
  1 : FAIL (missing file, format/field mismatch, invalid value, or unresolved placeholder)
  2 : WARN_RERUN (valid format, but same stage already recorded in history/INDEX.md)
"""

import argparse
import hashlib
import json
import os
import re
import sys
from pathlib import Path

GUIDE_HINT = (
    ".phase 파일이 docs/example/GUIDE.md의 Phase 프롬프트 규격과 일치하지 않습니다. "
    "docs/example/GUIDE.md 파일을 참조하여 .phase 파일을 다시 작성해 주세요."
)

MISSING_PHASE_HINT = (
    ".phase 파일이 존재하지 않습니다. "
    "docs/example/GUIDE.md 파일을 참조하여 .phase 파일을 작성한 뒤 작업을 수행해 주세요. "
    "(참고: cp .phase.example .phase)"
)

VALID_RUN_TYPES = {"NEW", "RERUN", "PARTIAL", "FIX"}
VALID_PROFILES = {"local", "oracle9i"}

STAGE_SPECS = {
    "[Phase 0 실행]": {
        "stage_key": "phase0_analyze",
        "legacy_keys": ["wave0_analyze"],
        "required_fields": ["Agent", "Input Dir", "Exclude Dir"],
        "expected_agents": ["01_analyzer_labeler"],
    },
    "[Phase 1 실행]": {
        "stage_key": "phase1_shared",
        "legacy_keys": ["wave1_lv1_lv2"],
        "required_fields": ["Agents", "Input Dir", "Exclude Dir"],
        "expected_agents": ["02_core_mapper_lv1", "03_leaf_logic_lv2"],
    },
    "[Phase 1 검증]": {
        "stage_key": "phase1_review",
        "legacy_keys": ["gate1_review"],
        "required_fields": ["Agent"],
        "expected_agents": ["06_reviewer_verifier"],
    },
    "[Phase 2 실행]": {
        "stage_key": "phase2_slice",
        "legacy_keys": ["wave2_lv3"],
        "required_fields": ["Agents"],
        "expected_agents": ["04_facade_lv3"],
    },
    "[Phase 2 검증]": {
        "stage_key": "phase2_review",
        "legacy_keys": ["gate2_review"],
        "required_fields": ["Agent"],
        "expected_agents": ["06_reviewer_verifier"],
    },
    "[Phase 3 실행]": {
        "stage_key": "phase3_integrate",
        "legacy_keys": ["wave3_lv4"],
        "required_fields": ["Agents"],
        "expected_agents": ["05_orchestrator_lv4"],
    },
    "[Phase 3 최종 검증]": {
        "stage_key": "phase3_review",
        "legacy_keys": ["gate3_review"],
        "required_fields": ["Agent"],
        "expected_agents": ["06_reviewer_verifier"],
    },
}

HEADER_ALIASES = {
    "[Gate 1 검증]": "[Phase 1 검증]",
    "[Gate 2 검증]": "[Phase 2 검증]",
    "[Gate 3 최종 검증]": "[Phase 3 최종 검증]",
}


def parse_meta_fields(lines):
    fields = {}
    in_instructions = False
    has_instructions_header = False
    instruction_items = []

    for raw in lines:
        stripped = raw.strip()
        if not stripped:
            continue
        if stripped.startswith("지시사항:"):
            in_instructions = True
            has_instructions_header = True
            continue
        if in_instructions:
            if re.match(r"^\d+\.\s+\S", stripped):
                instruction_items.append(stripped)
            continue
        m = re.match(r"^-\s*([^:]+?)\s*:\s*(.*)$", stripped)
        if m:
            fields[m.group(1).strip()] = m.group(2).strip()

    return fields, has_instructions_header, instruction_items


def normalize_dir_value(raw: str) -> str:
    return re.split(r"\s+\(", raw, maxsplit=1)[0].strip().strip("`")


def is_excluded(file_path: Path, exclude_val: str) -> bool:
    if not exclude_val or exclude_val.lower() in {"none", "n/a", "-", "없음"}:
        return False
    excl = Path(normalize_dir_value(exclude_val)).as_posix().rstrip("/")
    fp = file_path.as_posix()
    return fp == excl or fp.startswith(excl + "/")


def scan_source_files(input_val: str, exclude_val: str):
    in_dir = Path(normalize_dir_value(input_val))
    if not in_dir.is_dir():
        return None
    files = []
    for p in sorted(in_dir.rglob("*")):
        if not p.is_file():
            continue
        if is_excluded(p, exclude_val):
            continue
        if p.suffix.lower() in {".sql", ".pkb", ".pks", ".fnc", ".prc", ".cpp", ".cc", ".h", ".hpp"}:
            files.append(p)
    return files


def infer_mode(source_files):
    if source_files is None:
        return "UNKNOWN"
    has_pks = any(p.suffix.lower() == ".pks" for p in source_files)
    has_cpp = any(p.suffix.lower() in {".cpp", ".cc", ".h", ".hpp"} for p in source_files)
    has_ddl = False
    for p in source_files:
        if p.suffix.lower() == ".sql":
            try:
                txt = p.read_text(encoding="utf-8", errors="ignore")
                if re.search(r"\bCREATE\s+(TABLE|SEQUENCE)\b", txt, re.I):
                    has_ddl = True
                    break
            except OSError:
                pass
    if has_ddl and has_pks and has_cpp:
        return "Full"
    if not has_ddl and not has_pks and not has_cpp:
        return "DML-Only"
    return "Partial"


def compute_snapshot_diff(call_tree_path: Path, source_files):
    if not call_tree_path.is_file() or source_files is None:
        return None
    txt = call_tree_path.read_text(encoding="utf-8")
    rows = re.findall(r"\|\s*`([^`]+)`\s*\|\s*`([0-9a-f]{12})`\s*\|\s*(\d+)\s*\|", txt)
    if not rows:
        return None
    prev = {Path(fp).as_posix(): h for fp, h, _ in rows}
    curr = {}
    for p in source_files:
        if p.suffix.lower() in {".sql", ".pkb", ".fnc", ".prc"}:
            h = hashlib.sha256(p.read_bytes()).hexdigest()[:12]
            curr[p.as_posix()] = h
    added = sorted(k for k in curr if k not in prev)
    missing = sorted(k for k in prev if k not in curr)
    modified = sorted(k for k in curr if k in prev and curr[k] != prev[k])
    unchanged = sorted(k for k in curr if k in prev and curr[k] == prev[k])
    return {
        "added": added,
        "modified": modified,
        "unchanged": unchanged,
        "missing": missing,
    }


def find_previous_runs(index_path: Path, stage_key: str, legacy_keys, header: str):
    if not index_path.is_file():
        return []
    keys = [stage_key] + list(legacy_keys or [])
    matches = []
    stage_label = header.strip("[]")
    for raw in index_path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line.startswith("|") or "<!--" in line:
            continue
        if re.match(r"^\|\s*:?---", line):
            continue
        cols = [c.strip() for c in line.strip("|").split("|")]
        if len(cols) < 8 or cols[0].startswith("실행 일시"):
            continue
        stage_col = cols[1].strip("` ")
        log_col = cols[7].strip("` ")
        if (
            stage_col in keys
            or stage_col == stage_label
            or any(f"_{k}" in log_col for k in keys)
        ):
            matches.append(
                {
                    "timestamp": cols[0],
                    "stage": stage_col,
                    "agent": cols[2],
                    "run_type": cols[3].strip("` "),
                    "result": cols[4].strip("` "),
                    "log_file": cols[7],
                }
            )
    return matches


def validate(phase_path: Path, index_path: Path, call_tree_path: Path):
    errors = []
    result = {
        "status": "FAIL",
        "phase_file": str(phase_path),
        "header": None,
        "stage_key": None,
        "fields": {},
        "slice": None,
        "inferred": {},
        "snapshot_diff": None,
        "errors": errors,
        "previous_runs": [],
    }

    if not phase_path.is_file():
        result["status"] = "MISSING"
        errors.append(f"파일이 존재하지 않습니다: {phase_path}")
        return result, 1

    content = phase_path.read_text(encoding="utf-8")
    if not content.strip():
        errors.append(".phase 파일이 비어 있습니다.")
        return result, 1

    non_empty = [ln.strip() for ln in content.splitlines() if ln.strip()]
    header = HEADER_ALIASES.get(non_empty[0], non_empty[0])
    result["header"] = header

    if header not in STAGE_SPECS:
        allowed = ", ".join(STAGE_SPECS.keys())
        errors.append(f"허용되지 않은 헤더입니다: '{header}' (허용: {allowed})")
        return result, 1

    spec = STAGE_SPECS[header]
    result["stage_key"] = spec["stage_key"]

    fields, has_instr_header, instr_items = parse_meta_fields(non_empty[1:])
    result["fields"] = fields

    for req in spec["required_fields"]:
        if not fields.get(req):
            errors.append(f"필수 메타 필드가 누락되었거나 비어 있습니다: '{req}'")

    agent_key = "Agents" if "Agents" in spec["required_fields"] else "Agent"
    agent_val = fields.get(agent_key, "")
    if agent_val:
        for expected in spec["expected_agents"]:
            if expected not in agent_val:
                errors.append(
                    f"'{agent_key}' 필드에 필수 Agent('{expected}')가 포함되지 않았습니다: '{agent_val}'"
                )

    explicit_run_type = ""
    if fields.get("Run Type"):
        explicit_run_type = fields["Run Type"].split()[0].strip("`")
        if explicit_run_type not in VALID_RUN_TYPES:
            errors.append(
                f"유효하지 않은 'Run Type' 값입니다: '{explicit_run_type}' (허용: {', '.join(sorted(VALID_RUN_TYPES))})"
            )

    explicit_profile = ""
    if fields.get("Profile"):
        explicit_profile = fields["Profile"].split()[0].strip("`")
        if explicit_profile not in VALID_PROFILES:
            errors.append(
                f"유효하지 않은 'Profile' 값입니다: '{explicit_profile}' (허용: {', '.join(sorted(VALID_PROFILES))})"
            )

    # Optional multi-developer Phase 2 slice metadata
    if any(fields.get(k) for k in ("Owner", "Domain", "Allow Write", "Read-Only")):
        result["slice"] = {
            "owner": fields.get("Owner", ""),
            "domain": fields.get("Domain", ""),
            "allow_write": fields.get("Allow Write", ""),
            "read_only": fields.get("Read-Only", ""),
        }

    placeholders = sorted(set(re.findall(r"\{[A-Z0-9_]+\}", content)))
    if placeholders:
        errors.append(f"치환되지 않은 플레이스홀더가 남아 있습니다: {', '.join(placeholders)}")

    if not has_instr_header:
        errors.append("'지시사항:' 섹션이 누락되었습니다.")
    elif not instr_items:
        errors.append("'지시사항:' 섹션에 번호 지시 항목(예: '1. ...')이 없습니다.")

    if errors:
        result["status"] = "FAIL"
        return result, 1

    input_dir = fields.get("Input Dir", "")
    exclude_dir = fields.get("Exclude Dir", "")
    source_files = scan_source_files(input_dir, exclude_dir) if input_dir else None
    diff = compute_snapshot_diff(call_tree_path, source_files) if spec["stage_key"] == "phase0_analyze" else None
    result["snapshot_diff"] = diff

    previous_runs = sorted(
        find_previous_runs(index_path, spec["stage_key"], spec.get("legacy_keys", []), header),
        key=lambda r: r["timestamp"],
        reverse=True,
    )
    result["previous_runs"] = previous_runs

    inferred_mode = fields.get("Mode") or (infer_mode(source_files) if input_dir else "INHERIT")
    env_profile = os.environ.get("SPRING_PROFILES_ACTIVE", "").strip()
    inferred_profile = explicit_profile or (env_profile if env_profile in VALID_PROFILES else "local")
    latest_prev = previous_runs[0] if previous_runs else None
    inferred_prev = latest_prev["log_file"] if latest_prev else "none"

    if explicit_run_type:
        inferred_run_type = explicit_run_type
    elif not latest_prev:
        inferred_run_type = "NEW"
    elif "FAIL" in latest_prev["result"].upper():
        inferred_run_type = "FIX"
    elif diff and (diff["added"] or diff["modified"] or diff["missing"]) and diff["unchanged"]:
        inferred_run_type = "PARTIAL"
    else:
        inferred_run_type = "RERUN"

    result["inferred"] = {
        "mode": inferred_mode,
        "profile": inferred_profile,
        "run_type": inferred_run_type,
        "prev_history": inferred_prev,
        "target_scope": fields.get("Domain") or fields.get("Target Scope", "ALL (auto)"),
    }

    if previous_runs:
        result["status"] = "WARN_RERUN"
        return result, 2

    result["status"] = "PASS"
    return result, 0


def main():
    parser = argparse.ArgumentParser(description="Validate root .phase file and infer execution context.")
    parser.add_argument("--phase", "--wave", dest="phase", default=".phase", help="Path to .phase file (default: .phase)")
    parser.add_argument("--index", default="history/INDEX.md", help="Path to history/INDEX.md")
    parser.add_argument("--call-tree", default="state/call_tree.md", help="Path to state/call_tree.md")
    parser.add_argument("--json", action="store_true", help="Output result as JSON")
    args = parser.parse_args()

    result, code = validate(Path(args.phase), Path(args.index), Path(args.call_tree))

    if args.json:
        print(json.dumps(result, ensure_ascii=False, indent=2))
        sys.exit(code)

    if code == 1:
        if result["status"] == "MISSING":
            print("[FAIL] .phase 파일 미존재")
            for err in result["errors"]:
                print(f"  - {err}")
            print()
            print(MISSING_PHASE_HINT)
        else:
            print("[FAIL] .phase 규격 검증 실패")
            for err in result["errors"]:
                print(f"  - {err}")
            print()
            print(GUIDE_HINT)
    elif code == 2:
        inf = result["inferred"]
        print(f"[WARN_RERUN] 동일한 단계('{result['stage_key']}')가 이미 수행된 이력이 있습니다.")
        for prev in result["previous_runs"]:
            print(
                f"  - {prev['timestamp']} | {prev['stage']} | {prev['run_type']} | "
                f"{prev['result']} | {prev['log_file']}"
            )
        print(
            f"  * 자동 추론 컨텍스트: Run Type={inf['run_type']}, Mode={inf['mode']}, "
            f"Profile={inf['profile']}, Prev={inf['prev_history']}"
        )
        if result.get("slice"):
            sl = result["slice"]
            print(f"  * 슬라이스 범위: Owner={sl['owner'] or '-'}, Domain={sl['domain'] or '-'}, Allow Write={sl['allow_write'] or '-'}")
        if result.get("snapshot_diff"):
            d = result["snapshot_diff"]
            print(
                f"  * 소스 스냅샷 Diff: 신규 {len(d['added'])} / 변경 {len(d['modified'])} / "
                f"유지 {len(d['unchanged'])} / 미존재 {len(d['missing'])}"
            )
        if inf["run_type"] == "NEW":
            print("  * [경고] 명시된 Run Type이 'NEW'입니다. 기존 산출물 덮어쓰기 위험이 있으므로 주의하세요.")
        else:
            print(f"  * [재수행 모드: {inf['run_type']}] 기존 ID·상태·state/registry.md(§2/§3)를 보존 병합하고, 호출 그래프·요약 집계는 전체 재계산하세요.")
        print("  * 계속 재수행할지 사용자 확인 후 진행하세요.")
    else:
        inf = result["inferred"]
        msg = (
            f"[PASS] .phase 규격 검증 통과 — stage={result['stage_key']}, "
            f"Run Type={inf['run_type']}, Mode={inf['mode']}, Profile={inf['profile']}"
        )
        if result.get("slice"):
            sl = result["slice"]
            msg += f", Owner={sl['owner'] or '-'}, Domain={sl['domain'] or '-'}"
        print(msg)

    sys.exit(code)


if __name__ == "__main__":
    main()
