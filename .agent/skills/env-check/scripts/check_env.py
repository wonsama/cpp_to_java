#!/usr/bin/env python3
"""Read-only environment preflight checker for the cpp_to_java 6-Agent workspace.

Checks runtime tools, workspace SSOT files, .phase spec (reusing validate_phase.py),
HTML dashboard sync (reusing render_*_html.py --check), Docker/Oracle DB health
or Oracle 9i driver readiness, .env key presence (NEVER prints secret values!),
input source status, and AI/Codex helper availability.

Exit codes:
  0 : PASS (all checks PASS/INFO)
  2 : WARN (warnings present, limited work possible; 0 FAIL)
  1 : FAIL (blocking prerequisite missing)
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
VALIDATE_PHASE = ROOT / ".agent/skills/phase/scripts/validate_phase.py"
RENDER_DOCS = ROOT / "scripts/render_docs_html.py"
RENDER_HISTORY = ROOT / "scripts/render_history_html.py"

CORE_FILES = [
    "AGENTS.md",
    "pom.xml",
    "state/call_tree.md",
    "state/registry.md",
    "state/mapper_requests.md",
    "state/review_report.md",
    "history/INDEX.md",
    "scripts/render_docs_html.py",
    "scripts/render_history_html.py",
    ".agent/skills/phase/scripts/validate_phase.py",
]

LOCAL_ENV_KEYS = ["ORACLE_PORT", "ORACLE_SYS_PASSWORD", "ORACLE_APP_USER", "ORACLE_APP_PASSWORD"]
LOCAL_ENV_OPTIONAL_KEYS = ["TZ"]
ORACLE9I_ENV_KEYS = ["ORACLE9I_JDBC_URL", "ORACLE9I_USERNAME", "ORACLE9I_PASSWORD"]
SOURCE_EXTS = {".sql", ".pkb", ".pks", ".fnc", ".prc", ".cpp", ".cc", ".h", ".hpp"}
CONTAINER_NAME = "oracle-local-db"


def run_cmd(cmd, timeout=15, env=None, cwd=None):
    try:
        p = subprocess.run(
            cmd,
            cwd=str(cwd or ROOT),
            env=env,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
            timeout=timeout,
        )
        return p.returncode, p.stdout.strip(), p.stderr.strip()
    except FileNotFoundError:
        return 127, "", "command not found"
    except subprocess.TimeoutExpired:
        return 124, "", f"timed out after {timeout}s"


def parse_env_keys(env_path: Path):
    """Return dict of {KEY: has_non_empty_value}. NEVER stores or returns values."""
    status = {}
    if not env_path.is_file():
        return status
    for raw in env_path.read_text(encoding="utf-8", errors="ignore").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        if line.startswith("export "):
            line = line[7:].strip()
        if "=" not in line:
            continue
        k, v = line.split("=", 1)
        k = k.strip()
        v = v.strip().strip('"').strip("'")
        if k:
            status[k] = bool(v)
    return status


def load_env_for_subprocess(env_path: Path):
    """Load .env pairs strictly in memory for --smoke subprocess (never printed)."""
    env = os.environ.copy()
    if env_path.is_file():
        for raw in env_path.read_text(encoding="utf-8", errors="ignore").splitlines():
            line = raw.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            if line.startswith("export "):
                line = line[7:].strip()
            k, v = line.split("=", 1)
            k = k.strip()
            v = v.strip().strip('"').strip("'")
            if k:
                env.setdefault(k, v)
    return env


def detect_jdk11():
    """Find JDK 11 home and version string without modifying the environment."""
    candidates = []
    # 1) macOS java_home helper
    if shutil.which("/usr/libexec/java_home"):
        rc, out, _ = run_cmd(["/usr/libexec/java_home", "-v", "11"], timeout=5)
        if rc == 0 and out:
            candidates.append(out)
    # 2) JAVA_HOME env
    jh = os.environ.get("JAVA_HOME", "").strip()
    if jh:
        candidates.append(jh)
    # 3) java on PATH
    java_bin = shutil.which("java")
    if java_bin:
        candidates.append(str(Path(java_bin).resolve().parent.parent))

    seen = set()
    for home in candidates:
        if home in seen:
            continue
        seen.add(home)
        jbin = Path(home) / "bin" / ("java.exe" if os.name == "nt" else "java")
        if not jbin.is_file():
            continue
        rc, out, err = run_cmd([str(jbin), "-version"], timeout=5)
        ver_text = (err or out).splitlines()[0] if (err or out) else ""
        if re.search(r'"11(\.|")', ver_text):
            return home, ver_text
    # Return default java version for diagnostic message
    default_ver = "미설치"
    if java_bin:
        _, out, err = run_cmd([java_bin, "-version"], timeout=5)
        default_ver = (err or out).splitlines()[0] if (err or out) else "확인 불가"
    return None, default_ver


def add(checks, group, name, status, detail, fix=""):
    checks.append(
        {
            "group": group,
            "name": name,
            "status": status,  # PASS | WARN | FAIL | INFO
            "detail": detail,
            "fix": fix,
        }
    )


def main():
    parser = argparse.ArgumentParser(description="Read-only preflight check for cpp_to_java.")
    parser.add_argument("--mode", choices=["base", "full"], default="base", help="base (default) or full (DB strict)")
    parser.add_argument("--profile", choices=["local", "oracle9i"], default=None, help="Override profile (default: local)")
    parser.add_argument("--phase", "--wave", dest="phase", default=".phase", help="Path to .phase file (default: .phase)")
    parser.add_argument("--smoke", action="store_true", help="Run live OracleSmokeTest (local + Docker required)")
    parser.add_argument("--json", action="store_true", help="Output structured JSON")
    args = parser.parse_args()

    env_profile = os.environ.get("SPRING_PROFILES_ACTIVE", "").strip()
    profile = args.profile or (env_profile if env_profile in {"local", "oracle9i"} else "local")
    strict_db = args.mode == "full" or args.smoke
    checks = []

    # ── A. 런타임 / 도구 ───────────────────────────────────────────
    py_ver = sys.version_info
    if py_ver >= (3, 8):
        add(checks, "A. 런타임·도구", "python3", "PASS", f"{py_ver.major}.{py_ver.minor}.{py_ver.micro}")
    else:
        add(checks, "A. 런타임·도구", "python3", "FAIL", f"{py_ver.major}.{py_ver.minor} (3.8+ 필요)", "Python 3.8 이상 설치")

    jdk11_home, jdk_detail = detect_jdk11()
    if jdk11_home:
        add(checks, "A. 런타임·도구", "JDK 11", "PASS", f"{jdk_detail} ({jdk11_home})")
    else:
        add(
            checks,
            "A. 런타임·도구",
            "JDK 11",
            "FAIL",
            f"JDK 11 미감지 (기본: {jdk_detail})",
            "Eclipse Temurin JDK 11 설치 후 JAVA_HOME 설정",
        )

    mvnw = ROOT / "mvnw"
    if mvnw.is_file() and os.access(mvnw, os.X_OK):
        add(checks, "A. 런타임·도구", "./mvnw", "PASS", "존재 및 실행 가능")
    elif mvnw.is_file():
        add(checks, "A. 런타임·도구", "./mvnw", "FAIL", "실행 권한(+x) 없음", "chmod +x mvnw")
    else:
        add(checks, "A. 런타임·도구", "./mvnw", "FAIL", "mvnw 파일 없음", "저장소 Maven Wrapper 확인")

    if shutil.which("git"):
        rc, out, _ = run_cmd(["git", "--version"], timeout=5)
        add(checks, "A. 런타임·도구", "git", "PASS", out if rc == 0 else "설치됨")
    else:
        add(checks, "A. 런타임·도구", "git", "WARN", "git 미설치", "git 설치 권장")

    # ── B. 저장소 · SSOT · HTML ───────────────────────────────────
    missing_core = [f for f in CORE_FILES if not (ROOT / f).exists()]
    if not missing_core:
        add(checks, "B. 저장소·상태", "핵심 파일", "PASS", f"{len(CORE_FILES)}/{len(CORE_FILES)} 존재")
    else:
        add(
            checks,
            "B. 저장소·상태",
            "핵심 파일",
            "FAIL",
            f"누락 {len(missing_core)}건: {', '.join(missing_core)}",
            "저장소 누락 파일 복구",
        )

    # Reuse validate_phase.py --json
    phase_json = None
    phase_path = Path(args.phase)
    if not phase_path.is_absolute():
        phase_path = ROOT / phase_path
    if VALIDATE_PHASE.is_file():
        rc, out, err = run_cmd([sys.executable, str(VALIDATE_PHASE), "--phase", str(phase_path), "--json"], timeout=10)
        try:
            phase_json = json.loads(out) if out else None
        except json.JSONDecodeError:
            phase_json = None
        if rc == 0:
            st = phase_json.get("stage_key") if phase_json else "unknown"
            add(checks, "B. 저장소·상태", ".phase 규격", "PASS", f"stage={st} (신규 실행 가능)")
        elif rc == 2:
            st = phase_json.get("stage_key") if phase_json else "unknown"
            inf = (phase_json or {}).get("inferred", {})
            add(
                checks,
                "B. 저장소·상태",
                ".phase 규격",
                "WARN",
                f"stage={st}, 이전 이력 존재 (Run Type={inf.get('run_type', 'RERUN')})",
                "/phase 실행 시 최초 1회 재수행 확인 필요",
            )
        else:
            st_lbl = (phase_json or {}).get("status", "FAIL")
            errs = "; ".join((phase_json or {}).get("errors", [])) or err or "규격 오류"
            hint = "cp .phase.example .phase" if st_lbl == "MISSING" else "docs/example/GUIDE.md 참조하여 .phase 수정"
            add(checks, "B. 저장소·상태", ".phase 규격", "FAIL", f"{st_lbl}: {errs}", hint)
    else:
        add(checks, "B. 저장소·상태", ".phase 규격", "FAIL", "validate_phase.py 없음")

    # HTML sync checks
    for label, script_path, fix_cmd in [
        ("state HTML 동기화", RENDER_DOCS, "python3 scripts/render_docs_html.py"),
        ("history HTML 동기화", RENDER_HISTORY, "python3 scripts/render_history_html.py"),
    ]:
        if script_path.is_file():
            rc, out, err = run_cmd([sys.executable, str(script_path), "--check"], timeout=15)
            msg = (out or err).splitlines()[0] if (out or err) else f"exit={rc}"
            add(checks, "B. 저장소·상태", label, "PASS" if rc == 0 else "WARN", msg, "" if rc == 0 else fix_cmd)

    # ── C. DB · 프로파일 환경 ─────────────────────────────────────
    env_path = ROOT / ".env"
    env_keys = parse_env_keys(env_path)
    docker_ok = False
    container_healthy = False

    if profile == "local":
        if env_path.is_file():
            missing_k = [k for k in LOCAL_ENV_KEYS if not env_keys.get(k)]
            missing_opt = [k for k in LOCAL_ENV_OPTIONAL_KEYS if not env_keys.get(k)]
            if not missing_k:
                add(checks, "C. DB·프로파일", ".env (local 키)", "PASS", f"필수 키 {len(LOCAL_ENV_KEYS)}/{len(LOCAL_ENV_KEYS)} SET (값 비노출)")
            else:
                add(
                    checks,
                    "C. DB·프로파일",
                    ".env (local 키)",
                    "FAIL" if strict_db else "WARN",
                    f"미설정/빈 키: {', '.join(missing_k)} (값 비노출)",
                    ".env 파일에서 누락 키 설정 (.env.example 참고)",
                )
            if missing_opt:
                add(
                    checks,
                    "C. DB·프로파일",
                    ".env (선택 키)",
                    "INFO",
                    f"미설정(compose 기본값 사용): {', '.join(missing_opt)}",
                )
        else:
            add(
                checks,
                "C. DB·프로파일",
                ".env (local 키)",
                "FAIL" if strict_db else "WARN",
                ".env 파일 없음",
                "cp .env.example .env 후 비밀번호 조정",
            )

        if shutil.which("docker"):
            rc, _, err = run_cmd(["docker", "info", "--format", "{{.ServerVersion}}"], timeout=10)
            if rc == 0:
                docker_ok = True
                add(checks, "C. DB·프로파일", "Docker 데몬", "PASS", "실행 중")
            else:
                add(
                    checks,
                    "C. DB·프로파일",
                    "Docker 데몬",
                    "FAIL" if strict_db else "WARN",
                    f"응답 없음 ({err or '미기동'})",
                    "Docker Desktop 기동 후 docker compose up -d",
                )
        else:
            add(
                checks,
                "C. DB·프로파일",
                "Docker CLI",
                "FAIL" if strict_db else "WARN",
                "docker 미설치",
                "Docker Desktop 설치 (오프라인 Wave 0~2는 진행 가능)",
            )

        if docker_ok:
            rc, out, _ = run_cmd(
                ["docker", "inspect", "-f", "{{.State.Status}}|{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}", CONTAINER_NAME],
                timeout=10,
            )
            if rc == 0 and "|" in out:
                st, hlth = out.split("|", 1)
                if st == "running" and hlth in {"healthy", "none"}:
                    container_healthy = True
                    add(checks, "C. DB·프로파일", CONTAINER_NAME, "PASS", f"status={st}, health={hlth}")
                else:
                    add(
                        checks,
                        "C. DB·프로파일",
                        CONTAINER_NAME,
                        "FAIL" if strict_db else "WARN",
                        f"status={st}, health={hlth}",
                        "docker compose up -d 후 healthy 대기",
                    )
            else:
                add(
                    checks,
                    "C. DB·프로파일",
                    CONTAINER_NAME,
                    "FAIL" if strict_db else "WARN",
                    "컨테이너 없음",
                    "docker compose up -d",
                )

        if container_healthy:
            rc, out, _ = run_cmd(["docker", "exec", CONTAINER_NAME, "date", "+%Z %z"], timeout=10)
            if rc == 0 and ("KST" in out or "+0900" in out):
                add(checks, "C. DB·프로파일", "DB 컨테이너 TZ", "PASS", out)
            else:
                add(checks, "C. DB·프로파일", "DB 컨테이너 TZ", "WARN", f"확인값: {out or '실패'}", "KST(+09:00) 설정 확인")

        if args.smoke:
            if not (jdk11_home and container_healthy):
                add(checks, "C. DB·프로파일", "OracleSmokeTest", "FAIL", "JDK 11 또는 healthy 컨테이너 미준비로 실행 불가")
            else:
                sub_env = load_env_for_subprocess(env_path)
                sub_env["JAVA_HOME"] = jdk11_home
                sub_env["RUN_DB_SMOKE_TEST"] = "true"
                rc, out, err = run_cmd(
                    [str(mvnw), "test", "-Plocal", "-Dtest=OracleSmokeTest"],
                    timeout=120,
                    env=sub_env,
                )
                summary = ""
                for ln in (out + "\n" + err).splitlines():
                    if "Tests run:" in ln or "BUILD " in ln:
                        summary = ln.strip()
                add(
                    checks,
                    "C. DB·프로파일",
                    "OracleSmokeTest",
                    "PASS" if rc == 0 else "FAIL",
                    summary or f"exit={rc}",
                    "" if rc == 0 else "DB 상태 및 .env 키/포트 확인",
                )
    else:
        # oracle9i profile
        m2 = Path.home() / ".m2/repository"
        ojdbc6_candidates = [
            m2 / "com/oracle/database/jdbc/ojdbc6/11.2.0.4",
            m2 / "com/oracle/ojdbc6/11.2.0.4",
        ]
        found_ojdbc6 = next((p for p in ojdbc6_candidates if p.is_dir() and any(p.glob("*.jar"))), None)
        if found_ojdbc6:
            add(checks, "C. DB·프로파일", "ojdbc6 (11.2.0.4)", "PASS", str(found_ojdbc6))
        else:
            add(
                checks,
                "C. DB·프로파일",
                "ojdbc6 (11.2.0.4)",
                "FAIL",
                "로컬 ~/.m2 저장소에서 미감지",
                "사내 Nexus 또는 mvn install:install-file 로 ojdbc6 11.2.0.4 등록",
            )
        missing_9i = [k for k in ORACLE9I_ENV_KEYS if not (env_keys.get(k) or os.environ.get(k))]
        if not missing_9i:
            add(checks, "C. DB·프로파일", "oracle9i 접속 키", "PASS", "필수 키 3/3 SET (값 비노출)")
        else:
            add(
                checks,
                "C. DB·프로파일",
                "oracle9i 접속 키",
                "FAIL" if strict_db else "WARN",
                f"미설정 키: {', '.join(missing_9i)} (값 비노출)",
                ".env 또는 환경변수로 ORACLE9I_* 키 설정",
            )

    # ── D. 입력 소스 점검 ─────────────────────────────────────────
    if phase_json and phase_json.get("fields"):
        in_dir_raw = phase_json["fields"].get("Input Dir", "")
        excl_raw = phase_json["fields"].get("Exclude Dir", "")
        inferred_mode = (phase_json.get("inferred") or {}).get("mode", "UNKNOWN")
        if in_dir_raw:
            in_dir = Path(re.split(r"\s+\(", in_dir_raw, maxsplit=1)[0].strip().strip("`"))
            if not in_dir.is_absolute():
                in_dir = ROOT / in_dir
            if in_dir.is_dir():
                excl_clean = re.split(r"\s+\(", excl_raw, maxsplit=1)[0].strip().strip("`").rstrip("/")
                count = 0
                for p in in_dir.rglob("*"):
                    if not p.is_file() or p.suffix.lower() not in SOURCE_EXTS:
                        continue
                    rel = p.relative_to(ROOT).as_posix() if p.is_relative_to(ROOT) else p.as_posix()
                    if excl_clean and excl_clean.lower() not in {"none", "n/a", "-", "없음"}:
                        if rel == excl_clean or rel.startswith(excl_clean + "/"):
                            continue
                    count += 1
                if count > 0:
                    add(checks, "D. 입력 소스", "Input Dir", "PASS", f"{in_dir_raw} — 대상 파일 {count}건 (모드: {inferred_mode})")
                else:
                    add(checks, "D. 입력 소스", "Input Dir", "FAIL", f"{in_dir_raw} 내 대상 소스 0건", ".phase의 Input Dir / Exclude Dir 확인")
                add(checks, "D. 입력 소스", "Exclude Dir", "INFO", excl_raw or "none")
            else:
                add(checks, "D. 입력 소스", "Input Dir", "FAIL", f"디렉터리 없음: {in_dir_raw}", ".phase의 Input Dir 경로 수정")
        else:
            add(checks, "D. 입력 소스", "Input Dir", "INFO", f"상위 단계(직전 경로 승계) — 모드: {inferred_mode}")

    # ── E. AI / 보조 환경 ─────────────────────────────────────────
    phase_link = ROOT / ".agents/skills/phase"
    if phase_link.is_dir() and (phase_link / "SKILL.md").is_file():
        add(checks, "E. AI·보조 환경", ".agents/skills/phase", "PASS", "Codex/Antigravity 공용 링크 정상")
    else:
        add(checks, "E. AI·보조 환경", ".agents/skills/phase", "WARN", "링크 누락 또는 깨짐", "ln -sfn ../../.agent/skills/phase .agents/skills/phase")

    env_link = ROOT / ".agents/skills/env-check"
    if env_link.is_dir() and (env_link / "SKILL.md").is_file():
        add(checks, "E. AI·보조 환경", ".agents/skills/env-check", "PASS", "Codex/Antigravity 공용 링크 정상")
    else:
        add(checks, "E. AI·보조 환경", ".agents/skills/env-check", "INFO", "심볼릭 링크 미생성")

    codex_bin = shutil.which("codex")
    if codex_bin:
        rc, out, _ = run_cmd([codex_bin, "--version"], timeout=5)
        add(checks, "E. AI·보조 환경", "codex CLI", "INFO", out if rc == 0 else codex_bin)
    else:
        add(checks, "E. AI·보조 환경", "codex CLI", "INFO", "미설치 (Antigravity 전용 환경에서는 무시 가능)")

    node_bin = shutil.which("node")
    if node_bin:
        rc, out, _ = run_cmd([node_bin, "--version"], timeout=5)
        add(checks, "E. AI·보조 환경", "node", "INFO", out if rc == 0 else "설치됨")
    else:
        add(checks, "E. AI·보조 환경", "node", "INFO", "미설치 (mermaid.min.js 구문 검증용 선택 항목)")

    # ── Summary & Exit Code ───────────────────────────────────────
    counts = {"PASS": 0, "WARN": 0, "FAIL": 0, "INFO": 0}
    for c in checks:
        counts[c["status"]] += 1

    if counts["FAIL"] > 0:
        overall, code = "FAIL", 1
    elif counts["WARN"] > 0:
        overall, code = "WARN", 2
    else:
        overall, code = "PASS", 0

    payload = {
        "overall": overall,
        "mode": args.mode,
        "profile": profile,
        "smoke": args.smoke,
        "counts": counts,
        "checks": checks,
    }

    if args.json:
        print(json.dumps(payload, ensure_ascii=False, indent=2))
        sys.exit(code)

    print(f"=== env-check ({overall}) | mode={args.mode} | profile={profile} | smoke={args.smoke} ===")
    cur_group = None
    for c in checks:
        if c["group"] != cur_group:
            cur_group = c["group"]
            print(f"\n[{cur_group}]")
        line = f"  [{c['status']:<4}] {c['name']}: {c['detail']}"
        print(line)
        if c["fix"] and c["status"] in {"WARN", "FAIL"}:
            print(f"         -> 조치: {c['fix']}")
    print(f"\n요약: PASS={counts['PASS']} / WARN={counts['WARN']} / FAIL={counts['FAIL']} / INFO={counts['INFO']}")
    sys.exit(code)


if __name__ == "__main__":
    main()
