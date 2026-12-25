-- ============================================================================
-- Sample Schema DDL (Oracle 9i 9.2.x Compatible)
-- Purpose: Test/practice baseline for 6-Agent Oracle PL/SQL -> Java(MyBatis) migration
-- Note   : Avoids 10g+ / 11g+ / 12c+ features (no IDENTITY, no REGEXP, no LISTAGG, etc.)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Sequences (Oracle 9i standard PK/number generation)
-- ----------------------------------------------------------------------------
CREATE SEQUENCE SEQ_ORDER_NO
    START WITH 1
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE SEQUENCE SEQ_INV_HIST
    START WITH 1
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE SEQUENCE SEQ_SETTLE_NO
    START WITH 1
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

CREATE SEQUENCE SEQ_AUDIT_LOG
    START WITH 1
    INCREMENT BY 1
    NOCACHE
    NOCYCLE;

-- ----------------------------------------------------------------------------
-- 1. TB_CUST : Customer master
-- ----------------------------------------------------------------------------
CREATE TABLE TB_CUST (
    CUST_ID         VARCHAR2(20)    NOT NULL,
    CUST_NAME       VARCHAR2(100)   NOT NULL,
    CUST_GRADE      VARCHAR2(10)    DEFAULT 'BRONZE' NOT NULL,
    CUST_STATUS     VARCHAR2(10)    DEFAULT 'ACTIVE' NOT NULL,
    CREDIT_LIMIT    NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    BALANCE_AMT     NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    EMAIL           VARCHAR2(120),
    REG_DT          DATE            DEFAULT SYSDATE  NOT NULL,
    UPD_DT          DATE,
    CONSTRAINT PK_TB_CUST PRIMARY KEY (CUST_ID),
    CONSTRAINT CK_TB_CUST_GRADE CHECK (CUST_GRADE IN ('BRONZE', 'SILVER', 'GOLD', 'VIP')),
    CONSTRAINT CK_TB_CUST_STATUS CHECK (CUST_STATUS IN ('ACTIVE', 'HOLD', 'CLOSED'))
);

-- ----------------------------------------------------------------------------
-- 2. TB_ITEM : Item master
-- ----------------------------------------------------------------------------
CREATE TABLE TB_ITEM (
    ITEM_CD         VARCHAR2(20)    NOT NULL,
    ITEM_NAME       VARCHAR2(150)   NOT NULL,
    UNIT_PRICE      NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    STOCK_QTY       NUMBER(12, 0)   DEFAULT 0        NOT NULL,
    SAFE_STOCK_QTY  NUMBER(12, 0)   DEFAULT 10       NOT NULL,
    TAX_TYPE        CHAR(1)         DEFAULT 'T'      NOT NULL, -- T: Taxable(10%), E: Exempt(0%)
    SALE_YN         CHAR(1)         DEFAULT 'Y'      NOT NULL,
    REG_DT          DATE            DEFAULT SYSDATE  NOT NULL,
    UPD_DT          DATE,
    CONSTRAINT PK_TB_ITEM PRIMARY KEY (ITEM_CD),
    CONSTRAINT CK_TB_ITEM_TAX CHECK (TAX_TYPE IN ('T', 'E')),
    CONSTRAINT CK_TB_ITEM_SALE CHECK (SALE_YN IN ('Y', 'N'))
);

-- ----------------------------------------------------------------------------
-- 3. TB_ORDER_MST : Order header
-- ----------------------------------------------------------------------------
CREATE TABLE TB_ORDER_MST (
    ORDER_NO        VARCHAR2(20)    NOT NULL,
    CUST_ID         VARCHAR2(20)    NOT NULL,
    ORDER_DATE      VARCHAR2(8)     NOT NULL, -- YYYYMMDD
    ORDER_STATUS    VARCHAR2(15)    DEFAULT 'CREATED' NOT NULL, -- CREATED, CONFIRMED, CANCELLED
    GROSS_AMT       NUMBER(15, 2)   DEFAULT 0         NOT NULL,
    DISCOUNT_AMT    NUMBER(15, 2)   DEFAULT 0         NOT NULL,
    TAX_AMT         NUMBER(15, 2)   DEFAULT 0         NOT NULL,
    NET_AMT         NUMBER(15, 2)   DEFAULT 0         NOT NULL,
    MEMO            VARCHAR2(400),
    REG_DT          DATE            DEFAULT SYSDATE   NOT NULL,
    UPD_DT          DATE,
    CONSTRAINT PK_TB_ORDER_MST PRIMARY KEY (ORDER_NO),
    CONSTRAINT FK_ORDER_MST_CUST FOREIGN KEY (CUST_ID) REFERENCES TB_CUST (CUST_ID),
    CONSTRAINT CK_ORDER_MST_STATUS CHECK (ORDER_STATUS IN ('CREATED', 'CONFIRMED', 'CANCELLED'))
);

CREATE INDEX IX_TB_ORDER_MST_01 ON TB_ORDER_MST (ORDER_DATE, CUST_ID);
CREATE INDEX IX_TB_ORDER_MST_02 ON TB_ORDER_MST (ORDER_STATUS);

