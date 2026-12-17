package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyQuery;
import com.bory.gad.canteen.meal.dto.CanteenEmployeeSubsidyUpsertRequest;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleQuery;
import com.bory.gad.canteen.meal.dto.CanteenSubsidyRuleUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenEmployeeSubsidyMapper;
import com.bory.gad.canteen.meal.mapper.CanteenSubsidyRuleMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenEmployeeSubsidyServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenEmployeeSubsidyTxService;
import com.bory.gad.canteen.meal.service.impl.CanteenSubsidyRuleServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenSubsidyRuleTxService;
import com.bory.gad.canteen.meal.vo.CanteenEmployeeSubsidyVO;
import com.bory.gad.canteen.meal.vo.CanteenSubsidyRuleVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 补贴标准与员工补贴资格守卫：编码唯一、仅草稿可改、补贴方式金额/比例互斥、资格确认留痕与状态矩阵。 */
class CanteenSubsidyGuardTest extends CanteenMealGuardTestBase {

    private CanteenSubsidyRuleTxService ruleTxService;

    private CanteenSubsidyRuleMapper ruleMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenEmployeeSubsidyTxService empTxService;

    private CanteenEmployeeSubsidyMapper empMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenSubsidyRuleServiceImpl ruleService;

    private CanteenEmployeeSubsidyServiceImpl empService;

