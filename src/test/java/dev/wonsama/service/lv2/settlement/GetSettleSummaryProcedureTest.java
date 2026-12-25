package dev.wonsama.service.lv2.settlement;

import dev.wonsama.dto.settlement.SettleSummaryCond;
import dev.wonsama.dto.settlement.SettleSummaryRes;
import dev.wonsama.service.lv1.settlement.SettleMstSelect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetSettleSummaryProcedureTest {

    @Mock
    private SettleMstSelect settleMstSelect;

    @Test
    void delegatesDateRangeCondToSettleMstSelect() {
        GetSettleSummaryProcedure proc = new GetSettleSummaryProcedure(settleMstSelect);
        SettleSummaryRes row = new SettleSummaryRes();
        row.setSettleDate("20261225");
        row.setCustCnt(2L);
        row.setTotalNetAmt(new BigDecimal("150000"));
        when(settleMstSelect.selectListSettleSummary(any(SettleSummaryCond.class)))
                .thenReturn(Collections.singletonList(row));

        List<SettleSummaryRes> result = proc.getSettleSummary("20261201", "20261225");

        ArgumentCaptor<SettleSummaryCond> captor = ArgumentCaptor.forClass(SettleSummaryCond.class);
        verify(settleMstSelect).selectListSettleSummary(captor.capture());
        assertThat(captor.getValue().getFromDate()).isEqualTo("20261201");
        assertThat(captor.getValue().getToDate()).isEqualTo("20261225");
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSettleDate()).isEqualTo("20261225");
        assertThat(result.get(0).getTotalNetAmt()).isEqualByComparingTo("150000");
    }
}
