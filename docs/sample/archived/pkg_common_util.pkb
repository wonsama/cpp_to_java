CREATE OR REPLACE PACKAGE BODY PKG_COMMON_UTIL AS

    PROCEDURE PROC_WRITE_AUDIT_LOG (
        p_pkg_name   IN VARCHAR2,
        p_proc_name  IN VARCHAR2,
        p_log_level  IN VARCHAR2,
        p_err_code   IN NUMBER,
        p_ref_key    IN VARCHAR2,
        p_log_msg    IN VARCHAR2
    ) IS
        PRAGMA AUTONOMOUS_TRANSACTION;
        v_safe_level VARCHAR2(10);
        v_safe_msg   VARCHAR2(1000);
    BEGIN
        v_safe_level := UPPER(NVL(p_log_level, 'INFO'));
        IF v_safe_level NOT IN ('INFO', 'WARN', 'ERROR') THEN
            v_safe_level := 'INFO';
        END IF;

        v_safe_msg := SUBSTR(NVL(p_log_msg, '(empty message)'), 1, 1000);

        INSERT INTO TB_AUDIT_LOG (
            LOG_ID, PKG_NAME, PROC_NAME, LOG_LEVEL, ERR_CODE, REF_KEY, LOG_MSG, REG_DT
        ) VALUES (
            SEQ_AUDIT_LOG.NEXTVAL,
            SUBSTR(NVL(p_pkg_name, 'UNKNOWN'), 1, 50),
            SUBSTR(NVL(p_proc_name, 'UNKNOWN'), 1, 80),
            v_safe_level,
            p_err_code,
            SUBSTR(p_ref_key, 1, 50),
            v_safe_msg,
            SYSDATE
        );

        COMMIT;
    EXCEPTION
        WHEN OTHERS THEN
            -- Never break caller transaction because audit logging failed
            ROLLBACK;
    END PROC_WRITE_AUDIT_LOG;

    FUNCTION FUNC_NEXT_ORDER_NO (
        p_order_date IN VARCHAR2
    ) RETURN VARCHAR2 IS
        v_prefix VARCHAR2(8);
        v_seq    NUMBER(10, 0);
    BEGIN
        IF p_order_date IS NULL OR LENGTH(TRIM(p_order_date)) <> 8 THEN
            v_prefix := TO_CHAR(SYSDATE, 'YYYYMMDD');
        ELSE
            v_prefix := TRIM(p_order_date);
        END IF;

        SELECT SEQ_ORDER_NO.NEXTVAL
          INTO v_seq
          FROM DUAL;

        RETURN 'ORD' || v_prefix || LPAD(TO_CHAR(v_seq), 6, '0');
    END FUNC_NEXT_ORDER_NO;

    FUNCTION FUNC_CALC_TAX (
        p_supply_amt IN NUMBER,
        p_tax_type   IN CHAR
    ) RETURN NUMBER IS
        v_tax NUMBER(15, 2);
    BEGIN
        IF NVL(p_supply_amt, 0) <= 0 THEN
            RETURN 0;
        END IF;

        IF UPPER(NVL(TRIM(p_tax_type), 'T')) = 'E' THEN
            v_tax := 0;
        ELSE
            -- Standard 10% VAT rounded to nearest integer (KRW convention)
            v_tax := ROUND(p_supply_amt * 0.10, 0);
        END IF;

        RETURN v_tax;
    END FUNC_CALC_TAX;

    FUNCTION FUNC_GET_DISCOUNT_RATE (
        p_cust_id IN VARCHAR2
    ) RETURN NUMBER IS
        v_grade VARCHAR2(10);
        v_rate  NUMBER(5, 4);
    BEGIN
        SELECT CUST_GRADE
          INTO v_grade
          FROM TB_CUST
         WHERE CUST_ID = p_cust_id;

        IF v_grade = 'VIP' THEN
            v_rate := 0.1000;
        ELSIF v_grade = 'GOLD' THEN
            v_rate := 0.0500;
        ELSIF v_grade = 'SILVER' THEN
            v_rate := 0.0200;
        ELSE
            v_rate := 0.0000;
        END IF;

        RETURN v_rate;
    EXCEPTION
        WHEN NO_DATA_FOUND THEN
            RETURN 0.0000;
    END FUNC_GET_DISCOUNT_RATE;

    FUNCTION FUNC_UNUSED_LEGACY_PING RETURN VARCHAR2 IS
    BEGIN
        RETURN 'LEGACY_PONG_9I';
    END FUNC_UNUSED_LEGACY_PING;

END PKG_COMMON_UTIL;
/
