-- Local Oracle Docker initialization script (executed once on first volume creation)
-- All application SQL/DDL placed here must stay compatible with Oracle 9i syntax rules (see AGENTS.md 7.2.3).
-- Align DBTIMEZONE with Korea Standard Time (+09:00); OS TZ=Asia/Seoul is set via docker-compose.yml.
ALTER DATABASE SET TIME_ZONE = '+09:00';
SELECT 'Oracle local DB initialized (DBTIMEZONE=+09:00)' AS init_status FROM DUAL;
