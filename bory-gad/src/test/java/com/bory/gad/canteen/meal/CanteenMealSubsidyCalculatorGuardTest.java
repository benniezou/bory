package com.bory.gad.canteen.meal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.mapper.CanteenEmployeeSubsidyMapper;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealSubsidyCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 补贴计算器守卫：资格校验、规则适用范围与优先级、固定/比例/全额与封顶、快照输出。 */
class CanteenMealSubsidyCalculatorGuardTest extends CanteenMealGuardTestBase {

    private static final LocalDate MEAL_DATE = LocalDate.of(2026, 12, 17);

    private CanteenEmployeeEligibilityMapper eligibilityMapper;

    private CanteenEmployeeSubsidyMapper employeeSubsidyMapper;

    private CanteenSubsidyRuleMapper ruleMapper;

    private CanteenMealSubsidyCalculator calculator;

    @BeforeEach
    void setUp() {
        eligibilityMapper = mock(CanteenEmployeeEligibilityMapper.class);
        employeeSubsidyMapper = mock(CanteenEmployeeSubsidyMapper.class);
        ruleMapper = mock(CanteenSubsidyRuleMapper.class);
        calculator = new CanteenMealSubsidyCalculator(eligibilityMapper, employeeSubsidyMapper,
                ruleMapper);
    }

