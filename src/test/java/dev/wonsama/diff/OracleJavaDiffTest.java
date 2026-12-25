package dev.wonsama.diff;

import dev.wonsama.common.exception.OraApplicationException;
import dev.wonsama.dto.order.OrderListItemRes;
import dev.wonsama.dto.settlement.SettleSummaryRes;
import dev.wonsama.service.lv2.common.CalcVatFunction;
import dev.wonsama.service.lv2.common.CustGradeNameFunction;
import dev.wonsama.service.lv2.common.GetDiscountRateFunction;
import dev.wonsama.service.lv2.inventory.CheckStockFunction;
import dev.wonsama.service.lv2.order.CalcLineAmtFunction;
import dev.wonsama.service.lv2.settlement.GetSettleSummaryProcedure;
import dev.wonsama.service.lv3.order.GetOrderListFacade;
import dev.wonsama.service.lv4.order.CancelOrderOrchestrator;
import dev.wonsama.service.lv4.order.PlaceOrderMainOrchestrator;
import dev.wonsama.service.lv4.settlement.RunDailySettleBatchOrchestrator;
import oracle.jdbc.OracleTypes;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/**
 * AS-IS Oracle PL/SQL vs TO-BE Java Service 실DB 병행 검증(Diff) 통합 테스트 (Gate 3).
 *
 * <p>NOTE: {@code CallableStatement}는 오직 AS-IS Oracle 프로시저 호출 및 비교 검증 목적으로
 * 본 테스트 클래스({@code src/test/}) 내부에서만 사용한다. ({@code src/main/}에는 {@code CALLABLE} 0건)
 *
 * <p>실행 예:
 * <pre>{@code
 * export JAVA_HOME="$(/usr/libexec/java_home -v 11)"
 * set -a && source .env && set +a
 * RUN_DB_DIFF_TEST=true ./mvnw test -Plocal -Dtest=OracleJavaDiffTest
 * }</pre>
 */