-- ----------------------------------------------------------------------------
-- 4. TB_ORDER_DTL : Order line items
-- ----------------------------------------------------------------------------
CREATE TABLE TB_ORDER_DTL (
    ORDER_NO        VARCHAR2(20)    NOT NULL,
    LINE_SEQ        NUMBER(5, 0)    NOT NULL,
    ITEM_CD         VARCHAR2(20)    NOT NULL,
    ORDER_QTY       NUMBER(12, 0)   NOT NULL,
    UNIT_PRICE      NUMBER(15, 2)   NOT NULL,
    DISCOUNT_RATE   NUMBER(5, 4)    DEFAULT 0        NOT NULL, -- e.g. 0.0500 = 5%
    LINE_GROSS_AMT  NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    LINE_DISC_AMT   NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    LINE_TAX_AMT    NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    LINE_NET_AMT    NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    LINE_STATUS     VARCHAR2(15)    DEFAULT 'ACTIVE' NOT NULL,
    REG_DT          DATE            DEFAULT SYSDATE  NOT NULL,
    CONSTRAINT PK_TB_ORDER_DTL PRIMARY KEY (ORDER_NO, LINE_SEQ),
    CONSTRAINT FK_ORDER_DTL_MST FOREIGN KEY (ORDER_NO) REFERENCES TB_ORDER_MST (ORDER_NO),
    CONSTRAINT FK_ORDER_DTL_ITEM FOREIGN KEY (ITEM_CD) REFERENCES TB_ITEM (ITEM_CD),
    CONSTRAINT CK_ORDER_DTL_QTY CHECK (ORDER_QTY > 0),
    CONSTRAINT CK_ORDER_DTL_STATUS CHECK (LINE_STATUS IN ('ACTIVE', 'CANCELLED'))
);

-- ----------------------------------------------------------------------------
-- 5. TB_INV_HIST : Inventory movement history
-- ----------------------------------------------------------------------------
CREATE TABLE TB_INV_HIST (
    HIST_ID         NUMBER(15, 0)   NOT NULL,
    ITEM_CD         VARCHAR2(20)    NOT NULL,
    ORDER_NO        VARCHAR2(20),
    MOVE_TYPE       VARCHAR2(10)    NOT NULL, -- IN, OUT, RESERVE, RELEASE
    MOVE_QTY        NUMBER(12, 0)   NOT NULL,
    BEFORE_QTY      NUMBER(12, 0)   NOT NULL,
    AFTER_QTY       NUMBER(12, 0)   NOT NULL,
    REMARK          VARCHAR2(200),
    REG_DT          DATE            DEFAULT SYSDATE NOT NULL,
    CONSTRAINT PK_TB_INV_HIST PRIMARY KEY (HIST_ID),
    CONSTRAINT FK_INV_HIST_ITEM FOREIGN KEY (ITEM_CD) REFERENCES TB_ITEM (ITEM_CD),
    CONSTRAINT CK_INV_HIST_TYPE CHECK (MOVE_TYPE IN ('IN', 'OUT', 'RESERVE', 'RELEASE'))
);

CREATE INDEX IX_TB_INV_HIST_01 ON TB_INV_HIST (ITEM_CD, REG_DT);

-- ----------------------------------------------------------------------------
-- 6. TB_SETTLE_MST : Daily customer settlement aggregation
-- ----------------------------------------------------------------------------
CREATE TABLE TB_SETTLE_MST (
    SETTLE_DATE     VARCHAR2(8)     NOT NULL, -- YYYYMMDD
    CUST_ID         VARCHAR2(20)    NOT NULL,
    SETTLE_NO       VARCHAR2(20)    NOT NULL,
    ORDER_CNT       NUMBER(10, 0)   DEFAULT 0        NOT NULL,
    GROSS_AMT       NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    DISCOUNT_AMT    NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    TAX_AMT         NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    NET_AMT         NUMBER(15, 2)   DEFAULT 0        NOT NULL,
    SETTLE_STATUS   VARCHAR2(15)    DEFAULT 'DONE'   NOT NULL,
    REG_DT          DATE            DEFAULT SYSDATE  NOT NULL,
    UPD_DT          DATE,
    CONSTRAINT PK_TB_SETTLE_MST PRIMARY KEY (SETTLE_DATE, CUST_ID),
    CONSTRAINT UK_TB_SETTLE_NO UNIQUE (SETTLE_NO),
    CONSTRAINT FK_SETTLE_CUST FOREIGN KEY (CUST_ID) REFERENCES TB_CUST (CUST_ID)
);

-- ----------------------------------------------------------------------------
-- 7. TB_AUDIT_LOG : Autonomous transaction audit and error log
-- ----------------------------------------------------------------------------
CREATE TABLE TB_AUDIT_LOG (
    LOG_ID          NUMBER(15, 0)   NOT NULL,
    PKG_NAME        VARCHAR2(50)    NOT NULL,
    PROC_NAME       VARCHAR2(80)    NOT NULL,
    LOG_LEVEL       VARCHAR2(10)    NOT NULL, -- INFO, WARN, ERROR
    ERR_CODE        NUMBER(10, 0),
    REF_KEY         VARCHAR2(50),
    LOG_MSG         VARCHAR2(1000)  NOT NULL,
    REG_DT          DATE            DEFAULT SYSDATE NOT NULL,
    CONSTRAINT PK_TB_AUDIT_LOG PRIMARY KEY (LOG_ID),
    CONSTRAINT CK_AUDIT_LEVEL CHECK (LOG_LEVEL IN ('INFO', 'WARN', 'ERROR'))
);
