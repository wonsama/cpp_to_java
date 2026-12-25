# Exception Labels (`CALLABLE` 예외 및 주의 구간 라벨 기준)

`CALLABLE` 호출은 **100% 미사용**이 기본 원칙입니다. 대용량 처리나 DB 고유 기능 등으로 인해 일반 MyBatis CRUD로 단순 전환이 어렵거나 주의가 필요한 구간에는 아래 예외 라벨을 `state/call_tree.md`와 소스 코드(`@LegacyNote` / Javadoc)에 반드시 기록하고 대체안을 명시합니다.

| 라벨 코드 | 발생 사유 (예시) | 권장 대체안 | 담당 계층/유의사항 |
| :--- | :--- | :--- | :--- |
| **`[EX-PERF]`** | 대용량 `BULK COLLECT / FORALL`, 수십만 건 Cursor 루프 | SQL 집합 연산(`MERGE`, `INSERT ... SELECT`) 재작성 또는 `ExecutorType.BATCH` / Spring Batch 청크 처리 | `03_leaf_logic_lv2` 이상에서 검토, 후속 성능 튜닝 대상 추적 |
| **`[EX-DBFUNC]`** | DB 내부 전용 함수, 시퀀스 채번, 암호화 패키지 호출 | 단일 `SELECT` 쿼리 래핑(`CALLABLE` 아님) 또는 Java 암호화 모듈 / 공통 채번 유틸로 이관 | `02_core_mapper_lv1`에서 비-CALLABLE `selectOne*` 래핑 또는 공통 모듈 분리 |
| **`[EX-TX]`** | 루프 내부 `COMMIT/ROLLBACK`, `PRAGMA AUTONOMOUS_TRANSACTION` | 별도 Spring Bean의 `@Transactional(propagation = Propagation.REQUIRES_NEW)` 분리 또는 처리 단위 재설계 | 동일 클래스 self-invocation 금지, `04_facade_lv3` / `05_orchestrator_lv4` 경계 확인 |
| **`[EX-DYN]`** | `EXECUTE IMMEDIATE` 등 프로시저 내부 동적 SQL | MyBatis `<if>`, `<choose>`, `<where>` 태그로 정적화 전환 | SQL Injection 보안 검토 병행 (`${}` 사용 금지, `#{}` 바인딩 원칙) |
| **`[EX-DEAD]`** | C++ 및 타 패키지 어디에서도 호출되지 않는 미사용 로직 | 전환 제외 (`DEPRECATED` 라벨링 후 이관 대상에서 드롭) | 호출처 부재 근거를 `state/call_tree.md`에 기록 |

## 라벨 표기 규칙
1. **Call Tree (`state/call_tree.md`):** 복수 사유 해당 시 공백으로 구분해 모두 기입 (예: `[EX-PERF] [EX-TX]`).
2. **Java/XML 소스:** `@LegacyNote("[EX-PERF] 사유 및 대체안 메모")` 또는 XML 주석 `<!-- [EX-DYN] ... -->`로 표기.
3. **Gate 검증:** `06_reviewer_verifier`는 `state/call_tree.md`에 라벨링된 모든 항목이 구현 소스의 `@LegacyNote`와 일치하는지 교차 검증한다.