    private CanteenEmployeeSubsidy qualification(long id, long ruleId) {
        CanteenEmployeeSubsidy subsidy = new CanteenEmployeeSubsidy();
        subsidy.setId(id);
        subsidy.setCompanyId(1L);
        subsidy.setEmployeeId(100L);
        subsidy.setSubsidyRuleId(ruleId);
        subsidy.setValidFrom(LocalDate.of(2026, 1, 1));
        subsidy.setValidTo(LocalDate.of(2026, 12, 31));
        subsidy.setSubsidyStatus(CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        subsidy.setSourceType(CanteenMealConstants.SOURCE_MANUAL);
        return subsidy;
    }

    private CanteenSubsidyRule rule(long id, String method) {
        CanteenSubsidyRule rule = new CanteenSubsidyRule();
        rule.setId(id);
        rule.setCompanyId(1L);
        rule.setSubsidyCode("R-00" + id);
        rule.setSubsidyName("补贴规则" + id);
        rule.setSubsidyMethod(method);
        rule.setCurrencyCode("CNY");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setEffectiveTo(LocalDate.of(2026, 12, 31));
        rule.setStatus(CanteenMealConstants.RULE_STATUS_ACTIVE);
        return rule;
    }

    private CanteenMealSubsidyCalculator.Result calculate(Long employeeId, Long departmentId,
                                                          BigDecimal gross) {
        return calculator.calculate(1L, 10L, 2L, employeeId, departmentId, "EMPLOYEE", MEAL_DATE, gross);
    }

    @Test
    void calculate_nonEmployeeOrMissingEmployeeYieldsZeroWithoutQueries() {
        CanteenMealSubsidyCalculator.Result visitor = calculator.calculate(1L, 10L, 2L, 100L, 5L,
                "VISITOR", MEAL_DATE, new BigDecimal("20"));
        assertFalse(visitor.isApplied());
        assertEquals(new BigDecimal("0.00"), visitor.getSubsidyAmount());
        assertEquals(new BigDecimal("20.00"), visitor.getGrossAmount());
        assertEquals(CanteenMealConstants.ELIGIBILITY_REQUIRED, visitor.getEligibilityStatus());
        assertEquals(CanteenMealConstants.QUALIFICATION_NONE, visitor.getQualificationStatus());
        assertNull(visitor.getRuleId());

        CanteenMealSubsidyCalculator.Result anonymous = calculate(null, 5L, new BigDecimal("20"));
        assertFalse(anonymous.isApplied());
        assertEquals(new BigDecimal("0.00"), anonymous.getSubsidyAmount());
        assertEquals(CanteenMealConstants.ELIGIBILITY_REQUIRED, anonymous.getEligibilityStatus());
        verify(eligibilityMapper, never()).selectCount(any());
        verify(employeeSubsidyMapper, never()).selectList(any());
        verify(ruleMapper, never()).selectById(any());
    }

    @Test
    void calculate_invalidEligibilityRecordRejectsMealRecord() {
        when(eligibilityMapper.selectCount(any())).thenReturn(0L, 2L);
        assertEquals("员工就餐资格无效或已失效，无法记录员工就餐",
                assertThrows(ServiceException.class, () -> calculate(100L, 5L, new BigDecimal("20")))
                        .getMessage());
        verify(employeeSubsidyMapper, never()).selectList(any());
    }

    @Test
    void calculate_missingEligibilityConfigurationAllowsRecordWithZeroSubsidy() {
        when(eligibilityMapper.selectCount(any())).thenReturn(0L, 0L);
        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));
        assertFalse(result.isApplied());
        assertEquals(new BigDecimal("0.00"), result.getSubsidyAmount());
        assertEquals(CanteenMealConstants.ELIGIBILITY_NOT_CONFIGURED, result.getEligibilityStatus());
        assertEquals(CanteenMealConstants.QUALIFICATION_NONE, result.getQualificationStatus());
        verify(employeeSubsidyMapper, never()).selectList(any());
    }

    @Test
    void calculate_noActiveQualificationYieldsZero() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of());
        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));
        assertFalse(result.isApplied());
        assertEquals(new BigDecimal("0.00"), result.getSubsidyAmount());
        assertEquals(CanteenMealConstants.ELIGIBILITY_ACTIVE, result.getEligibilityStatus());
        assertEquals(CanteenMealConstants.QUALIFICATION_NONE, result.getQualificationStatus());
        verify(ruleMapper, never()).selectById(any());
    }

    @Test
    void calculate_fixedAmountRuleAppliesAndFillsSnapshotFields() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule rule = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        rule.setSubsidyAmount(new BigDecimal("8.5"));
        rule.setMaxSubsidyAmount(new BigDecimal("30"));
        when(ruleMapper.selectById(500L)).thenReturn(rule);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));

        assertTrue(result.isApplied());
        assertEquals(new BigDecimal("8.50"), result.getSubsidyAmount());
        assertEquals(CanteenMealConstants.ELIGIBILITY_ACTIVE, result.getEligibilityStatus());
        assertEquals(CanteenMealConstants.QUALIFICATION_ACTIVE, result.getQualificationStatus());
        assertEquals(900L, result.getEmployeeSubsidyId());
        assertEquals(500L, result.getRuleId());
        assertEquals("R-00500", result.getRuleCode());
        assertEquals("补贴规则500", result.getRuleName());
        assertEquals(CanteenMealConstants.METHOD_FIXED_AMOUNT, result.getSubsidyMethod());
        assertEquals(new BigDecimal("8.5"), result.getRuleSubsidyAmount());
        assertNull(result.getRuleSubsidyRate());
        assertEquals(new BigDecimal("30"), result.getMaxSubsidyAmount());
    }

    @Test
    void calculate_rateRuleRoundsHalfUpToTwoDecimals() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule rule = rule(500L, CanteenMealConstants.METHOD_RATE);
        rule.setSubsidyRate(new BigDecimal("0.3333"));
        when(ruleMapper.selectById(500L)).thenReturn(rule);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20.00"));

        assertTrue(result.isApplied());
        assertEquals(new BigDecimal("6.67"), result.getSubsidyAmount());
        assertEquals(new BigDecimal("0.3333"), result.getRuleSubsidyRate());
        assertNull(result.getRuleSubsidyAmount());
    }

    @Test
    void calculate_fullSubsidyCappedByMaxAmount() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule rule = rule(500L, CanteenMealConstants.METHOD_FULL_SUBSIDY);
        rule.setMaxSubsidyAmount(new BigDecimal("15"));
        when(ruleMapper.selectById(500L)).thenReturn(rule);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("30"));

        assertTrue(result.isApplied());
        assertEquals(new BigDecimal("15.00"), result.getSubsidyAmount());
        assertEquals(CanteenMealConstants.METHOD_FULL_SUBSIDY, result.getSubsidyMethod());
    }

    @Test
    void calculate_fixedAmountGreaterThanGrossCappedByGross() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule rule = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        rule.setSubsidyAmount(new BigDecimal("50"));
        when(ruleMapper.selectById(500L)).thenReturn(rule);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));

        assertTrue(result.isApplied());
        assertEquals(new BigDecimal("20.00"), result.getSubsidyAmount());
    }

    @Test
    void calculate_outOfScopeRulesAreSkippedAndUnavailableReported() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule periodMismatch = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        periodMismatch.setSubsidyAmount(new BigDecimal("10"));
        periodMismatch.setMealPeriodId(9L);
        when(ruleMapper.selectById(500L)).thenReturn(periodMismatch);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));
        assertFalse(result.isApplied());
        assertEquals(new BigDecimal("0.00"), result.getSubsidyAmount());
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                result.getQualificationStatus());
        assertEquals(CanteenMealConstants.ELIGIBILITY_ACTIVE, result.getEligibilityStatus());

        CanteenSubsidyRule deptMismatch = rule(501L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        deptMismatch.setSubsidyAmount(new BigDecimal("10"));
        deptMismatch.setDepartmentId(99L);
        when(ruleMapper.selectById(501L)).thenReturn(deptMismatch);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(901L, 501L)));
        CanteenMealSubsidyCalculator.Result deptResult = calculate(100L, 5L, new BigDecimal("20"));
        assertFalse(deptResult.isApplied());
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                deptResult.getQualificationStatus());
    }

    @Test
    void calculate_skipsInactiveOrExpiredRulesAndUsesFirstAvailableByPriority() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any()))
                .thenReturn(List.of(qualification(900L, 500L), qualification(901L, 501L)));
        CanteenSubsidyRule inactive = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        inactive.setStatus(CanteenMealConstants.RULE_STATUS_INACTIVE);
        inactive.setSubsidyAmount(new BigDecimal("10"));
        when(ruleMapper.selectById(500L)).thenReturn(inactive);
        CanteenSubsidyRule future = rule(501L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        future.setEffectiveFrom(LocalDate.of(2027, 1, 1));
        future.setSubsidyAmount(new BigDecimal("12"));
        when(ruleMapper.selectById(501L)).thenReturn(future);

        CanteenMealSubsidyCalculator.Result unavailable = calculate(100L, 5L, new BigDecimal("20"));
        assertFalse(unavailable.isApplied());
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                unavailable.getQualificationStatus());

        CanteenSubsidyRule expiredByDate = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        expiredByDate.setEffectiveTo(LocalDate.of(2026, 12, 16));
        expiredByDate.setSubsidyAmount(new BigDecimal("10"));
        when(ruleMapper.selectById(500L)).thenReturn(expiredByDate);
        CanteenSubsidyRule available = rule(501L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        available.setSubsidyAmount(new BigDecimal("12"));
        when(ruleMapper.selectById(501L)).thenReturn(available);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));
        assertTrue(result.isApplied());
        assertEquals(501L, result.getRuleId());
        assertEquals(901L, result.getEmployeeSubsidyId());
        assertEquals(new BigDecimal("12.00"), result.getSubsidyAmount());
    }

    @Test
    void calculate_firstEligibleQualificationWins() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any()))
                .thenReturn(List.of(qualification(900L, 500L), qualification(901L, 501L)));
        CanteenSubsidyRule first = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        first.setSubsidyAmount(new BigDecimal("10"));
        CanteenSubsidyRule second = rule(501L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        second.setSubsidyAmount(new BigDecimal("99"));
        when(ruleMapper.selectById(500L)).thenReturn(first);
        when(ruleMapper.selectById(501L)).thenReturn(second);

        CanteenMealSubsidyCalculator.Result result = calculate(100L, 5L, new BigDecimal("20"));

        assertEquals(500L, result.getRuleId());
        assertEquals(900L, result.getEmployeeSubsidyId());
        assertEquals(new BigDecimal("10.00"), result.getSubsidyAmount());
        verify(ruleMapper, never()).selectById(501L);
    }

    @Test
    void calculate_blankRuleDataAndWrongCompanyTreatedAsUnavailable() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule wrongCompany = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        wrongCompany.setCompanyId(9L);
        wrongCompany.setSubsidyAmount(new BigDecimal("10"));
        when(ruleMapper.selectById(500L)).thenReturn(wrongCompany);
        assertFalse(calculate(100L, 5L, new BigDecimal("20")).isApplied());

        CanteenSubsidyRule noAmount = rule(500L, CanteenMealConstants.METHOD_FIXED_AMOUNT);
        when(ruleMapper.selectById(500L)).thenReturn(noAmount);
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                calculate(100L, 5L, new BigDecimal("20")).getQualificationStatus());

        CanteenSubsidyRule noRate = rule(500L, CanteenMealConstants.METHOD_RATE);
        when(ruleMapper.selectById(500L)).thenReturn(noRate);
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                calculate(100L, 5L, new BigDecimal("20")).getQualificationStatus());

        CanteenSubsidyRule unknownMethod = rule(500L, "UNKNOWN");
        when(ruleMapper.selectById(500L)).thenReturn(unknownMethod);
        assertEquals(CanteenMealConstants.QUALIFICATION_RULE_UNAVAILABLE,
                calculate(100L, 5L, new BigDecimal("20")).getQualificationStatus());
    }

    @Test
    void calculate_toSnapshotContainsRuleAndEligibilityFacts() {
        when(eligibilityMapper.selectCount(any())).thenReturn(1L);
        when(employeeSubsidyMapper.selectList(any())).thenReturn(List.of(qualification(900L, 500L)));
        CanteenSubsidyRule rule = rule(500L, CanteenMealConstants.METHOD_RATE);
        rule.setSubsidyRate(new BigDecimal("0.25"));
        rule.setMaxSubsidyAmount(new BigDecimal("8"));
        when(ruleMapper.selectById(500L)).thenReturn(rule);

        Map<String, Object> snapshot = calculate(100L, 5L, new BigDecimal("30")).toSnapshot();

        assertEquals(true, snapshot.get("applied"));
        assertEquals("30.00", snapshot.get("grossAmount"));
        assertEquals("7.50", snapshot.get("subsidyAmount"));
        assertEquals(CanteenMealConstants.ELIGIBILITY_ACTIVE, snapshot.get("eligibilityStatus"));
        assertEquals(CanteenMealConstants.QUALIFICATION_ACTIVE, snapshot.get("qualificationStatus"));
        assertEquals(900L, snapshot.get("employeeSubsidyId"));
        assertEquals(500L, snapshot.get("ruleId"));
        assertEquals("R-00500", snapshot.get("ruleCode"));
        assertEquals("补贴规则500", snapshot.get("ruleName"));
        assertEquals(CanteenMealConstants.METHOD_RATE, snapshot.get("subsidyMethod"));
        assertNull(snapshot.get("ruleSubsidyAmount"));
        assertEquals("0.25", snapshot.get("ruleSubsidyRate"));
        assertEquals("8", snapshot.get("maxSubsidyAmount"));
        assertTrue(snapshot.get("calculatedAt") instanceof String);
        assertTrue(((String) snapshot.get("calculatedAt")).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"));
    }
}