    @BeforeEach
    void setUp() {
        ruleTxService = mock(CanteenSubsidyRuleTxService.class);
        ruleMapper = mock(CanteenSubsidyRuleMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        empTxService = mock(CanteenEmployeeSubsidyTxService.class);
        empMapper = mock(CanteenEmployeeSubsidyMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ruleService = new CanteenSubsidyRuleServiceImpl(ruleTxService, ruleMapper, mealPeriodMapper,
                idempotencyGuard, companyScopeResolver);
        empService = new CanteenEmployeeSubsidyServiceImpl(empTxService, empMapper, ruleMapper,
                idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private CanteenSubsidyRuleUpsertRequest fixedRuleRequest() {
        CanteenSubsidyRuleUpsertRequest request = new CanteenSubsidyRuleUpsertRequest();
        request.setCompanyId(1L);
        request.setSubsidyCode(" R-001 ");
        request.setSubsidyName(" 午餐补贴 ");
        request.setEmployeeType(" regular ");
        request.setDepartmentId(5L);
        request.setSubsidyMethod("fixed_amount");
        request.setSubsidyAmount(new BigDecimal("10"));
        request.setMaxSubsidyAmount(new BigDecimal("15"));
        request.setCurrencyCode(" cny ");
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private CanteenSubsidyRule rule(long id, long companyId, String status) {
        CanteenSubsidyRule rule = new CanteenSubsidyRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setSubsidyCode("R-001");
        rule.setSubsidyName("午餐补贴");
        rule.setEmployeeType("REGULAR");
        rule.setDepartmentId(5L);
        rule.setSubsidyMethod(CanteenMealConstants.METHOD_FIXED_AMOUNT);
        rule.setSubsidyAmount(new BigDecimal("10.00"));
        rule.setMaxSubsidyAmount(new BigDecimal("15.00"));
        rule.setCurrencyCode("CNY");
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setEffectiveTo(LocalDate.of(2026, 12, 31));
        rule.setStatus(status);
        rule.setCreatedBy(2L);
        return rule;
    }

    private CanteenMealPeriod period(long id, long companyId, long canteenId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        return period;
    }

    private CanteenEmployeeSubsidyUpsertRequest subsidyRequest(long ruleId) {
        CanteenEmployeeSubsidyUpsertRequest request = new CanteenEmployeeSubsidyUpsertRequest();
        request.setCompanyId(1L);
        request.setEmployeeId(100L);
        request.setEmployeeName(" 张三 ");
        request.setSubsidyRuleId(ruleId);
        request.setValidFrom(LocalDate.of(2026, 1, 1));
        request.setValidTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private CanteenEmployeeSubsidy employeeSubsidy(long id, long companyId, String status) {
        CanteenEmployeeSubsidy subsidy = new CanteenEmployeeSubsidy();
        subsidy.setId(id);
        subsidy.setCompanyId(companyId);
        subsidy.setEmployeeId(100L);
        subsidy.setEmployeeName("张三");
        subsidy.setSubsidyRuleId(10L);
        subsidy.setValidFrom(LocalDate.of(2026, 1, 1));
        subsidy.setValidTo(LocalDate.of(2026, 12, 31));
        subsidy.setSubsidyStatus(status);
        subsidy.setSourceType(CanteenMealConstants.SOURCE_MANUAL);
        return subsidy;
    }

    private static CanteenStatusRequest statusRequest(String targetStatus, String reason) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ 补贴标准

    @Test
    void subsidyRuleCreate_createsDraftWithNormalizedFieldsAndDefaultReason() {
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(500L);

        String result = ruleService.create(fixedRuleRequest(), "k");

        assertEquals("500", result);
        ArgumentCaptor<CanteenSubsidyRule> ruleCaptor = ArgumentCaptor.forClass(CanteenSubsidyRule.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(ruleTxService).create(ruleCaptor.capture(), reasonCaptor.capture(), same(operator),
                eq("k"), anyString());
        assertEquals(CanteenMealConstants.DEFAULT_CREATE_REASON, reasonCaptor.getValue());
        CanteenSubsidyRule saved = ruleCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("R-001", saved.getSubsidyCode());
        assertEquals("午餐补贴", saved.getSubsidyName());
        assertEquals("REGULAR", saved.getEmployeeType());
        assertEquals(5L, saved.getDepartmentId());
        assertNull(saved.getMealPeriodId());
        assertEquals(CanteenMealConstants.METHOD_FIXED_AMOUNT, saved.getSubsidyMethod());
        assertEquals(new BigDecimal("10.00"), saved.getSubsidyAmount());
        assertNull(saved.getSubsidyRate());
        assertEquals(new BigDecimal("15.00"), saved.getMaxSubsidyAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getEffectiveFrom());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getEffectiveTo());
        assertEquals(CanteenMealConstants.RULE_STATUS_DRAFT, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(mealPeriodMapper, never()).selectById(any());
    }

    @Test
    void subsidyRuleCreate_rateRuleKeepsRateOnly() {
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setSubsidyMethod("rate");
        request.setSubsidyAmount(null);
        request.setSubsidyRate(new BigDecimal("0.75"));
        request.setMaxSubsidyAmount(null);
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(501L);

        assertEquals("501", ruleService.create(request, "k"));

        ArgumentCaptor<CanteenSubsidyRule> ruleCaptor = ArgumentCaptor.forClass(CanteenSubsidyRule.class);
        verify(ruleTxService).create(ruleCaptor.capture(), anyString(), any(), anyString(), anyString());
        assertEquals(CanteenMealConstants.METHOD_RATE, ruleCaptor.getValue().getSubsidyMethod());
        assertNull(ruleCaptor.getValue().getSubsidyAmount());
        assertEquals(new BigDecimal("0.75"), ruleCaptor.getValue().getSubsidyRate());
        assertNull(ruleCaptor.getValue().getMaxSubsidyAmount());
    }

    @Test
    void subsidyRuleCreate_fullSubsidyRejectsAmountOrRate() {
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setSubsidyMethod("FULL_SUBSIDY");
        assertEquals("全额补贴不允许填写补贴金额或补贴比例",
                assertThrows(ServiceException.class, () -> ruleService.create(request, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest withRate = fixedRuleRequest();
        withRate.setSubsidyMethod("FULL_SUBSIDY");
        withRate.setSubsidyAmount(null);
        withRate.setSubsidyRate(new BigDecimal("0.5"));
        assertEquals("全额补贴不允许填写补贴金额或补贴比例",
                assertThrows(ServiceException.class, () -> ruleService.create(withRate, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest ok = fixedRuleRequest();
        ok.setSubsidyMethod("FULL_SUBSIDY");
        ok.setSubsidyAmount(null);
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(502L);
        assertEquals("502", ruleService.create(ok, "k"));
        verify(ruleTxService).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void subsidyRuleCreate_rejectsInvalidMethodAmountAndRateCombinations() {
        CanteenSubsidyRuleUpsertRequest missingFixed = fixedRuleRequest();
        missingFixed.setSubsidyAmount(null);
        assertEquals("固定金额补贴必须填写补贴金额",
                assertThrows(ServiceException.class, () -> ruleService.create(missingFixed, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest fixedWithRate = fixedRuleRequest();
        fixedWithRate.setSubsidyRate(new BigDecimal("0.5"));
        assertEquals("固定金额补贴不允许填写补贴比例",
                assertThrows(ServiceException.class, () -> ruleService.create(fixedWithRate, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest missingRate = fixedRuleRequest();
        missingRate.setSubsidyMethod("RATE");
        missingRate.setSubsidyAmount(null);
        assertEquals("比例补贴必须填写补贴比例",
                assertThrows(ServiceException.class, () -> ruleService.create(missingRate, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest zeroRate = fixedRuleRequest();
        zeroRate.setSubsidyMethod("RATE");
        zeroRate.setSubsidyAmount(null);
        zeroRate.setSubsidyRate(BigDecimal.ZERO);
        assertEquals("补贴比例必须大于 0 且不超过 1",
                assertThrows(ServiceException.class, () -> ruleService.create(zeroRate, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest overRate = fixedRuleRequest();
        overRate.setSubsidyMethod("RATE");
        overRate.setSubsidyAmount(null);
        overRate.setSubsidyRate(new BigDecimal("1.01"));
        assertEquals("补贴比例必须大于 0 且不超过 1",
                assertThrows(ServiceException.class, () -> ruleService.create(overRate, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest rateWithAmount = fixedRuleRequest();
        rateWithAmount.setSubsidyMethod("RATE");
        rateWithAmount.setSubsidyRate(new BigDecimal("0.5"));
        assertEquals("比例补贴不允许填写补贴金额",
                assertThrows(ServiceException.class, () -> ruleService.create(rateWithAmount, "k")).getMessage());
    }

    @Test
    void subsidyRuleCreate_rejectsInvalidFieldsAndNonDraftStatus() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> ruleService.create(null, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest noCompany = fixedRuleRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> ruleService.create(noCompany, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest blankCode = fixedRuleRequest();
        blankCode.setSubsidyCode(" ");
        assertEquals("补贴标准编码不能为空",
                assertThrows(ServiceException.class, () -> ruleService.create(blankCode, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest badMethod = fixedRuleRequest();
        badMethod.setSubsidyMethod("bad");
        assertEquals("补贴方式不正确：BAD",
                assertThrows(ServiceException.class, () -> ruleService.create(badMethod, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest badDept = fixedRuleRequest();
        badDept.setDepartmentId(0L);
        assertEquals("部门ID格式不正确",
                assertThrows(ServiceException.class, () -> ruleService.create(badDept, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest negativeAmount = fixedRuleRequest();
        negativeAmount.setSubsidyAmount(new BigDecimal("-1"));
        assertEquals("补贴金额不能为负数",
                assertThrows(ServiceException.class, () -> ruleService.create(negativeAmount, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest scaleAmount = fixedRuleRequest();
        scaleAmount.setSubsidyAmount(new BigDecimal("1.234"));
        assertEquals("补贴金额最多保留 2 位小数",
                assertThrows(ServiceException.class, () -> ruleService.create(scaleAmount, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest noCurrency = fixedRuleRequest();
        noCurrency.setCurrencyCode(" ");
        assertEquals("币种不能为空",
                assertThrows(ServiceException.class, () -> ruleService.create(noCurrency, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest noFrom = fixedRuleRequest();
        noFrom.setEffectiveFrom(null);
        assertEquals("生效日期不能为空",
                assertThrows(ServiceException.class, () -> ruleService.create(noFrom, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest badRange = fixedRuleRequest();
        badRange.setEffectiveTo(LocalDate.of(2025, 12, 31));
        assertEquals("失效日期不能早于生效日期",
                assertThrows(ServiceException.class, () -> ruleService.create(badRange, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest badStatus = fixedRuleRequest();
        badStatus.setStatus("UNKNOWN");
        assertEquals("补贴标准状态不正确：UNKNOWN",
                assertThrows(ServiceException.class, () -> ruleService.create(badStatus, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest activeStatus = fixedRuleRequest();
        activeStatus.setStatus("ACTIVE");
        assertEquals("新建补贴标准状态仅支持 DRAFT",
                assertThrows(ServiceException.class, () -> ruleService.create(activeStatus, "k")).getMessage());
    }

    @Test
    void subsidyRuleCreate_validatesMealPeriodReferenceAndDuplicateCode() {
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setMealPeriodId(2L);
        when(mealPeriodMapper.selectById(2L)).thenReturn(null);
        assertEquals("餐次不存在或无权访问",
                assertThrows(ServiceException.class, () -> ruleService.create(request, "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 9L, 20L));
        assertEquals("餐次不存在或无权访问",
                assertThrows(ServiceException.class, () -> ruleService.create(request, "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 20L));
        when(ruleMapper.selectCount(any())).thenReturn(1L);
        assertEquals("补贴标准编码已存在",
                assertThrows(ServiceException.class, () -> ruleService.create(request, "k")).getMessage());
        verify(ruleTxService, never()).create(any(), anyString(), any(), anyString(), anyString());

        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(503L);
        assertEquals("503", ruleService.create(request, "k"));
        ArgumentCaptor<CanteenSubsidyRule> ruleCaptor = ArgumentCaptor.forClass(CanteenSubsidyRule.class);
        verify(ruleTxService).create(ruleCaptor.capture(), anyString(), any(), anyString(), anyString());
        assertEquals(2L, ruleCaptor.getValue().getMealPeriodId());
    }

    @Test
    void subsidyRuleCreate_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(500L);
        assertEquals("500", ruleService.create(fixedRuleRequest(), "k"));
        verify(ruleMapper, never()).selectCount(any());
        verify(ruleTxService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void subsidyRuleUpdate_onlyDraftAllowsEditAndAppliesMutableFields() {
        CanteenSubsidyRule current = rule(500L, 1L, CanteenMealConstants.RULE_STATUS_DRAFT);
        when(ruleMapper.selectById(500L)).thenReturn(current);
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setId(500L);
        request.setSubsidyName(" 新的名称 ");
        request.setSubsidyMethod("rate");
        request.setSubsidyAmount(null);
        request.setSubsidyRate(new BigDecimal("0.8"));
        request.setMaxSubsidyAmount(null);
        request.setDepartmentId(null);

        ruleService.update(request, "k");

        ArgumentCaptor<CanteenSubsidyRule> afterCaptor = ArgumentCaptor.forClass(CanteenSubsidyRule.class);
        ArgumentCaptor<String> reasonCaptor = ArgumentCaptor.forClass(String.class);
        verify(ruleTxService).update(same(current), afterCaptor.capture(), reasonCaptor.capture(),
                same(operator), eq("k"), anyString());
        assertEquals(CanteenMealConstants.DEFAULT_UPDATE_REASON, reasonCaptor.getValue());
        CanteenSubsidyRule after = afterCaptor.getValue();
        assertEquals("R-001", after.getSubsidyCode());
        assertEquals("新的名称", after.getSubsidyName());
        assertEquals(CanteenMealConstants.METHOD_RATE, after.getSubsidyMethod());
        assertNull(after.getSubsidyAmount());
        assertEquals(new BigDecimal("0.8"), after.getSubsidyRate());
        assertEquals(LocalDate.of(2026, 12, 31), after.getEffectiveTo());
        assertEquals(CanteenMealConstants.RULE_STATUS_DRAFT, after.getStatus());
        assertEquals("午餐补贴", current.getSubsidyName());
        assertEquals(CanteenMealConstants.METHOD_FIXED_AMOUNT, current.getSubsidyMethod());
    }

    @Test
    void subsidyRuleUpdate_rejectsNonDraftCodeChangeStatusChangeAndMissingId() {
        CanteenSubsidyRule active = rule(500L, 1L, CanteenMealConstants.RULE_STATUS_ACTIVE);
        when(ruleMapper.selectById(500L)).thenReturn(active);
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setId(500L);
        assertEquals("仅草稿状态的补贴标准允许修改",
                assertThrows(ServiceException.class, () -> ruleService.update(request, "k")).getMessage());

        CanteenSubsidyRule draft = rule(501L, 1L, CanteenMealConstants.RULE_STATUS_DRAFT);
        when(ruleMapper.selectById(501L)).thenReturn(draft);
        CanteenSubsidyRuleUpsertRequest codeChange = fixedRuleRequest();
        codeChange.setId(501L);
        codeChange.setSubsidyCode("R-002");
        assertEquals("补贴标准编码不允许修改",
                assertThrows(ServiceException.class, () -> ruleService.update(codeChange, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest statusChange = fixedRuleRequest();
        statusChange.setId(501L);
        statusChange.setStatus("ACTIVE");
        assertEquals("补贴标准状态请通过状态变更接口维护",
                assertThrows(ServiceException.class, () -> ruleService.update(statusChange, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest noId = fixedRuleRequest();
        assertEquals("补贴标准ID不能为空",
                assertThrows(ServiceException.class, () -> ruleService.update(noId, "k")).getMessage());

        CanteenSubsidyRuleUpsertRequest missingRule = fixedRuleRequest();
        missingRule.setId(999L);
        assertEquals("补贴标准不存在或无权访问",
                assertThrows(ServiceException.class, () -> ruleService.update(missingRule, "k")).getMessage());
        verify(ruleTxService, never()).update(any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void subsidyRuleUpdate_andChangeStatusReplayIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(500L);
        CanteenSubsidyRuleUpsertRequest request = fixedRuleRequest();
        request.setId(500L);
        ruleService.update(request, "k");
        ruleService.changeStatus(1L, 500L, statusRequest("ACTIVE", "启用"), "k");
        verify(ruleMapper, never()).selectById(any());
        verify(ruleTxService, never()).update(any(), any(), anyString(), any(), anyString(), anyString());
        verify(ruleTxService, never()).transition(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void subsidyRuleChangeStatus_followsTransitionMatrix() {
        CanteenSubsidyRule draft = rule(500L, 1L, CanteenMealConstants.RULE_STATUS_DRAFT);
        when(ruleMapper.selectById(500L)).thenReturn(draft);

        ruleService.changeStatus(1L, 500L, statusRequest(" active ", null), "k");

        verify(ruleTxService).transition(same(draft), eq(CanteenMealConstants.RULE_STATUS_ACTIVE),
                eq(CanteenMealConstants.DEFAULT_STATUS_REASON), same(operator), eq("k"), anyString());
    }

    @Test
    void subsidyRuleChangeStatus_rejectsSameInvalidAndTerminalTransitions() {
        CanteenSubsidyRule active = rule(500L, 1L, CanteenMealConstants.RULE_STATUS_ACTIVE);
        when(ruleMapper.selectById(500L)).thenReturn(active);
        assertEquals("补贴标准状态不能从 ACTIVE 变更为 ACTIVE",
                assertThrows(ServiceException.class,
                        () -> ruleService.changeStatus(1L, 500L, statusRequest("ACTIVE", null), "k"))
                        .getMessage());

        CanteenSubsidyRule draft = rule(501L, 1L, CanteenMealConstants.RULE_STATUS_DRAFT);
        when(ruleMapper.selectById(501L)).thenReturn(draft);
        assertEquals("目标状态不正确：BAD",
                assertThrows(ServiceException.class,
                        () -> ruleService.changeStatus(1L, 501L, statusRequest("bad", null), "k")).getMessage());
        assertEquals("目标状态不能为空",
                assertThrows(ServiceException.class,
                        () -> ruleService.changeStatus(1L, 501L, statusRequest(" ", null), "k")).getMessage());
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> ruleService.changeStatus(1L, 501L, null, "k"))
                        .getMessage());

        CanteenSubsidyRule inactive = rule(502L, 1L, CanteenMealConstants.RULE_STATUS_INACTIVE);
        when(ruleMapper.selectById(502L)).thenReturn(inactive);
        ruleService.changeStatus(1L, 502L, statusRequest("ACTIVE", "重新启用"), "k");
        verify(ruleTxService).transition(same(inactive), eq("ACTIVE"), eq("重新启用"), same(operator),
                eq("k"), anyString());
        verify(ruleTxService, never()).transition(same(active), anyString(), anyString(), any(),
                anyString(), anyString());
    }

    @Test
    void subsidyRulePageAndDetail_guardFiltersAndCompanyScope() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> ruleService.page(null)).getMessage());
        CanteenSubsidyRuleQuery noCompany = new CanteenSubsidyRuleQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> ruleService.page(noCompany)).getMessage());
        CanteenSubsidyRuleQuery badFilter = new CanteenSubsidyRuleQuery();
        badFilter.setCompanyId(1L);
        badFilter.setStatus("BAD");
        assertEquals("补贴标准状态不正确：BAD",
                assertThrows(ServiceException.class, () -> ruleService.page(badFilter)).getMessage());

        CanteenSubsidyRuleQuery query = new CanteenSubsidyRuleQuery();
        query.setCompanyId(1L);
        query.setEmployeeType("regular");
        query.setSubsidyMethod("fixed_amount");
        query.setKeyword(" 午餐 ");
        Page<CanteenSubsidyRule> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(rule(500L, 1L, CanteenMealConstants.RULE_STATUS_DRAFT)));
        when(ruleMapper.selectPage(any(), any())).thenReturn(source);
        Page<?> result = (Page<?>) ruleService.page(query);
        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        CanteenSubsidyRuleVO vo = (CanteenSubsidyRuleVO) result.getRecords().get(0);
        assertEquals("500", vo.getId());
        assertEquals("R-001", vo.getSubsidyCode());
        assertEquals("10.00", vo.getSubsidyAmount());
        assertEquals("15.00", vo.getMaxSubsidyAmount());
        assertEquals("2026-01-01", vo.getEffectiveFrom());

        when(ruleMapper.selectById(500L)).thenReturn(rule(500L, 9L, CanteenMealConstants.RULE_STATUS_DRAFT));
        assertEquals("补贴标准ID不能为空",
                assertThrows(ServiceException.class, () -> ruleService.detail(1L, null)).getMessage());
        assertEquals("补贴标准不存在或无权访问",
                assertThrows(ServiceException.class, () -> ruleService.detail(1L, 500L)).getMessage());
    }

    // ------------------------------------------------------------ 员工补贴资格

    @Test
    void employeeSubsidyCreate_defaultsManualSourceAndLeavesConfirmBlank() {
        when(ruleMapper.selectById(10L)).thenReturn(rule(10L, 1L, CanteenMealConstants.RULE_STATUS_ACTIVE));
        when(empTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(600L);

        String result = empService.create(subsidyRequest(10L), "k");

        assertEquals("600", result);
        ArgumentCaptor<CanteenEmployeeSubsidy> captor = ArgumentCaptor.forClass(CanteenEmployeeSubsidy.class);
        verify(empTxService).create(captor.capture(), eq(CanteenMealConstants.DEFAULT_CREATE_REASON),
                same(operator), eq("k"), anyString());
        CanteenEmployeeSubsidy saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(100L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals(10L, saved.getSubsidyRuleId());
        assertEquals(LocalDate.of(2026, 1, 1), saved.getValidFrom());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getValidTo());
        assertEquals(CanteenMealConstants.SOURCE_MANUAL, saved.getSourceType());
        assertEquals(CanteenMealConstants.EMP_SUBSIDY_ACTIVE, saved.getSubsidyStatus());
        assertNull(saved.getConfirmedBy());
        assertNull(saved.getConfirmedAt());
    }

    @Test
    void employeeSubsidyCreate_nonManualSourceRequiresConfirmTrail() {
        when(ruleMapper.selectById(10L)).thenReturn(rule(10L, 1L, CanteenMealConstants.RULE_STATUS_ACTIVE));
        CanteenEmployeeSubsidyUpsertRequest request = subsidyRequest(10L);
        request.setSourceType("hr_event");
        request.setConfirmedBy(null);
        assertEquals("非手工来源必须填写确认人留痕",
                assertThrows(ServiceException.class, () -> empService.create(request, "k")).getMessage());

        request.setConfirmedBy(3L);
        when(empTxService.create(any(), anyString(), any(), anyString(), anyString())).thenReturn(601L);
        assertEquals("601", empService.create(request, "k"));
        ArgumentCaptor<CanteenEmployeeSubsidy> captor = ArgumentCaptor.forClass(CanteenEmployeeSubsidy.class);
        verify(empTxService).create(captor.capture(), anyString(), any(), anyString(), anyString());
        assertEquals(CanteenMealConstants.SOURCE_HR_EVENT, captor.getValue().getSourceType());
        assertEquals(3L, captor.getValue().getConfirmedBy());
        assertNotNull(captor.getValue().getConfirmedAt());
        assertEquals(CanteenMealConstants.EMP_SUBSIDY_ACTIVE, captor.getValue().getSubsidyStatus());
    }

    @Test
    void employeeSubsidyCreate_rejectsInvalidFieldsStatusAndReferences() {
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> empService.create(null, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest noEmployee = subsidyRequest(10L);
        noEmployee.setEmployeeId(null);
        assertEquals("员工ID不能为空",
                assertThrows(ServiceException.class, () -> empService.create(noEmployee, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest blankName = subsidyRequest(10L);
        blankName.setEmployeeName(" ");
        assertEquals("员工姓名不能为空",
                assertThrows(ServiceException.class, () -> empService.create(blankName, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest noRule = subsidyRequest(0L);
        noRule.setSubsidyRuleId(null);
        assertEquals("补贴标准ID不能为空",
                assertThrows(ServiceException.class, () -> empService.create(noRule, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest noFrom = subsidyRequest(10L);
        noFrom.setValidFrom(null);
        assertEquals("资格开始日期不能为空",
                assertThrows(ServiceException.class, () -> empService.create(noFrom, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest badRange = subsidyRequest(10L);
        badRange.setValidTo(LocalDate.of(2025, 12, 31));
        assertEquals("资格结束日期不能早于开始日期",
                assertThrows(ServiceException.class, () -> empService.create(badRange, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest suspended = subsidyRequest(10L);
        suspended.setSubsidyStatus("SUSPENDED");
        assertEquals("新建员工补贴资格状态仅支持 ACTIVE",
                assertThrows(ServiceException.class, () -> empService.create(suspended, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest badSource = subsidyRequest(10L);
        badSource.setSourceType("BAD");
        assertEquals("来源类型不正确：BAD",
                assertThrows(ServiceException.class, () -> empService.create(badSource, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest badConfirm = subsidyRequest(10L);
        badConfirm.setConfirmedBy(0L);
        assertEquals("确认人ID格式不正确",
                assertThrows(ServiceException.class, () -> empService.create(badConfirm, "k")).getMessage());

        when(ruleMapper.selectById(10L)).thenReturn(null);
        assertEquals("补贴标准不存在或无权访问",
                assertThrows(ServiceException.class, () -> empService.create(subsidyRequest(10L), "k"))
                        .getMessage());
        when(ruleMapper.selectById(10L)).thenReturn(rule(10L, 9L, CanteenMealConstants.RULE_STATUS_ACTIVE));
        assertEquals("补贴标准不存在或无权访问",
                assertThrows(ServiceException.class, () -> empService.create(subsidyRequest(10L), "k"))
                        .getMessage());
    }

    @Test
    void employeeSubsidyCreate_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(600L);
        assertEquals("600", empService.create(subsidyRequest(10L), "k"));
        verify(ruleMapper, never()).selectById(any());
        verify(empTxService, never()).create(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void employeeSubsidyUpdate_onlyActiveOrSuspendedEditableAndKeepsSource() {
        CanteenEmployeeSubsidy current = employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        when(empMapper.selectById(700L)).thenReturn(current);
        when(ruleMapper.selectById(10L)).thenReturn(rule(10L, 1L, CanteenMealConstants.RULE_STATUS_ACTIVE));
        CanteenEmployeeSubsidyUpsertRequest request = subsidyRequest(10L);
        request.setId(700L);
        request.setEmployeeName(" 李四 ");
        request.setValidTo(LocalDate.of(2027, 6, 30));
        request.setChangeReason("调整有效期");

        empService.update(request, "k");

        ArgumentCaptor<CanteenEmployeeSubsidy> captor = ArgumentCaptor.forClass(CanteenEmployeeSubsidy.class);
        verify(empTxService).update(same(current), captor.capture(), eq("调整有效期"), same(operator),
                eq("k"), anyString());
        CanteenEmployeeSubsidy after = captor.getValue();
        assertEquals("李四", after.getEmployeeName());
        assertEquals(LocalDate.of(2027, 6, 30), after.getValidTo());
        assertEquals(CanteenMealConstants.SOURCE_MANUAL, after.getSourceType());
        assertEquals(CanteenMealConstants.EMP_SUBSIDY_ACTIVE, after.getSubsidyStatus());
        assertNull(after.getConfirmedBy());
    }

    @Test
    void employeeSubsidyUpdate_rejectsTerminalStatusStatusChangeSourceChangeConfirmTrailAndMissing() {
        when(empMapper.selectById(701L))
                .thenReturn(employeeSubsidy(701L, 1L, CanteenMealConstants.EMP_SUBSIDY_EXPIRED));
        CanteenEmployeeSubsidyUpsertRequest expired = subsidyRequest(10L);
        expired.setId(701L);
        assertEquals("已失效或作废的员工补贴资格不允许修改",
                assertThrows(ServiceException.class, () -> empService.update(expired, "k")).getMessage());

        when(empMapper.selectById(702L))
                .thenReturn(employeeSubsidy(702L, 1L, CanteenMealConstants.EMP_SUBSIDY_REVOKED));
        CanteenEmployeeSubsidyUpsertRequest revoked = subsidyRequest(10L);
        revoked.setId(702L);
        assertEquals("已失效或作废的员工补贴资格不允许修改",
                assertThrows(ServiceException.class, () -> empService.update(revoked, "k")).getMessage());

        when(empMapper.selectById(700L))
                .thenReturn(employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE));

        CanteenEmployeeSubsidyUpsertRequest statusChange = subsidyRequest(10L);
        statusChange.setId(700L);
        statusChange.setSubsidyStatus("SUSPENDED");
        assertEquals("员工补贴资格状态请通过确认或状态变更接口维护",
                assertThrows(ServiceException.class, () -> empService.update(statusChange, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest sourceChange = subsidyRequest(10L);
        sourceChange.setId(700L);
        sourceChange.setSourceType("IMPORT");
        sourceChange.setConfirmedBy(3L);
        assertEquals("来源类型不允许修改",
                assertThrows(ServiceException.class, () -> empService.update(sourceChange, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest confirmTrail = subsidyRequest(10L);
        confirmTrail.setId(700L);
        confirmTrail.setConfirmedBy(2L);
        assertEquals("确认留痕请通过确认接口维护",
                assertThrows(ServiceException.class, () -> empService.update(confirmTrail, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest noId = subsidyRequest(10L);
        assertEquals("员工补贴资格ID不能为空",
                assertThrows(ServiceException.class, () -> empService.update(noId, "k")).getMessage());

        CanteenEmployeeSubsidyUpsertRequest missing = subsidyRequest(10L);
        missing.setId(999L);
        assertEquals("员工补贴资格不存在或无权访问",
                assertThrows(ServiceException.class, () -> empService.update(missing, "k")).getMessage());
        verify(empTxService, never()).update(any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void employeeSubsidyUpdate_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(700L);
        CanteenEmployeeSubsidyUpsertRequest request = subsidyRequest(10L);
        request.setId(700L);
        empService.update(request, "k");
        verify(empMapper, never()).selectById(any());
        verify(empTxService, never()).update(any(), any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void employeeSubsidyConfirm_requiresUnconfirmedNonTerminalAndRecordsOperator() {
        CanteenEmployeeSubsidy current = employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        when(empMapper.selectById(700L)).thenReturn(current);

        empService.confirm(1L, 700L, null, "k");
        verify(empTxService).confirm(same(current), eq(CanteenMealConstants.DEFAULT_CONFIRM_REASON),
                same(operator), eq("k"), anyString());
        verify(companyScopeResolver).assertWritable(2L, 1L);

        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason(" 复核确认 ");
        empService.confirm(1L, 700L, request, "k");
        verify(empTxService).confirm(same(current), eq("复核确认"), same(operator), eq("k"), anyString());
    }

    @Test
    void employeeSubsidyConfirm_rejectsAlreadyConfirmedTerminalAndInvalidState() {
        CanteenEmployeeSubsidy confirmed = employeeSubsidy(701L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        confirmed.setConfirmedBy(5L);
        when(empMapper.selectById(701L)).thenReturn(confirmed);
        assertEquals("员工补贴资格已确认",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, 701L, null, "k")).getMessage());

        CanteenEmployeeSubsidy confirmedAtOnly = employeeSubsidy(702L, 1L,
                CanteenMealConstants.EMP_SUBSIDY_SUSPENDED);
        confirmedAtOnly.setConfirmedAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        when(empMapper.selectById(702L)).thenReturn(confirmedAtOnly);
        assertEquals("员工补贴资格已确认",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, 702L, null, "k")).getMessage());

        when(empMapper.selectById(703L))
                .thenReturn(employeeSubsidy(703L, 1L, CanteenMealConstants.EMP_SUBSIDY_EXPIRED));
        assertEquals("已失效或作废的员工补贴资格不允许确认",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, 703L, null, "k")).getMessage());

        when(empMapper.selectById(704L))
                .thenReturn(employeeSubsidy(704L, 1L, CanteenMealConstants.EMP_SUBSIDY_REVOKED));
        assertEquals("已失效或作废的员工补贴资格不允许确认",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, 704L, null, "k")).getMessage());

        when(empMapper.selectById(705L))
                .thenReturn(employeeSubsidy(705L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE));
        assertEquals("员工补贴资格ID不能为空",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, null, null, "k")).getMessage());
        assertEquals("员工补贴资格不存在或无权访问",
                assertThrows(ServiceException.class, () -> empService.confirm(1L, 999L, null, "k")).getMessage());
        verify(empTxService, never()).confirm(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void employeeSubsidyConfirm_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(700L);
        empService.confirm(1L, 700L, null, "k");
        verify(empMapper, never()).selectById(any());
        verify(empTxService, never()).confirm(any(), anyString(), any(), anyString(), anyString());
    }

    @Test
    void employeeSubsidyChangeStatus_followsTransitionMatrixAndRejectsIllegal() {
        CanteenEmployeeSubsidy active = employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        when(empMapper.selectById(700L)).thenReturn(active);

        empService.changeStatus(1L, 700L, statusRequest("suspended", "暂停"), "k");
        verify(empTxService).transition(same(active), eq(CanteenMealConstants.EMP_SUBSIDY_SUSPENDED),
                eq("暂停"), same(operator), eq("k"), anyString());

        assertEquals("员工补贴资格状态不能从 ACTIVE 变更为 ACTIVE",
                assertThrows(ServiceException.class,
                        () -> empService.changeStatus(1L, 700L, statusRequest("ACTIVE", null), "k"))
                        .getMessage());
        assertEquals("目标状态不正确：BAD",
                assertThrows(ServiceException.class,
                        () -> empService.changeStatus(1L, 700L, statusRequest("BAD", null), "k")).getMessage());
        assertEquals("请求体不能为空",
                assertThrows(ServiceException.class, () -> empService.changeStatus(1L, 700L, null, "k"))
                        .getMessage());

        when(empMapper.selectById(701L))
                .thenReturn(employeeSubsidy(701L, 1L, CanteenMealConstants.EMP_SUBSIDY_EXPIRED));
        assertEquals("员工补贴资格状态不允许从 EXPIRED 变更为 ACTIVE",
                assertThrows(ServiceException.class,
                        () -> empService.changeStatus(1L, 701L, statusRequest("ACTIVE", null), "k"))
                        .getMessage());
        when(empMapper.selectById(702L))
                .thenReturn(employeeSubsidy(702L, 1L, CanteenMealConstants.EMP_SUBSIDY_REVOKED));
        assertEquals("员工补贴资格不存在或无权访问",
                assertThrows(ServiceException.class,
                        () -> empService.changeStatus(1L, 999L, statusRequest("ACTIVE", null), "k"))
                        .getMessage());
    }

    @Test
    void employeeSubsidyChangeStatus_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(700L);
        empService.changeStatus(1L, 700L, statusRequest("SUSPENDED", null), "k");
        verify(empMapper, never()).selectById(any());
        verify(empTxService, never()).transition(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void employeeSubsidyPageAndDetail_guardFiltersAndCompanyScope() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> empService.page(null)).getMessage());
        CanteenEmployeeSubsidyQuery badFilter = new CanteenEmployeeSubsidyQuery();
        badFilter.setCompanyId(1L);
        badFilter.setSubsidyStatus("BAD");
        assertEquals("员工补贴资格状态不正确：BAD",
                assertThrows(ServiceException.class, () -> empService.page(badFilter)).getMessage());
        badFilter.setSubsidyStatus(null);
        badFilter.setSourceType("BAD");
        assertEquals("来源类型不正确：BAD",
                assertThrows(ServiceException.class, () -> empService.page(badFilter)).getMessage());

        CanteenEmployeeSubsidyQuery query = new CanteenEmployeeSubsidyQuery();
        query.setCompanyId(1L);
        query.setEmployeeId(100L);
        query.setSourceType("manual");
        query.setKeyword("张");
        CanteenEmployeeSubsidy entity = employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        entity.setConfirmedBy(5L);
        entity.setConfirmedAt(LocalDateTime.of(2026, 2, 1, 9, 30));
        entity.setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0));
        Page<CanteenEmployeeSubsidy> source = new Page<>(1, 10, 1);
        source.setRecords(List.of(entity));
        when(empMapper.selectPage(any(), any())).thenReturn(source);

        Page<?> result = (Page<?>) empService.page(query);
        assertEquals(1L, result.getTotal());
        CanteenEmployeeSubsidyVO vo = (CanteenEmployeeSubsidyVO) result.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("100", vo.getEmployeeId());
        assertEquals("2026-01-01", vo.getValidFrom());
        assertEquals("2026-12-31", vo.getValidTo());
        assertEquals("ACTIVE", vo.getSubsidyStatus());
        assertEquals("MANUAL", vo.getSourceType());
        assertEquals("5", vo.getConfirmedBy());
        assertTrue(vo.getConfirmedAt().startsWith("2026-02-01 09:30"));

        when(empMapper.selectById(700L)).thenReturn(employeeSubsidy(700L, 9L,
                CanteenMealConstants.EMP_SUBSIDY_ACTIVE));
        assertEquals("员工补贴资格ID不能为空",
                assertThrows(ServiceException.class, () -> empService.detail(1L, null)).getMessage());
        assertEquals("员工补贴资格不存在或无权访问",
                assertThrows(ServiceException.class, () -> empService.detail(1L, 700L)).getMessage());

        CanteenEmployeeSubsidy own = employeeSubsidy(700L, 1L, CanteenMealConstants.EMP_SUBSIDY_ACTIVE);
        when(empMapper.selectById(700L)).thenReturn(own);
        CanteenEmployeeSubsidyVO detail = empService.detail(1L, 700L);
        assertEquals("700", detail.getId());
        assertEquals("张三", detail.getEmployeeName());
    }
}
