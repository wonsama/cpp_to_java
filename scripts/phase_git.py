#!/usr/bin/env python3
"""Safe Git branch / scope-guard / PR helper for multi-developer Phase runs.

Safety rules:
  - NEVER force-pushes or pushes directly to `main`.
  - Refuses to branch from a dirty working tree.
  - Blocks derived HTML/INDEX commits (`state/*.html`, `history/*.html`, `history/INDEX.md`)
    on feature branches unless --allow-derived is passed.
  - Enforces optional --allow prefix guard before committing.
  - Gracefully guides manual PR creation when `gh` CLI is absent or unauthenticated.
"""

import argparse
import re
import shutil
import subprocess
import sys

DERIVED_PATTERNS = [
    re.compile(r"^state/[^/]+\.html$"),
    re.compile(r"^history/(?:works/)?[^/]+\.html$"),
    re.compile(r"^history/INDEX\.md$"),
]


def run(cmd, check=True):
    p = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if check and p.returncode != 0:
        raise RuntimeError(f"Command failed ({' '.join(cmd)}): {p.stderr.strip() or p.stdout.strip()}")
    return p.returncode, p.stdout.strip(), p.stderr.strip()


def sanitize_slug(val: str) -> str:
    return re.sub(r"[^a-z0-9._-]+", "-", val.lower()).strip("-")


def changed_files():
    _, out, _ = run(["git", "status", "--porcelain", "-uall"])
    files = []
    for ln in out.splitlines():
        if not ln.strip():
            continue
        path = ln[3:].strip()
        if " -> " in path:
            path = path.split(" -> ", 1)[1].strip()
        files.append(path.strip('"'))
    return sorted(set(files))


def is_derived(path: str) -> bool:
    return any(p.match(path) for p in DERIVED_PATTERNS)


def cmd_start(args):
    dirty = changed_files()
    if dirty:
        print("[FAIL] 작업 트리에 커밋되지 않은 변경 사항이 있습니다. 먼저 정리 후 재실행하세요:", file=sys.stderr)
        for f in dirty[:20]:
            print(f"  - {f}", file=sys.stderr)
        sys.exit(1)

    base = args.base
    if not args.no_fetch:
        rc, _, err = run(["git", "fetch", "origin", base], check=False)
        if rc != 0:
            print(f"[WARN] git fetch origin {base} 실패 ({err}) — 로컬 {base} 기준으로 분기합니다.")
            base_ref = base
        else:
            base_ref = f"origin/{base}"
    else:
        base_ref = base

    owner = sanitize_slug(args.owner)
    phase = sanitize_slug(args.phase)
    parts = [f"phase{phase}", owner]
    if args.domain:
        parts.append(sanitize_slug(args.domain))
    branch = "/".join(parts)

    rc, _, _ = run(["git", "rev-parse", "--verify", branch], check=False)
    if rc == 0:
        run(["git", "checkout", branch])
        print(f"[DONE] 기존 브랜치로 전환: {branch}")
    else:
        run(["git", "checkout", "-b", branch, base_ref])
        print(f"[DONE] 신규 브랜치 생성 및 전환: {branch} (base: {base_ref})")


