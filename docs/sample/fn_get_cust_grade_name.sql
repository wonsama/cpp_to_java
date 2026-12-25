CREATE OR REPLACE FUNCTION FN_GET_CUST_GRADE_NAME (
    p_cust_grade IN VARCHAR2
) RETURN VARCHAR2 IS
    v_name VARCHAR2(30);
BEGIN
    SELECT DECODE(UPPER(NVL(TRIM(p_cust_grade), 'BRONZE')),
                  'VIP',    'VIP Customer',
                  'GOLD',   'Gold Member',
                  'SILVER', 'Silver Member',
                  'BRONZE', 'Bronze Member',
                  'Unknown Grade')
      INTO v_name
      FROM DUAL;

    RETURN v_name;
END FN_GET_CUST_GRADE_NAME;
/
