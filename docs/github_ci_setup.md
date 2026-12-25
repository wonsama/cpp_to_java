# GitHub CI(`Integration Gate`) · Auto-Merge · `gh` CLI 설정 가이드

- **작성 일시 (KST):** `2026-12-25 22:58 +09:00`
- **관련 문서:** [AGENTS.md](../AGENTS.md) §8 · [multi_developer_review.md](./multi_developer_review.md)
- **관련 스크립트/워크플로:** [phase_git.py](../scripts/phase_git.py) · [plan_phase2_slices.py](../scripts/plan_phase2_slices.py) · [integration-gate.yml](../.github/workflows/integration-gate.yml)

---

## 1단계. 변경 사항을 GitHub(`origin/main`)에 반영

로컬 변경 사항(`AGENTS.md`, `phase` 스킬, `plan_phase2_slices.py`, `phase_git.py`, `.github/workflows/integration-gate.yml`)을 `origin/main`에 먼저 푸시합니다.

```bash
# 변경 내역 확인
git status

# 전체 스테이징 및 커밋
git add -A
git commit -m "chore: unify wave->phase, add phase2 slice planner, phase_git, and integration gate CI"

# origin/main 으로 푸시 (워크플로 파일이 올라가야 GitHub Actions 탭에 등록됨)
git push origin main
```

> **확인:** 푸시 후 GitHub 저장소 → **Actions** 탭에서 `Integration Gate` 워크플로가 1회 이상 실행·통과(`✅`)되는지 먼저 확인하세요. *(최소 1회 실행되어야 2단계 검색창에 체크 이름이 표시됩니다.)*

---

## 2단계. GitHub에서 `Integration Gate` 필수 체크 + Auto-Merge 설정

저장소(`https://github.com/wonsama/cpp_to_java`)에서 아래 순서대로 설정합니다.

### 2-1. Auto-Merge 기능 활성화
1. 저장소 상단 **Settings** → 좌측 **General**
2. **Pull Requests** 섹션으로 이동
3. **`Allow auto-merge`** 체크 **ON** *(선택: `Automatically delete head branches`도 켜면 병합 후 작업 브랜치 자동 삭제)*

### 2-2. `main` 브랜치 보호 규칙 (필수 체크 등록)
1. **Settings** → 좌측 **Rules** → **Rulesets** → **New ruleset** → **New branch ruleset** *(구 UI: **Branches** → **Add classic branch protection rule**)*
2. 기본 설정:
   - **Ruleset Name:** `protect-main`
   - **Enforcement status:** `Active`
   - **Target branches:** `Add target` → `Include default branch` *(또는 패턴 `main`)*
3. 보호 항목 체크:
   - **`Require a pull request before merging`** 체크
     - *권장:* 1인·소수 자동화 운영 시 `Required approvals`는 **`0`** *(팀 리뷰 강제 시 `1` 이상)*
   - **`Require status checks to pass`** 체크
     - `Add checks` 클릭 → 검색창에 **`integration-gate`** 입력 후 선택 *(1단계 실행 이력이 있어야 검색됨)*
     - *권장:* `Require branches to be up to date before merging` 체크 *(충돌·구버전 기준 병합 방지)*
   - **`Block force pushes`** 체크 *(기본 ON)*
4. 하단 **Create** (또는 **Save changes**) 클릭

> **참고 (`integration-gate.yml`):** PR 브랜치에서는 파생 파일(`state/*.html`, `history/INDEX.md`) 커밋을 차단하도록 설계되어 있습니다.  
> `main`에 병합된 뒤 `push` 이벤트에서 HTML `--check` 단계가 실행되므로, 필요 시 `main`에서 아래 1회 실행으로 최신화하세요:
> ```bash
> python3 scripts/render_docs_html.py && python3 scripts/render_history_html.py
> ```

---

## 3단계. `gh` CLI 설치 및 인증 (macOS 기준)

[phase_git.py](../scripts/phase_git.py)의 `--pr` 옵션으로 PR 자동 생성까지 사용하려면 GitHub CLI(`gh`)가 필요합니다.

```bash
# 1) Homebrew로 설치
brew install gh

# 2) 설치 확인
gh --version

# 3) GitHub 로그인 (대화형 — 브라우저 인증 권장)
gh auth login
# 선택 순서: GitHub.com -> HTTPS -> Yes(Git 자격증명 연동) -> Login with a web browser

# 4) 인증 상태 확인
gh auth status
```

> **참고:** `gh`를 설치하지 않아도 `phase_git.py finish --push`까지는 정상 동작하며, PR 생성만 수동 링크 안내로 넘어갑니다.

---

## 4단계. 실제 작업 한 바퀴 예시 (담당자 로컬 기준)

설정이 끝나면 각 담당자는 아래 절차로 작업·검증·PR·자동 병합까지 진행할 수 있습니다.

```bash
# 1) 작업 브랜치 생성 (origin/main 최신 기준)
python3 scripts/phase_git.py start --phase 2 --owner alice --domain order

# 2) 본인 슬라이스 설정 복사 및 /phase 실행
cp state/slices/order.phase .phase
# -> Antigravity 또는 Codex에서 /phase 실행

# 3) 범위/파생파일 가드 검사 + 커밋 + Push + PR 생성
python3 scripts/phase_git.py finish \
  --owner alice \
  --allow src/main/,src/test/,state/requests/ \
  --message "feat(phase2): migrate order slice" \
  --push --pr

# 4) (선택) CI 통과 시 자동 병합 예약 (squash 권장)
gh pr merge --auto --squash
```

---

## 5. 자주 겪는 문제 해결

- **`integration-gate`가 검색 안 될 때:** 1단계 `git push origin main` 후 **Actions** 탭에서 워크플로가 최소 1회 실행 완료되었는지 확인하세요.
- **Auto-Merge 버튼/명령이 비활성일 때:** 2-1(`Allow auto-merge`) **및** 2-2(`Require status checks to pass`) **둘 다** 켜져 있어야 합니다. *(필수 체크가 하나도 없으면 GitHub는 Auto-Merge 대신 즉시 병합을 요구합니다.)*
- **`phase_git.py finish`가 파생 파일 오류로 막힐 때:** 작업 브랜치에서는 HTML/`INDEX.md`를 되돌린 뒤 다시 실행하세요.
  ```bash
  git checkout -- state/*.html history/*.html history/works/*.html history/INDEX.md
  ```
