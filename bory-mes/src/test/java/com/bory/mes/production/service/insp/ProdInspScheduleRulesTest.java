package com.bory.mes.production.service.insp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import com.bory.mes.production.domain.ProdInspPlan;
import com.bory.mes.production.service.insp.ProdInspScheduleRules;
import org.junit.jupiter.api.Test;

class ProdInspScheduleRulesTest
{
    @Test
    void malformedFixedTimesFailsValidationWithFormatError()
    {
        ProdInspPlan plan = plan(ProdInspScheduleRules.RULE_FIXED_TIME);
        plan.setFixedTimes("not-a-json");

        String error = ProdInspScheduleRules.validate(plan);

        assertNotNull(error);
        assertTrue(error.contains("格式非法"), error);
    }

    @Test
    void malformedShiftCodesFailsValidationWithFormatError()
    {
        ProdInspPlan plan = plan(ProdInspScheduleRules.RULE_SHIFT);
        plan.setShiftCodes("[EARLY,");

        String error = ProdInspScheduleRules.validate(plan);

        assertNotNull(error);
        assertTrue(error.contains("格式非法"), error);
    }

    @Test
    void blankShiftCodesStillReportsEmpty()
    {
        ProdInspPlan plan = plan(ProdInspScheduleRules.RULE_SHIFT);

        String error = ProdInspScheduleRules.validate(plan);

        assertNotNull(error);
        assertTrue(error.contains("不能为空"), error);
    }

    @Test
    void shiftRuleExpandsKnownShiftTimes()
    {
        ProdInspPlan plan = plan(ProdInspScheduleRules.RULE_SHIFT);
        plan.setShiftCodes("[\"EARLY\",\"NIGHT\"]");

        List<LocalDateTime> times = ProdInspScheduleRules.expand(plan,
                LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 23, 59));

        assertEquals(2, times.size());
        assertTrue(times.contains(LocalDateTime.of(2026, 12, 1, 8, 30)));
        assertTrue(times.contains(LocalDateTime.of(2026, 12, 1, 0, 30)));
    }

    @Test
    void malformedConfigDoesNotBreakExpand()
    {
        ProdInspPlan plan = plan(ProdInspScheduleRules.RULE_SHIFT);
        plan.setShiftCodes("{\"bad\":true}");

        List<LocalDateTime> times = ProdInspScheduleRules.expand(plan,
                LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 23, 59));

        assertTrue(times.isEmpty());
    }

    private ProdInspPlan plan(String ruleType)
    {
        ProdInspPlan plan = new ProdInspPlan();
        plan.setPlanCode("PIT-TEST");
        plan.setRuleType(ruleType);
        return plan;
    }
}