@SpringBootTest
@ActiveProfiles("local")
@EnabledIfEnvironmentVariable(named = "RUN_DB_DIFF_TEST", matches = "true")
class OracleJavaDiffTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private CalcVatFunction calcVatFunction;

    @Autowired
    private CustGradeNameFunction custGradeNameFunction;

    @Autowired
    private GetDiscountRateFunction getDiscountRateFunction;

    @Autowired
    private CheckStockFunction checkStockFunction;

    @Autowired
    private CalcLineAmtFunction calcLineAmtFunction;

    @Autowired
    private GetOrderListFacade getOrderListFacade;

    @Autowired
    private PlaceOrderMainOrchestrator placeOrderMainOrchestrator;

    @Autowired
    private CancelOrderOrchestrator cancelOrderOrchestrator;

    @Autowired
    private RunDailySettleBatchOrchestrator runDailySettleBatchOrchestrator;

    @Autowired
    private GetSettleSummaryProcedure getSettleSummaryProcedure;

    @Test
    void diffFnCalcVat() throws Exception {
        Object[][] cases = {
                {new BigDecimal("10000"), "T"},
                {new BigDecimal("10000"), "E"},
                {BigDecimal.ZERO, "T"},
                {new BigDecimal("-500"), "T"},
                {new BigDecimal("12345"), "T"},
                {new BigDecimal("12355"), "T"},
                {new BigDecimal("1005"), "T"},
                {new BigDecimal("999"), null}
        };

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ ? = call FN_CALC_VAT(?, ?) }")) {
            cs.registerOutParameter(1, Types.NUMERIC);
            for (Object[] c : cases) {
                BigDecimal supply = (BigDecimal) c[0];
                String taxType = (String) c[1];

                cs.setBigDecimal(2, supply);
                if (taxType == null) {
                    cs.setNull(3, Types.CHAR);
                } else {
                    cs.setString(3, taxType);
                }
                cs.execute();
                BigDecimal oracleVal = cs.getBigDecimal(1);
                BigDecimal javaVal = calcVatFunction.calcVat(supply, taxType);

                assertThat(javaVal)
                        .as("FN_CALC_VAT(%s, %s)", supply, taxType)
                        .isEqualByComparingTo(oracleVal);
            }
        }
    }

    @Test
    void diffFnGetCustGradeName() throws Exception {
        String[] cases = {"VIP", "GOLD", "SILVER", "BRONZE", null, "OTHER", "  vip  ", ""};

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ ? = call FN_GET_CUST_GRADE_NAME(?) }")) {
            cs.registerOutParameter(1, Types.VARCHAR);
            for (String grade : cases) {
                if (grade == null) {
                    cs.setNull(2, Types.VARCHAR);
                } else {
                    cs.setString(2, grade);
                }
                cs.execute();
                String oracleVal = cs.getString(1);
                String javaVal = custGradeNameFunction.getCustGradeName(grade);

                assertThat(javaVal)
                        .as("FN_GET_CUST_GRADE_NAME(%s)", grade)
                        .isEqualTo(oracleVal);
            }
        }
    }

    @Test
    void diffFuncGetDiscountRate() throws Exception {
        String[] custIds = {"CUST001", "CUST002", "CUST003", "CUST004", "NO_SUCH"};

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ ? = call PKG_COMMON_UTIL.FUNC_GET_DISCOUNT_RATE(?) }")) {
            cs.registerOutParameter(1, Types.NUMERIC);
            for (String custId : custIds) {
                cs.setString(2, custId);
                cs.execute();
                BigDecimal oracleVal = cs.getBigDecimal(1);
                BigDecimal javaVal = getDiscountRateFunction.getDiscountRate(custId);

                assertThat(javaVal)
                        .as("FUNC_GET_DISCOUNT_RATE(%s)", custId)
                        .isEqualByComparingTo(oracleVal);
            }
        }
    }

    @Test
    void diffFuncCheckStock() throws Exception {
        Object[][] normalCases = {
                {"ITEM-A01", 1L},
                {"ITEM-C03", 999999L},
                {"ITEM-Z99", 1L}
        };

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ ? = call PKG_INVENTORY.FUNC_CHECK_STOCK(?, ?, ?) }")) {
            cs.registerOutParameter(1, Types.CHAR);
            cs.registerOutParameter(4, Types.NUMERIC);

            for (Object[] c : normalCases) {
                String itemCd = (String) c[0];
                long reqQty = (Long) c[1];

                cs.setString(2, itemCd);
                cs.setLong(3, reqQty);
                cs.execute();
                String oracleYn = cs.getString(1).trim();
                long oracleShortage = cs.getLong(4);

                CheckStockFunction.CheckStockResult javaRes = checkStockFunction.checkStock(itemCd, reqQty);
                assertThat(javaRes.getAvailableYn())
                        .as("FUNC_CHECK_STOCK(%s, %d) availYn", itemCd, reqQty)
                        .isEqualTo(oracleYn);
                assertThat(javaRes.getShortageQty())
                        .as("FUNC_CHECK_STOCK(%s, %d) shortageQty", itemCd, reqQty)
                        .isEqualTo(oracleShortage);
            }

            // Error -20101 (Item not found)
            int oraErrNotFound = invokeCheckStockExpectError(cs, "NO_SUCH_ITEM", 1L);
            OraApplicationException javaExNotFound = catchThrowableOfType(
                    () -> checkStockFunction.checkStock("NO_SUCH_ITEM", 1L), OraApplicationException.class);
            assertThat(oraErrNotFound).isEqualTo(20101);
            assertThat(javaExNotFound).isNotNull();
            assertThat(javaExNotFound.getErrorCode()).isEqualTo(-20101);

            // Error -20102 (Non-positive qty)
            int oraErrQty = invokeCheckStockExpectError(cs, "ITEM-A01", 0L);
            OraApplicationException javaExQty = catchThrowableOfType(
                    () -> checkStockFunction.checkStock("ITEM-A01", 0L), OraApplicationException.class);
            assertThat(oraErrQty).isEqualTo(20102);
            assertThat(javaExQty).isNotNull();
            assertThat(javaExQty.getErrorCode()).isEqualTo(-20102);
        }
    }

    private int invokeCheckStockExpectError(CallableStatement cs, String itemCd, long reqQty) {
        try {
            cs.setString(2, itemCd);
            cs.setLong(3, reqQty);
            cs.execute();
            throw new AssertionError("Expected SQLException for " + itemCd + ", " + reqQty);
        } catch (SQLException ex) {
            return ex.getErrorCode();
        }
    }

    @Test
    void diffFuncCalcLineAmt() throws Exception {
        Object[][] normalCases = {
                {2L, new BigDecimal("10000"), new BigDecimal("0.1000")},
                {3L, new BigDecimal("3333.50"), new BigDecimal("0.0500")},
                {1L, new BigDecimal("15000"), BigDecimal.ZERO}
        };

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ ? = call PKG_ORDER.FUNC_CALC_LINE_AMT(?, ?, ?, ?) }")) {
            cs.registerOutParameter(1, Types.NUMERIC);
            cs.registerOutParameter(5, Types.NUMERIC);

            for (Object[] c : normalCases) {
                long qty = (Long) c[0];
                BigDecimal unitPrice = (BigDecimal) c[1];
                BigDecimal discRate = (BigDecimal) c[2];

                cs.setLong(2, qty);
                cs.setBigDecimal(3, unitPrice);
                cs.setBigDecimal(4, discRate);
                cs.execute();
                BigDecimal oracleGross = cs.getBigDecimal(1);
                BigDecimal oracleDisc = cs.getBigDecimal(5);

                CalcLineAmtFunction.CalcLineAmtResult javaRes = calcLineAmtFunction.calcLineAmt(qty, unitPrice, discRate);
                assertThat(javaRes.getGrossAmt())
                        .as("FUNC_CALC_LINE_AMT(%d, %s, %s) gross", qty, unitPrice, discRate)
                        .isEqualByComparingTo(oracleGross);
                assertThat(javaRes.getDiscAmt())
                        .as("FUNC_CALC_LINE_AMT(%d, %s, %s) disc", qty, unitPrice, discRate)
                        .isEqualByComparingTo(oracleDisc);
            }

            // Error -20203
            int oraErr20203 = invokeCalcLineExpectError(cs, 0L, new BigDecimal("1000"), BigDecimal.ZERO);
            OraApplicationException javaEx20203 = catchThrowableOfType(
                    () -> calcLineAmtFunction.calcLineAmt(0L, new BigDecimal("1000"), BigDecimal.ZERO),
                    OraApplicationException.class);
            assertThat(oraErr20203).isEqualTo(20203);
            assertThat(javaEx20203).isNotNull();
            assertThat(javaEx20203.getErrorCode()).isEqualTo(-20203);

            // Error -20204
            int oraErr20204 = invokeCalcLineExpectError(cs, 1L, new BigDecimal("1000"), new BigDecimal("1.5"));
            OraApplicationException javaEx20204 = catchThrowableOfType(
                    () -> calcLineAmtFunction.calcLineAmt(1L, new BigDecimal("1000"), new BigDecimal("1.5")),
                    OraApplicationException.class);
            assertThat(oraErr20204).isEqualTo(20204);
            assertThat(javaEx20204).isNotNull();
            assertThat(javaEx20204.getErrorCode()).isEqualTo(-20204);
        }
    }

    private int invokeCalcLineExpectError(CallableStatement cs, long qty, BigDecimal unitPrice, BigDecimal discRate) {
        try {
            cs.setLong(2, qty);
            cs.setBigDecimal(3, unitPrice);
            cs.setBigDecimal(4, discRate);
            cs.execute();
            throw new AssertionError("Expected SQLException for FUNC_CALC_LINE_AMT");
        } catch (SQLException ex) {
            return ex.getErrorCode();
        }
    }

    @Test
    void diffProcGetOrderListWithPagingAndGradeName() throws Exception {
        // Check both page 1 and page 2 with pageSize=2, plus unfiltered
        compareOrderList(null, null, null, null, null, 1, 2);
        compareOrderList(null, null, null, null, null, 2, 2);
        compareOrderList(null, "CONFIRMED", "20261201", "20261231", null, 1, 20);
    }

    private void compareOrderList(String custId, String status, String fromDate, String toDate,
                                  BigDecimal minNetAmt, int pageNo, int pageSize) throws Exception {
        long oracleTotal;
        List<Map<String, Object>> oracleRows = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall(
                     "{ call PKG_ORDER.PROC_GET_ORDER_LIST(?, ?, ?, ?, ?, ?, ?, ?, ?) }")) {
            setNullableString(cs, 1, custId);
            setNullableString(cs, 2, status);
            setNullableString(cs, 3, fromDate);
            setNullableString(cs, 4, toDate);
            if (minNetAmt == null) {
                cs.setNull(5, Types.NUMERIC);
            } else {
                cs.setBigDecimal(5, minNetAmt);
            }
            cs.setInt(6, pageNo);
            cs.setInt(7, pageSize);
            cs.registerOutParameter(8, Types.NUMERIC);
            cs.registerOutParameter(9, OracleTypes.CURSOR);
            cs.execute();

            oracleTotal = cs.getLong(8);
            try (ResultSet rs = (ResultSet) cs.getObject(9)) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("ORDER_NO", rs.getString("ORDER_NO"));
                    row.put("CUST_ID", rs.getString("CUST_ID"));
                    row.put("CUST_NAME", rs.getString("CUST_NAME"));
                    row.put("CUST_GRADE_NAME", rs.getString("CUST_GRADE_NAME"));
                    row.put("ORDER_DATE", rs.getString("ORDER_DATE"));
                    row.put("ORDER_STATUS", rs.getString("ORDER_STATUS"));
                    row.put("GROSS_AMT", rs.getBigDecimal("GROSS_AMT"));
                    row.put("DISCOUNT_AMT", rs.getBigDecimal("DISCOUNT_AMT"));
                    row.put("TAX_AMT", rs.getBigDecimal("TAX_AMT"));
                    row.put("NET_AMT", rs.getBigDecimal("NET_AMT"));
                    row.put("MEMO", rs.getString("MEMO"));
                    oracleRows.add(row);
                }
            }
        }

        GetOrderListFacade.GetOrderListResult javaRes =
                getOrderListFacade.getOrderList(custId, status, fromDate, toDate, minNetAmt, pageNo, pageSize);

        assertThat(javaRes.getTotalCnt()).isEqualTo(oracleTotal);
        assertThat(javaRes.getItems()).hasSize(oracleRows.size());

        for (int i = 0; i < oracleRows.size(); i++) {
            Map<String, Object> o = oracleRows.get(i);
            OrderListItemRes j = javaRes.getItems().get(i);
            assertThat(j.getOrderNo()).isEqualTo(o.get("ORDER_NO"));
            assertThat(j.getCustId()).isEqualTo(o.get("CUST_ID"));
            assertThat(j.getCustName()).isEqualTo(o.get("CUST_NAME"));
            assertThat(j.getCustGradeName()).isEqualTo(o.get("CUST_GRADE_NAME"));
            assertThat(j.getOrderDate()).isEqualTo(o.get("ORDER_DATE"));
            assertThat(j.getOrderStatus()).isEqualTo(o.get("ORDER_STATUS"));
            assertThat(j.getGrossAmt()).isEqualByComparingTo((BigDecimal) o.get("GROSS_AMT"));
            assertThat(j.getDiscountAmt()).isEqualByComparingTo((BigDecimal) o.get("DISCOUNT_AMT"));
            assertThat(j.getTaxAmt()).isEqualByComparingTo((BigDecimal) o.get("TAX_AMT"));
            assertThat(j.getNetAmt()).isEqualByComparingTo((BigDecimal) o.get("NET_AMT"));
            assertThat(j.getMemo()).isEqualTo(o.get("MEMO"));
        }
    }

    @Test
    void diffPlaceOrderMainAndCancelOrderEndToEnd() throws Exception {
        String custId = "CUST001";
        String orderDate = "20991231";
        String itemsSpec = "ITEM-A01:1|ITEM-B02:1";
        String oraOrderNo = "DIFFORA2099123101";
        String javaOrderNo = "DIFFJAV2099123101";

        long maxAuditIdBefore;
        BigDecimal baseBalance;
        long baseStockA;
        long baseStockB;

        try (Connection conn = dataSource.getConnection()) {
            maxAuditIdBefore = queryLong(conn, "SELECT NVL(MAX(LOG_ID), 0) FROM TB_AUDIT_LOG");
            baseBalance = queryBigDecimal(conn, "SELECT BALANCE_AMT FROM TB_CUST WHERE CUST_ID = ?", custId);
            baseStockA = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-A01");
            baseStockB = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-B02");
        }

        try {
            // 1. AS-IS Oracle place order
            BigDecimal oraNetAmt;
            int oraErrCode;
            String oraErrMsg;
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try (CallableStatement cs = conn.prepareCall(
                        "{ call PKG_ORDER.PROC_PLACE_ORDER_MAIN(?, ?, ?, ?, ?, ?, ?, ?) }")) {
                    cs.setString(1, custId);
                    cs.setString(2, orderDate);
                    cs.setString(3, itemsSpec);
                    cs.setString(4, "diff test oracle");
                    cs.setString(5, oraOrderNo);
                    cs.registerOutParameter(5, Types.VARCHAR);
                    cs.registerOutParameter(6, Types.NUMERIC);
                    cs.registerOutParameter(7, Types.NUMERIC);
                    cs.registerOutParameter(8, Types.VARCHAR);
                    cs.execute();
                    conn.commit();

                    oraOrderNo = cs.getString(5);
                    oraNetAmt = cs.getBigDecimal(6);
                    oraErrCode = cs.getInt(7);
                    oraErrMsg = cs.getString(8);
                } finally {
                    conn.setAutoCommit(true);
                }
            }

            BigDecimal balAfterOra;
            long stockAAfterOra;
            long stockBAfterOra;
            Map<String, Object> oraMst;
            List<Map<String, Object>> oraDtls;
            try (Connection conn = dataSource.getConnection()) {
                balAfterOra = queryBigDecimal(conn, "SELECT BALANCE_AMT FROM TB_CUST WHERE CUST_ID = ?", custId);
                stockAAfterOra = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-A01");
                stockBAfterOra = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-B02");
                oraMst = queryOrderMst(conn, oraOrderNo);
                oraDtls = queryOrderDtls(conn, oraOrderNo);
            }

            // 2. TO-BE Java place order
            PlaceOrderMainOrchestrator.PlaceOrderMainResult javaPlaceRes =
                    placeOrderMainOrchestrator.placeOrderMain(custId, orderDate, itemsSpec, "diff test java", javaOrderNo);

            assertThat(javaPlaceRes.getErrCode()).isEqualTo(oraErrCode).isEqualTo(0);
            assertThat(javaPlaceRes.getErrMsg()).isEqualTo(oraErrMsg);
            assertThat(javaPlaceRes.getOrderNo()).isEqualTo(javaOrderNo);
            assertThat(javaPlaceRes.getNetAmt()).isEqualByComparingTo(oraNetAmt);

            BigDecimal balAfterJava;
            long stockAAfterJava;
            long stockBAfterJava;
            Map<String, Object> javaMst;
            List<Map<String, Object>> javaDtls;
            try (Connection conn = dataSource.getConnection()) {
                balAfterJava = queryBigDecimal(conn, "SELECT BALANCE_AMT FROM TB_CUST WHERE CUST_ID = ?", custId);
                stockAAfterJava = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-A01");
                stockBAfterJava = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-B02");
                javaMst = queryOrderMst(conn, javaOrderNo);
                javaDtls = queryOrderDtls(conn, javaOrderNo);
            }

            // Compare deltas
            assertThat(balAfterJava.subtract(balAfterOra)).isEqualByComparingTo(balAfterOra.subtract(baseBalance));
            assertThat(stockAAfterJava - stockAAfterOra).isEqualTo(stockAAfterOra - baseStockA).isEqualTo(-1L);
            assertThat(stockBAfterJava - stockBAfterOra).isEqualTo(stockBAfterOra - baseStockB).isEqualTo(-1L);

            // Compare master amounts/status
            assertThat(javaMst.get("ORDER_STATUS")).isEqualTo(oraMst.get("ORDER_STATUS"));
            assertThat((BigDecimal) javaMst.get("GROSS_AMT")).isEqualByComparingTo((BigDecimal) oraMst.get("GROSS_AMT"));
            assertThat((BigDecimal) javaMst.get("DISCOUNT_AMT")).isEqualByComparingTo((BigDecimal) oraMst.get("DISCOUNT_AMT"));
            assertThat((BigDecimal) javaMst.get("TAX_AMT")).isEqualByComparingTo((BigDecimal) oraMst.get("TAX_AMT"));
            assertThat((BigDecimal) javaMst.get("NET_AMT")).isEqualByComparingTo((BigDecimal) oraMst.get("NET_AMT"));

            // Compare details
            assertThat(javaDtls).hasSize(oraDtls.size()).hasSize(2);
            for (int i = 0; i < oraDtls.size(); i++) {
                Map<String, Object> o = oraDtls.get(i);
                Map<String, Object> j = javaDtls.get(i);
                assertThat(j.get("LINE_SEQ")).isEqualTo(o.get("LINE_SEQ"));
                assertThat(j.get("ITEM_CD")).isEqualTo(o.get("ITEM_CD"));
                assertThat(j.get("ORDER_QTY")).isEqualTo(o.get("ORDER_QTY"));
                assertThat((BigDecimal) j.get("UNIT_PRICE")).isEqualByComparingTo((BigDecimal) o.get("UNIT_PRICE"));
                assertThat((BigDecimal) j.get("DISCOUNT_RATE")).isEqualByComparingTo((BigDecimal) o.get("DISCOUNT_RATE"));
                assertThat((BigDecimal) j.get("LINE_GROSS_AMT")).isEqualByComparingTo((BigDecimal) o.get("LINE_GROSS_AMT"));
                assertThat((BigDecimal) j.get("LINE_DISC_AMT")).isEqualByComparingTo((BigDecimal) o.get("LINE_DISC_AMT"));
                assertThat((BigDecimal) j.get("LINE_TAX_AMT")).isEqualByComparingTo((BigDecimal) o.get("LINE_TAX_AMT"));
                assertThat((BigDecimal) j.get("LINE_NET_AMT")).isEqualByComparingTo((BigDecimal) o.get("LINE_NET_AMT"));
                assertThat(j.get("LINE_STATUS")).isEqualTo(o.get("LINE_STATUS"));
            }

            // 3. Cancel both orders and verify exact parity + baseline restoration
            int oraReleased;
            BigDecimal oraRefund;
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try (CallableStatement cs = conn.prepareCall("{ call PKG_ORDER.PROC_CANCEL_ORDER(?, ?, ?, ?) }")) {
                    cs.setString(1, oraOrderNo);
                    cs.setString(2, "diff cancel");
                    cs.registerOutParameter(3, Types.NUMERIC);
                    cs.registerOutParameter(4, Types.NUMERIC);
                    cs.execute();
                    conn.commit();
                    oraReleased = cs.getInt(3);
                    oraRefund = cs.getBigDecimal(4);
                } finally {
                    conn.setAutoCommit(true);
                }
            }

            CancelOrderOrchestrator.CancelOrderResult javaCancelRes =
                    cancelOrderOrchestrator.cancelOrder(javaOrderNo, "diff cancel");

            assertThat(javaCancelRes.getReleasedCnt()).isEqualTo(oraReleased).isEqualTo(2);
            assertThat(javaCancelRes.getRefundAmt()).isEqualByComparingTo(oraRefund);

            try (Connection conn = dataSource.getConnection()) {
                BigDecimal finalBalance = queryBigDecimal(conn, "SELECT BALANCE_AMT FROM TB_CUST WHERE CUST_ID = ?", custId);
                long finalStockA = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-A01");
                long finalStockB = queryLong(conn, "SELECT STOCK_QTY FROM TB_ITEM WHERE ITEM_CD = ?", "ITEM-B02");
                Map<String, Object> oraCanceled = queryOrderMst(conn, oraOrderNo);
                Map<String, Object> javaCanceled = queryOrderMst(conn, javaOrderNo);

                assertThat(finalBalance).isEqualByComparingTo(baseBalance);
                assertThat(finalStockA).isEqualTo(baseStockA);
                assertThat(finalStockB).isEqualTo(baseStockB);
                assertThat(javaCanceled.get("ORDER_STATUS")).isEqualTo(oraCanceled.get("ORDER_STATUS")).isEqualTo("CANCELLED");

                String oraMemoNorm = String.valueOf(oraCanceled.get("MEMO")).replace("diff test oracle", "diff test");
                String javaMemoNorm = String.valueOf(javaCanceled.get("MEMO")).replace("diff test java", "diff test");
                assertThat(javaMemoNorm).isEqualTo(oraMemoNorm);
            }
        } finally {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    deleteSyntheticOrder(conn, oraOrderNo);
                    deleteSyntheticOrder(conn, javaOrderNo);
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE TB_CUST SET BALANCE_AMT = ? WHERE CUST_ID = ?")) {
                        ps.setBigDecimal(1, baseBalance);
                        ps.setString(2, custId);
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("UPDATE TB_ITEM SET STOCK_QTY = ? WHERE ITEM_CD = ?")) {
                        ps.setLong(1, baseStockA);
                        ps.setString(2, "ITEM-A01");
                        ps.executeUpdate();
                        ps.setLong(1, baseStockB);
                        ps.setString(2, "ITEM-B02");
                        ps.executeUpdate();
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM TB_AUDIT_LOG WHERE LOG_ID > ?")) {
                        ps.setLong(1, maxAuditIdBefore);
                        ps.executeUpdate();
                    }
                    conn.commit();
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        }
    }

    @Test
    void diffDailySettleBatchAndSettleSummary() throws Exception {
        String settleDate = "20261224";
        long maxAuditIdBefore;
        List<Object[]> settleBackup = new ArrayList<>();

        try (Connection conn = dataSource.getConnection()) {
            maxAuditIdBefore = queryLong(conn, "SELECT NVL(MAX(LOG_ID), 0) FROM TB_AUDIT_LOG");
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT SETTLE_DATE, CUST_ID, SETTLE_NO, ORDER_CNT, GROSS_AMT, DISCOUNT_AMT, "
                            + "TAX_AMT, NET_AMT, SETTLE_STATUS, REG_DT, UPD_DT "
                            + "FROM TB_SETTLE_MST WHERE SETTLE_DATE = ?")) {
                ps.setString(1, settleDate);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Object[] row = new Object[11];
                        for (int i = 0; i < 11; i++) {
                            row[i] = rs.getObject(i + 1);
                        }
                        settleBackup.add(row);
                    }
                }
            }
        }

        try {
            // 1. AS-IS Oracle batch
            int oraProcCnt;
            BigDecimal oraTotNet;
            int oraErrCode;
            String oraErrMsg;
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try (CallableStatement cs = conn.prepareCall(
                        "{ call PKG_SETTLEMENT.PROC_RUN_DAILY_SETTLE_BATCH(?, ?, ?, ?, ?) }")) {
                    cs.setString(1, settleDate);
                    cs.registerOutParameter(2, Types.NUMERIC);
                    cs.registerOutParameter(3, Types.NUMERIC);
                    cs.registerOutParameter(4, Types.NUMERIC);
                    cs.registerOutParameter(5, Types.VARCHAR);
                    cs.execute();
                    conn.commit();

                    oraProcCnt = cs.getInt(2);
                    oraTotNet = cs.getBigDecimal(3);
                    oraErrCode = cs.getInt(4);
                    oraErrMsg = cs.getString(5);
                } finally {
                    conn.setAutoCommit(true);
                }
            }

            List<Map<String, Object>> oraSummary = queryOracleSettleSummary(settleDate, settleDate);

            // 2. TO-BE Java batch
            RunDailySettleBatchOrchestrator.RunDailySettleBatchResult javaBatchRes =
                    runDailySettleBatchOrchestrator.runDailySettleBatch(settleDate);

            assertThat(javaBatchRes.getErrCode()).isEqualTo(oraErrCode).isEqualTo(0);
            assertThat(javaBatchRes.getErrMsg()).isEqualTo(oraErrMsg);
            assertThat(javaBatchRes.getProcCnt()).isEqualTo(oraProcCnt);
            assertThat(javaBatchRes.getTotNetAmt()).isEqualByComparingTo(oraTotNet);

            // 3. Compare PROC_GET_SETTLE_SUMMARY vs GetSettleSummaryProcedure
            List<SettleSummaryRes> javaSummary = getSettleSummaryProcedure.getSettleSummary(settleDate, settleDate);
            assertThat(javaSummary).hasSize(oraSummary.size());

            for (int i = 0; i < oraSummary.size(); i++) {
                Map<String, Object> o = oraSummary.get(i);
                SettleSummaryRes j = javaSummary.get(i);
                assertThat(j.getSettleDate()).isEqualTo(o.get("SETTLE_DATE"));
                assertThat(j.getCustCnt()).isEqualTo(((Number) o.get("CUST_CNT")).longValue());
                assertThat(j.getTotalOrderCnt()).isEqualTo(((Number) o.get("TOTAL_ORDER_CNT")).longValue());
                assertThat(j.getTotalGrossAmt()).isEqualByComparingTo((BigDecimal) o.get("TOTAL_GROSS_AMT"));
                assertThat(j.getTotalDiscAmt()).isEqualByComparingTo((BigDecimal) o.get("TOTAL_DISC_AMT"));
                assertThat(j.getTotalTaxAmt()).isEqualByComparingTo((BigDecimal) o.get("TOTAL_TAX_AMT"));
                assertThat(j.getTotalNetAmt()).isEqualByComparingTo((BigDecimal) o.get("TOTAL_NET_AMT"));
                assertThat(j.getVipNetAmt()).isEqualByComparingTo((BigDecimal) o.get("VIP_NET_AMT"));
            }
        } finally {
            try (Connection conn = dataSource.getConnection()) {
                conn.setAutoCommit(false);
                try {
                    try (PreparedStatement del = conn.prepareStatement("DELETE FROM TB_SETTLE_MST WHERE SETTLE_DATE = ?")) {
                        del.setString(1, settleDate);
                        del.executeUpdate();
                    }
                    if (!settleBackup.isEmpty()) {
                        try (PreparedStatement ins = conn.prepareStatement(
                                "INSERT INTO TB_SETTLE_MST (SETTLE_DATE, CUST_ID, SETTLE_NO, ORDER_CNT, "
                                        + "GROSS_AMT, DISCOUNT_AMT, TAX_AMT, NET_AMT, SETTLE_STATUS, REG_DT, UPD_DT) "
                                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                            for (Object[] row : settleBackup) {
                                for (int i = 0; i < 11; i++) {
                                    ins.setObject(i + 1, row[i]);
                                }
                                ins.addBatch();
                            }
                            ins.executeBatch();
                        }
                    }
                    try (PreparedStatement ps = conn.prepareStatement("DELETE FROM TB_AUDIT_LOG WHERE LOG_ID > ?")) {
                        ps.setLong(1, maxAuditIdBefore);
                        ps.executeUpdate();
                    }
                    conn.commit();
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        }
    }

    private List<Map<String, Object>> queryOracleSettleSummary(String fromDate, String toDate) throws Exception {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             CallableStatement cs = conn.prepareCall("{ call PKG_SETTLEMENT.PROC_GET_SETTLE_SUMMARY(?, ?, ?) }")) {
            cs.setString(1, fromDate);
            cs.setString(2, toDate);
            cs.registerOutParameter(3, OracleTypes.CURSOR);
            cs.execute();
            try (ResultSet rs = (ResultSet) cs.getObject(3)) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("SETTLE_DATE", rs.getString("SETTLE_DATE"));
                    row.put("CUST_CNT", rs.getLong("CUST_CNT"));
                    row.put("TOTAL_ORDER_CNT", rs.getLong("TOTAL_ORDER_CNT"));
                    row.put("TOTAL_GROSS_AMT", rs.getBigDecimal("TOTAL_GROSS_AMT"));
                    row.put("TOTAL_DISC_AMT", rs.getBigDecimal("TOTAL_DISC_AMT"));
                    row.put("TOTAL_TAX_AMT", rs.getBigDecimal("TOTAL_TAX_AMT"));
                    row.put("TOTAL_NET_AMT", rs.getBigDecimal("TOTAL_NET_AMT"));
                    row.put("VIP_NET_AMT", rs.getBigDecimal("VIP_NET_AMT"));
                    rows.add(row);
                }
            }
        }
        return rows;
    }

    private void deleteSyntheticOrder(Connection conn, String orderNo) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM TB_INV_HIST WHERE ORDER_NO = ?")) {
            ps.setString(1, orderNo);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM TB_ORDER_DTL WHERE ORDER_NO = ?")) {
            ps.setString(1, orderNo);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM TB_ORDER_MST WHERE ORDER_NO = ?")) {
            ps.setString(1, orderNo);
            ps.executeUpdate();
        }
    }

    private Map<String, Object> queryOrderMst(Connection conn, String orderNo) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT ORDER_NO, CUST_ID, ORDER_DATE, ORDER_STATUS, GROSS_AMT, DISCOUNT_AMT, TAX_AMT, NET_AMT, MEMO "
                        + "FROM TB_ORDER_MST WHERE ORDER_NO = ?")) {
            ps.setString(1, orderNo);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).as("TB_ORDER_MST row exists for %s", orderNo).isTrue();
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("ORDER_NO", rs.getString("ORDER_NO"));
                map.put("CUST_ID", rs.getString("CUST_ID"));
                map.put("ORDER_DATE", rs.getString("ORDER_DATE"));
                map.put("ORDER_STATUS", rs.getString("ORDER_STATUS"));
                map.put("GROSS_AMT", rs.getBigDecimal("GROSS_AMT"));
                map.put("DISCOUNT_AMT", rs.getBigDecimal("DISCOUNT_AMT"));
                map.put("TAX_AMT", rs.getBigDecimal("TAX_AMT"));
                map.put("NET_AMT", rs.getBigDecimal("NET_AMT"));
                map.put("MEMO", rs.getString("MEMO"));
                return map;
            }
        }
    }

    private List<Map<String, Object>> queryOrderDtls(Connection conn, String orderNo) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT LINE_SEQ, ITEM_CD, ORDER_QTY, UNIT_PRICE, DISCOUNT_RATE, "
                        + "LINE_GROSS_AMT, LINE_DISC_AMT, LINE_TAX_AMT, LINE_NET_AMT, LINE_STATUS "
                        + "FROM TB_ORDER_DTL WHERE ORDER_NO = ? ORDER BY LINE_SEQ")) {
            ps.setString(1, orderNo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("LINE_SEQ", rs.getInt("LINE_SEQ"));
                    map.put("ITEM_CD", rs.getString("ITEM_CD"));
                    map.put("ORDER_QTY", rs.getLong("ORDER_QTY"));
                    map.put("UNIT_PRICE", rs.getBigDecimal("UNIT_PRICE"));
                    map.put("DISCOUNT_RATE", rs.getBigDecimal("DISCOUNT_RATE"));
                    map.put("LINE_GROSS_AMT", rs.getBigDecimal("LINE_GROSS_AMT"));
                    map.put("LINE_DISC_AMT", rs.getBigDecimal("LINE_DISC_AMT"));
                    map.put("LINE_TAX_AMT", rs.getBigDecimal("LINE_TAX_AMT"));
                    map.put("LINE_NET_AMT", rs.getBigDecimal("LINE_NET_AMT"));
                    map.put("LINE_STATUS", rs.getString("LINE_STATUS"));
                    rows.add(map);
                }
            }
        }
        return rows;
    }

    private long queryLong(Connection conn, String sql, String... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getLong(1);
            }
        }
    }

    private BigDecimal queryBigDecimal(Connection conn, String sql, String... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getBigDecimal(1);
            }
        }
    }

    private void setNullableString(CallableStatement cs, int idx, String value) throws SQLException {
        if (value == null) {
            cs.setNull(idx, Types.VARCHAR);
        } else {
            cs.setString(idx, value);
        }
    }
}