def cmd_finish(args):
    _, cur_branch, _ = run(["git", "rev-parse", "--abbrev-ref", "HEAD"])
    if cur_branch in {"main", "master"}:
        print(f"[FAIL] '{cur_branch}' 브랜치에서는 직접 finish를 실행할 수 없습니다. 작업 브랜치를 사용하세요.", file=sys.stderr)
        sys.exit(1)

    files = changed_files()
    if not files:
        print("[INFO] 커밋할 변경 파일이 없습니다.")
        return

    violations = []
    derived_hits = [f for f in files if is_derived(f)]
    if derived_hits and not args.allow_derived:
        print("[FAIL] 작업 브랜치에서 파생 파일(HTML/INDEX.md) 커밋이 차단되었습니다:", file=sys.stderr)
        for f in derived_hits:
            print(f"  - {f}", file=sys.stderr)
        print("조치: 파생 파일은 main 병합/CI에서 재생성합니다 (git checkout -- <file>).", file=sys.stderr)
        sys.exit(1)

    if args.allow:
        prefixes = [p.strip() for p in args.allow.split(",") if p.strip()]
        owner = sanitize_slug(args.owner)
        for f in files:
            if is_derived(f) and args.allow_derived:
                continue
            if f.startswith("state/requests/"):
                continue
            if (f.startswith("history/works/") or f.startswith("history/")) and f.endswith(f"_{owner}.md"):
                continue
            if not any(f == pref.rstrip("/") or f.startswith(pref.rstrip("/") + "/") for pref in prefixes):
                violations.append(f)

    if violations:
        print("[FAIL] Allow Write 범위 외 파일 변경이 감지되어 커밋을 차단합니다:", file=sys.stderr)
        for f in violations:
            print(f"  - {f}", file=sys.stderr)
        sys.exit(1)

    if args.dry_run:
        print(f"[DRY-RUN] branch={cur_branch}, 커밋 대상 {len(files)}건:")
        for f in files:
            print(f"  - {f}")
        return

    run(["git", "add", "--"] + files)
    run(["git", "commit", "-m", args.message])
    print(f"[DONE] 커밋 완료 ({cur_branch}, {len(files)}건): {args.message}")

    if args.push or args.pr:
        run(["git", "push", "-u", "origin", cur_branch])
        print(f"[DONE] Push 완료: origin/{cur_branch}")

    if args.pr:
        if shutil.which("gh"):
            pr_cmd = [
                "gh", "pr", "create",
                "--base", args.base,
                "--head", cur_branch,
                "--title", args.message,
                "--body", f"Automated Phase PR by `{args.owner}`.\n\n- Changes: {len(files)} files\n- Integration Gate CI required before merge.",
            ]
            if args.draft:
                pr_cmd.append("--draft")
            rc, out, err = run(pr_cmd, check=False)
            if rc == 0:
                print(f"[DONE] PR 생성 완료: {out}")
            else:
                print(f"[WARN] gh pr create 실패: {err}\n  수동 PR을 생성하세요 (base={args.base}, head={cur_branch}).")
        else:
            print(f"[INFO] gh CLI가 설치되어 있지 않아 PR 자동 생성을 건너뜁니다. GitHub에서 base={args.base} <- head={cur_branch} 로 PR을 생성하세요.")


def main():
    parser = argparse.ArgumentParser(description="Safe Git branch / scope-guard / PR helper for Phase workflows.")
    sub = parser.add_subparsers(dest="command", required=True)

    p_start = sub.add_parser("start", help="Fetch main and create/switch to phase branch.")
    p_start.add_argument("--phase", required=True, help="e.g. 0, 1, 2, 3, gate1")
    p_start.add_argument("--owner", required=True, help="Developer/owner slug")
    p_start.add_argument("--domain", default="", help="Optional domain slug for Phase 2")
    p_start.add_argument("--base", default="main", help="Base branch (default: main)")
    p_start.add_argument("--no-fetch", action="store_true", help="Skip git fetch origin <base>")
    p_start.set_defaults(func=cmd_start)

    p_fin = sub.add_parser("finish", help="Verify scope, commit, and optionally push/open PR.")
    p_fin.add_argument("--owner", required=True, help="Developer/owner slug")
    p_fin.add_argument("--allow", default="", help="Comma-separated allowed path prefixes")
    p_fin.add_argument("--message", required=True, help="Git commit message")
    p_fin.add_argument("--base", default="main", help="PR target branch (default: main)")
    p_fin.add_argument("--push", action="store_true", help="Push branch to origin")
    p_fin.add_argument("--pr", action="store_true", help="Open PR via gh CLI (implies --push)")
    p_fin.add_argument("--draft", action="store_true", help="Open PR as draft")
    p_fin.add_argument("--allow-derived", action="store_true", help="Allow committing HTML/INDEX.md (main/integration only)")
    p_fin.add_argument("--dry-run", action="store_true", help="Verify rules without committing")
    p_fin.set_defaults(func=cmd_finish)

    args = parser.parse_args()
    try:
        args.func(args)
    except RuntimeError as e:
        print(f"[FAIL] {e}", file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
