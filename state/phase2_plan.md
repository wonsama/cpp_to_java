# Phase 2 Domain Slice Plan (`state/phase2_plan.md`)

> `scripts/plan_phase2_slices.py`가 `state/call_tree.md` 기준으로 자동 생성한 작업 분배 초안입니다. 리드 1명이 최종 확인·확정 후 `main`에 반영하세요.

## 1. Phase 1 (`Shared` 선행 / Read-Only 기반)

- **공유 테이블 (`Fan-in ≥ 2` 또는 `common` 참조):** `TB_AUDIT_LOG`, `TB_CUST`, `TB_ITEM`, `TB_ORDER_DTL`, `TB_ORDER_MST`
- **공유 프로시저/함수 (`8건`, 가중치 `113`):**
  - `CT-001` `FN_CALC_VAT` (2Lv (~Function), D=0, LOC≈18)
  - `CT-002` `FN_GET_CUST_GRADE_NAME` (2Lv (~Function), D=0, LOC≈16)
  - `CT-003` `FN_FORMAT_ORDER_NO` (2Lv (~Function), D=0, LOC≈18)
  - `CT-004` `PKG_COMMON_UTIL.PROC_WRITE_AUDIT_LOG` (2Lv (~Procedure), D=0, LOC≈37)
  - `CT-005` `PKG_COMMON_UTIL.FUNC_NEXT_ORDER_NO` (3Lv (~Facade), D=1, LOC≈6)
  - `CT-006` `PKG_COMMON_UTIL.FUNC_CALC_TAX` (3Lv (~Facade), D=1, LOC≈7)
  - `CT-007` `PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE` (2Lv (~Function), D=0, LOC≈26)
  - `CT-008` `PKG_COMMON_UTIL.FUNC_UNUSED_LEGACY_PING` (2Lv (~Function) *(보류 후보)*, D=0, LOC≈4)

## 2. 담당자별 부하 균형 요약

| 담당자 (`Owner`) | 할당 도메인 | 총 가중치 |
| :--- | :--- | ---: |
| `alice` | `order` | 119 |
| `bob` | `settlement` | 63 |
| `carol` | `inventory` | 61 |

## 3. 도메인 슬라이스 상세 & 개별 실행 파일

| 도메인 | 담당자 | 프로시저 수 | 예상 LOC | 가중치 | 전용 테이블 (`Allow Write`) | Read-Only 의존 | `.phase` 템플릿 |
| :--- | :--- | ---: | ---: | ---: | :--- | :--- | :--- |
| `inventory` | `carol` | 4 | 150 | 61 | `TB_INV_HIST` | `common`, `shared` | `state/slices/inventory.phase` |
| `order` | `alice` | 6 | 398 | 119 | - | `common`, `inventory`, `shared` | `state/slices/order.phase` |
| `settlement` | `bob` | 3 | 156 | 63 | `TB_SETTLE_MST` | `common`, `shared` | `state/slices/settlement.phase` |

## 4. 개별 로컬 실행 방법

```bash
# 1) 본인 담당 슬라이스 브랜치 생성
python3 scripts/phase_git.py start --phase 2 --owner <owner> --domain <domain>

# 2) 설정 파일 복사 및 실행
cp state/slices/<domain>.phase .phase
# 이후 /phase 실행 (단일 실행 또는 자동 검증)

# 3) 쓰기 범위 검증 후 커밋 / Push / PR 생성
python3 scripts/phase_git.py finish --owner <owner> --allow src/main/,src/test/,state/requests/ --message "feat(phase2): migrate <domain> slice" --push --pr
```
