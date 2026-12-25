CREATE OR REPLACE FUNCTION FN_FORMAT_ORDER_NO (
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
END FN_FORMAT_ORDER_NO;
/
