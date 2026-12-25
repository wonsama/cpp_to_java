CREATE OR REPLACE PACKAGE PKG_ORDER AS
    -- ========================================================================
    -- Order creation, dynamic search, credit validation, cancellation
    -- Target Oracle: 9i (9.2.x)
    -- ========================================================================

    -- Leaf calculation (2Lv ~Function)
    FUNCTION FUNC_CALC_LINE_AMT (
        p_qty           IN NUMBER,
        p_unit_price    IN NUMBER,
        p_discount_rate IN NUMBER,
        p_disc_amt      OUT NUMBER
    ) RETURN NUMBER;

    -- 2Lv ~Procedure: validate customer status and credit limit with IN OUT remaining credit
    PROCEDURE PROC_VALIDATE_ORDER_CREDIT (
        p_cust_id       IN     VARCHAR2,
        p_add_amt       IN     NUMBER,
        p_remain_credit IN OUT NUMBER
    );

    -- [EX-DYN] Dynamic SQL search returning SYS_REFCURSOR with ROWNUM paging (Oracle 9i)
    PROCEDURE PROC_GET_ORDER_LIST (
        p_cust_id      IN  VARCHAR2,
        p_order_status IN  VARCHAR2,
        p_from_date    IN  VARCHAR2,
        p_to_date      IN  VARCHAR2,
        p_min_net_amt  IN  NUMBER,
        p_page_no      IN  NUMBER,
        p_page_size    IN  NUMBER,
        p_total_cnt    OUT NUMBER,
        p_result_cur   OUT SYS_REFCURSOR
    );

    -- 3Lv ~Facade (Depth 2): create single order line + adjust stock + calculate tax
    PROCEDURE PROC_CREATE_ORDER_ITEM (
        p_order_no      IN     VARCHAR2,
        p_line_seq      IN     NUMBER,
        p_item_cd       IN     VARCHAR2,
        p_order_qty     IN     NUMBER,
        p_discount_rate IN     NUMBER,
        p_line_gross    OUT    NUMBER,
        p_line_disc     OUT    NUMBER,
        p_line_tax      OUT    NUMBER,
        p_line_net      IN OUT NUMBER
    );

    -- 3Lv ~Facade (Depth 3): cancel order, release inventory, refund balance, audit log
    PROCEDURE PROC_CANCEL_ORDER (
        p_order_no      IN  VARCHAR2,
        p_reason        IN  VARCHAR2,
        p_released_cnt  OUT NUMBER,
        p_refund_amt    OUT NUMBER
    );

    -- 4Lv ~Orchestrator (C++ Entry Point): place full order with SAVEPOINT / ROLLBACK TO
    -- Pipe-delimited item spec for Oracle 9i C++ call compatibility: "ITEM-A01:2|ITEM-B02:1"
    PROCEDURE PROC_PLACE_ORDER_MAIN (
        p_cust_id       IN     VARCHAR2,
        p_order_date    IN     VARCHAR2,
        p_items_spec    IN     VARCHAR2,
        p_memo          IN     VARCHAR2,
        p_order_no      IN OUT VARCHAR2,
        p_net_amt       OUT    NUMBER,
        p_err_code      OUT    NUMBER,
        p_err_msg       OUT    VARCHAR2
    );

END PKG_ORDER;
/
