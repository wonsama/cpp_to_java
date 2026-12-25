CREATE OR REPLACE FUNCTION FN_CALC_VAT (
    p_supply_amt IN NUMBER,
    p_tax_type   IN CHAR
) RETURN NUMBER IS
    v_vat NUMBER(15, 2);
BEGIN
    IF NVL(p_supply_amt, 0) <= 0 THEN
        RETURN 0;
    END IF;

    IF UPPER(NVL(TRIM(p_tax_type), 'T')) = 'E' THEN
        v_vat := 0;
    ELSE
        v_vat := ROUND(p_supply_amt * 0.10, 0);
    END IF;

    RETURN v_vat;
END FN_CALC_VAT;
/
