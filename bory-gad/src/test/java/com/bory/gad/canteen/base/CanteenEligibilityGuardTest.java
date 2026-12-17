package com.bory.gad.canteen.base;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenEligibilityRule;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleQuery;
import com.bory.gad.canteen.base.dto.CanteenEligibilityRuleUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityQuery;
import com.bory.gad.canteen.base.dto.CanteenEmployeeEligibilityUpsertRequest;
import com.bory.gad.canteen.base.dto.CanteenStatusRequest;
import com.bory.gad.canteen.base.mapper.CanteenEligibilityRuleMapper;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.service.impl.CanteenEligibilityRuleServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenEligibilityRuleTxService;
import com.bory.gad.canteen.base.service.impl.CanteenEmployeeEligibilityServiceImpl;
import com.bory.gad.canteen.base.service.impl.CanteenEmployeeEligibilityTxService;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 就餐资格守卫：规则适用范围与启停、员工资格仅 PENDING 新建、确认人不得为录入人、状态矩阵。 */
class CanteenEligibilityGuardTest extends CanteenBaseGuardTestBase {

    private CanteenEligibilityRuleTxService ruleTxService;

    private CanteenEligibilityRuleMapper ruleMapper;

    private CanteenEmployeeEligibilityTxService eligibilityTxService;

    private CanteenEmployeeEligibilityMapper eligibilityMapper;

    private CanteenMapper canteenMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenEligibilityRuleServiceImpl ruleService;

    private CanteenEmployeeEligibilityServiceImpl eligibilityService;

    @BeforeEach
    void setUp() {
        ruleTxService = mock(CanteenEligibilityRuleTxService.class);
        ruleMapper = mock(CanteenEligibilityRuleMapper.class);
        eligibilityTxService = mock(CanteenEmployeeEligibilityTxService.class);
        eligibilityMapper = mock(CanteenEmployeeEligibilityMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        ruleService = new CanteenEligibilityRuleServiceImpl(ruleTxService, ruleMapper, canteenMapper,
                mealPeriodMapper, idempotencyGuard, companyScopeResolver);
        eligibilityService = new CanteenEmployeeEligibilityServiceImpl(eligibilityTxService,
                eligibilityMapper, ruleMapper, canteenMapper, mealPeriodMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private Canteen canteen(long id, long companyId, String status) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        canteen.setCanteenCode("C-01");
        canteen.setCanteenName("一食堂");
        canteen.setCapacity(200);
        canteen.setStatus(status);
        return canteen;
    }

    private CanteenMealPeriod period(long id, long companyId, long canteenId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        period.setMealCode("LUNCH");
        period.setMealName("午餐");
        period.setMealType(CanteenBaseConstants.MEAL_TYPE_LUNCH);
        period.setStatus(CanteenBaseConstants.STATUS_ACTIVE);
        return period;
    }

    private CanteenEligibilityRule rule(long id, long companyId, String status) {
        CanteenEligibilityRule rule = new CanteenEligibilityRule();
        rule.setId(id);
        rule.setCompanyId(companyId);
        rule.setRuleCode("R-01");
        rule.setRuleName("正式员工");
        rule.setEmployeeType("REGULAR");
        rule.setCanteenId(10L);
        rule.setMealPeriodId(2L);
        rule.setDailyLimit(2);
        rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        rule.setEffectiveTo(LocalDate.of(2026, 12, 31));
        rule.setStatus(status);
        return rule;
    }

    private CanteenEligibilityRuleUpsertRequest ruleRequest() {
        CanteenEligibilityRuleUpsertRequest request = new CanteenEligibilityRuleUpsertRequest();
        request.setCompanyId(1L);
        request.setRuleCode(" R-01 ");
        request.setRuleName(" 正式员工 ");
        request.setEmployeeType(" REGULAR ");
        request.setCanteenId(10L);
        request.setMealPeriodId(2L);
        request.setDailyLimit(2);
        request.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        request.setEffectiveTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private CanteenEmployeeEligibility eligibility(long id, long companyId, String status, Long createdBy) {
        CanteenEmployeeEligibility eligibility = new CanteenEmployeeEligibility();
        eligibility.setId(id);
        eligibility.setCompanyId(companyId);
        eligibility.setEmployeeId(1001L);
        eligibility.setEmployeeName("张三");
        eligibility.setEligibilityRuleId(70L);
        eligibility.setCanteenId(10L);
        eligibility.setMealPeriodId(2L);
        eligibility.setValidFrom(LocalDate.of(2026, 1, 1));
        eligibility.setValidTo(LocalDate.of(2026, 12, 31));
        eligibility.setEligibilityStatus(status);
        eligibility.setSourceType(CanteenBaseConstants.SOURCE_MANUAL);
        eligibility.setCreatedBy(createdBy);
        return eligibility;
    }

    private CanteenEmployeeEligibilityUpsertRequest eligibilityRequest() {
        CanteenEmployeeEligibilityUpsertRequest request = new CanteenEmployeeEligibilityUpsertRequest();
        request.setCompanyId(1L);
        request.setEmployeeId(1001L);
        request.setEmployeeName(" 张三 ");
        request.setDepartmentId(5L);
        request.setDepartmentName(" 生产部 ");
        request.setEligibilityRuleId(70L);
        request.setCanteenId(10L);
        request.setMealPeriodId(2L);
        request.setValidFrom(LocalDate.of(2026, 1, 1));
        request.setValidTo(LocalDate.of(2026, 12, 31));
        return request;
    }

    private CanteenStatusRequest statusRequest(String targetStatus) {
        CanteenStatusRequest request = new CanteenStatusRequest();
        request.setTargetStatus(targetStatus);
        return request;
    }

    private void stubActiveScope() {
        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 10L));
        when(ruleMapper.selectById(70L)).thenReturn(
                rule(70L, 1L, CanteenBaseConstants.RULE_STATUS_ACTIVE));
    }

    // ------------------------------------------------------------ 资格规则

    @Test
    void ruleCreate_defaultsActiveValidatesScopeAndPassesSnapshot() {
        stubActiveScope();
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        when(ruleTxService.create(any(CanteenEligibilityRule.class), anyString(), anyString(), eq(operator),
                eq("k"), anyString())).thenReturn(301L);

        assertEquals("301", ruleService.create(ruleRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenEligibilityRule> captor = ArgumentCaptor.forClass(CanteenEligibilityRule.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(ruleTxService).create(captor.capture(), jsonCaptor.capture(), anyString(), eq(operator),
                eq("k"), anyString());
        CanteenEligibilityRule saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("R-01", saved.getRuleCode());
        assertEquals("正式员工", saved.getRuleName());
        assertEquals("REGULAR", saved.getEmployeeType());
        assertEquals(10L, saved.getCanteenId());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(2, saved.getDailyLimit());
        assertEquals(CanteenBaseConstants.RULE_STATUS_ACTIVE, saved.getStatus());
        assertEquals(2L, saved.getCreatedBy());
        assertTrue(jsonCaptor.getValue().contains("\"ruleCode\":\"R-01\""));
        assertTrue(jsonCaptor.getValue().contains("\"status\":\"ACTIVE\""));
    }

    @Test
    void ruleCreate_rejectsMissingFieldsBadDatesInvalidStatusAndDuplicate() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> ruleService.create(null, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest noCompany = ruleRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> ruleService.create(noCompany, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest blankCode = ruleRequest();
        blankCode.setRuleCode(" ");
        assertEquals("资格规则编码不能为空", assertThrows(ServiceException.class,
                () -> ruleService.create(blankCode, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest blankName = ruleRequest();
        blankName.setRuleName(" ");
        assertEquals("资格规则名称不能为空", assertThrows(ServiceException.class,
                () -> ruleService.create(blankName, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest missingFrom = ruleRequest();
        missingFrom.setEffectiveFrom(null);
        assertEquals("生效日期不能为空", assertThrows(ServiceException.class,
                () -> ruleService.create(missingFrom, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest badRange = ruleRequest();
        badRange.setEffectiveTo(LocalDate.of(2025, 12, 31));
        assertEquals("失效日期不能早于生效日期", assertThrows(ServiceException.class,
                () -> ruleService.create(badRange, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest negativeLimit = ruleRequest();
        negativeLimit.setDailyLimit(-1);
        assertEquals("每日就餐次数上限不能为负数", assertThrows(ServiceException.class,
                () -> ruleService.create(negativeLimit, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest badStatus = ruleRequest();
        badStatus.setStatus("BAD");
        assertEquals("资格规则状态不正确：BAD", assertThrows(ServiceException.class,
                () -> ruleService.create(badStatus, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest inactiveCreate = ruleRequest();
        inactiveCreate.setStatus("INACTIVE");
        assertEquals("新建资格规则状态仅支持 DRAFT 或 ACTIVE", assertThrows(ServiceException.class,
                () -> ruleService.create(inactiveCreate, "k")).getMessage());

        when(ruleMapper.selectCount(any())).thenReturn(1L);
        assertEquals("资格规则编码已存在", assertThrows(ServiceException.class,
                () -> ruleService.create(ruleRequest(), "k")).getMessage());
        verify(ruleTxService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void ruleCreate_validatesCanteenMealScopeAndReplaysIdempotentResult() {
        when(ruleMapper.selectCount(any())).thenReturn(0L);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> ruleService.create(ruleRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> ruleService.create(ruleRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 11L));
        assertEquals("餐次不属于所选餐厅", assertThrows(ServiceException.class,
                () -> ruleService.create(ruleRequest(), "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(301L);
        assertEquals("301", ruleService.create(ruleRequest(), "k"));
        verify(ruleTxService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void ruleUpdate_rejectsActiveCodeChangeStatusChangeAndValidatesScope() {
        CanteenEligibilityRule current = rule(60L, 1L, CanteenBaseConstants.RULE_STATUS_ACTIVE);
        when(ruleMapper.selectById(60L)).thenReturn(current);
        CanteenEligibilityRuleUpsertRequest request = ruleRequest();
        request.setId(60L);
        assertEquals("启用中的资格规则不允许修改，请先停用", assertThrows(ServiceException.class,
                () -> ruleService.update(request, "k")).getMessage());

        current.setStatus(CanteenBaseConstants.RULE_STATUS_INACTIVE);
        CanteenEligibilityRuleUpsertRequest codeChange = ruleRequest();
        codeChange.setId(60L);
        codeChange.setRuleCode("R-02");
        assertEquals("资格规则编码不允许修改", assertThrows(ServiceException.class,
                () -> ruleService.update(codeChange, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest statusChange = ruleRequest();
        statusChange.setId(60L);
        statusChange.setStatus("ACTIVE");
        assertEquals("资格规则状态请通过状态变更接口维护", assertThrows(ServiceException.class,
                () -> ruleService.update(statusChange, "k")).getMessage());

        CanteenEligibilityRuleUpsertRequest unknownCanteen = ruleRequest();
        unknownCanteen.setId(60L);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> ruleService.update(unknownCanteen, "k")).getMessage());

        stubActiveScope();
        CanteenEligibilityRuleUpsertRequest happy = ruleRequest();
        happy.setId(60L);
        happy.setRuleName("正式员工（新）");
        ruleService.update(happy, "k");
        ArgumentCaptor<CanteenEligibilityRule> patchCaptor = ArgumentCaptor.forClass(CanteenEligibilityRule.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(ruleTxService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("正式员工（新）", patchCaptor.getValue().getRuleName());
        assertTrue(beforeCaptor.getValue().contains("\"ruleName\":\"正式员工\""));
        assertTrue(afterCaptor.getValue().contains("\"ruleName\":\"正式员工（新）\""));
    }

    @Test
    void ruleChangeStatus_appliesMatrixAndRejectsInvalid() {
        CanteenEligibilityRule current = rule(60L, 1L, CanteenBaseConstants.RULE_STATUS_DRAFT);
        when(ruleMapper.selectById(60L)).thenReturn(current);

        ruleService.changeStatus(1L, 60L, statusRequest("ACTIVE"), "k");
        verify(ruleTxService).transition(eq(current), eq(CanteenBaseConstants.RULE_STATUS_ACTIVE),
                anyString(), anyString(), eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator),
                eq("k"), anyString());

        current.setStatus(CanteenBaseConstants.RULE_STATUS_INACTIVE);
        ruleService.changeStatus(1L, 60L, statusRequest("ACTIVE"), "k");
        verify(ruleTxService, org.mockito.Mockito.times(2)).transition(eq(current),
                eq(CanteenBaseConstants.RULE_STATUS_ACTIVE), anyString(), anyString(),
                eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());

        assertEquals("资格规则状态不能从 INACTIVE 变更为 INACTIVE", assertThrows(ServiceException.class,
                () -> ruleService.changeStatus(1L, 60L, statusRequest("INACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> ruleService.changeStatus(1L, 60L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> ruleService.changeStatus(1L, 60L, statusRequest(null), "k")).getMessage());
        assertEquals("资格规则状态不允许从 INACTIVE 变更为 DRAFT", assertThrows(ServiceException.class,
                () -> ruleService.changeStatus(1L, 60L, statusRequest("DRAFT"), "k")).getMessage());
    }

    @Test
    void rulePageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> ruleService.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> ruleService.page(new CanteenEligibilityRuleQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> ruleService.detail(null, 60L)).getMessage());
        assertEquals("资格规则ID不能为空", assertThrows(ServiceException.class,
                () -> ruleService.detail(1L, null)).getMessage());
        assertEquals("资格规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> ruleService.detail(1L, 60L)).getMessage());
    }

    // ------------------------------------------------------------ 员工就餐资格

    @Test
    void eligibilityCreate_forcesPendingSourceDefaultsAndPassesSnapshot() {
        stubActiveScope();
        when(eligibilityTxService.create(any(CanteenEmployeeEligibility.class), anyString(), anyString(),
                eq(operator), eq("k"), anyString())).thenReturn(401L);

        assertEquals("401", eligibilityService.create(eligibilityRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        ArgumentCaptor<CanteenEmployeeEligibility> captor =
                ArgumentCaptor.forClass(CanteenEmployeeEligibility.class);
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(eligibilityTxService).create(captor.capture(), jsonCaptor.capture(), anyString(),
                eq(operator), eq("k"), anyString());
        CanteenEmployeeEligibility saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(1001L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals("生产部", saved.getDepartmentName());
        assertEquals(70L, saved.getEligibilityRuleId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING, saved.getEligibilityStatus());
        assertEquals(CanteenBaseConstants.SOURCE_MANUAL, saved.getSourceType());
        assertEquals(2L, saved.getCreatedBy());
        assertTrue(jsonCaptor.getValue().contains("\"eligibilityStatus\":\"PENDING\""));
        assertTrue(jsonCaptor.getValue().contains("\"sourceType\":\"MANUAL\""));
    }

    @Test
    void eligibilityCreate_rejectsMissingFieldsBadDatesStatusAndSourceReference() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.create(null, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest noCompany = eligibilityRequest();
        noCompany.setCompanyId(null);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> eligibilityService.create(noCompany, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest noEmployee = eligibilityRequest();
        noEmployee.setEmployeeId(null);
        assertEquals("员工ID不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.create(noEmployee, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest blankName = eligibilityRequest();
        blankName.setEmployeeName(" ");
        assertEquals("员工姓名不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.create(blankName, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest noFrom = eligibilityRequest();
        noFrom.setValidFrom(null);
        assertEquals("资格开始日期不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.create(noFrom, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest badRange = eligibilityRequest();
        badRange.setValidTo(LocalDate.of(2025, 12, 31));
        assertEquals("资格结束日期不能早于开始日期", assertThrows(ServiceException.class,
                () -> eligibilityService.create(badRange, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest badSource = eligibilityRequest();
        badSource.setSourceType("MANUAL_X");
        assertEquals("来源类型不正确：MANUAL_X", assertThrows(ServiceException.class,
                () -> eligibilityService.create(badSource, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest missingReference = eligibilityRequest();
        missingReference.setSourceType("HR_EVENT");
        assertEquals("非手工来源必须填写来源业务标识", assertThrows(ServiceException.class,
                () -> eligibilityService.create(missingReference, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest badStatus = eligibilityRequest();
        badStatus.setEligibilityStatus("BAD");
        assertEquals("就餐资格状态不正确：BAD", assertThrows(ServiceException.class,
                () -> eligibilityService.create(badStatus, "k")).getMessage());

        CanteenEmployeeEligibilityUpsertRequest activeCreate = eligibilityRequest();
        activeCreate.setEligibilityStatus("ACTIVE");
        assertEquals("新建就餐资格仅支持 PENDING", assertThrows(ServiceException.class,
                () -> eligibilityService.create(activeCreate, "k")).getMessage());
        verify(eligibilityTxService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void eligibilityCreate_validatesReferencesAndReplaysIdempotentResult() {
        assertEquals("资格规则不存在或无权访问", assertThrows(ServiceException.class,
                () -> eligibilityService.create(eligibilityRequest(), "k")).getMessage());

        when(ruleMapper.selectById(70L)).thenReturn(
                rule(70L, 1L, CanteenBaseConstants.RULE_STATUS_ACTIVE));
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> eligibilityService.create(eligibilityRequest(), "k")).getMessage());

        when(canteenMapper.selectById(10L)).thenReturn(
                canteen(10L, 1L, CanteenBaseConstants.CANTEEN_STATUS_ACTIVE));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> eligibilityService.create(eligibilityRequest(), "k")).getMessage());

        when(mealPeriodMapper.selectById(2L)).thenReturn(period(2L, 1L, 11L));
        assertEquals("餐次不属于所选餐厅", assertThrows(ServiceException.class,
                () -> eligibilityService.create(eligibilityRequest(), "k")).getMessage());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(401L);
        assertEquals("401", eligibilityService.create(eligibilityRequest(), "k"));
        verify(eligibilityTxService, never()).create(any(), anyString(), anyString(), any(), anyString(),
                anyString());
    }

    @Test
    void eligibilityUpdate_rejectsNonPendingStatusChangeAndPassesSnapshots() {
        CanteenEmployeeEligibility current = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE, 3L);
        when(eligibilityMapper.selectById(80L)).thenReturn(current);
        CanteenEmployeeEligibilityUpsertRequest request = eligibilityRequest();
        request.setId(80L);
        assertEquals("仅待确认资格记录可修改", assertThrows(ServiceException.class,
                () -> eligibilityService.update(request, "k")).getMessage());

        current.setEligibilityStatus(CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING);
        CanteenEmployeeEligibilityUpsertRequest statusChange = eligibilityRequest();
        statusChange.setId(80L);
        statusChange.setEligibilityStatus("ACTIVE");
        assertEquals("就餐资格状态请通过确认或状态变更接口维护", assertThrows(ServiceException.class,
                () -> eligibilityService.update(statusChange, "k")).getMessage());

        stubActiveScope();
        CanteenEmployeeEligibilityUpsertRequest happy = eligibilityRequest();
        happy.setId(80L);
        happy.setEmployeeName("张三丰");
        eligibilityService.update(happy, "k");
        ArgumentCaptor<CanteenEmployeeEligibility> patchCaptor =
                ArgumentCaptor.forClass(CanteenEmployeeEligibility.class);
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(eligibilityTxService).update(eq(current), patchCaptor.capture(), beforeCaptor.capture(),
                afterCaptor.capture(), eq(CanteenBaseConstants.DEFAULT_UPDATE_REASON), eq(operator), eq("k"),
                anyString());
        assertEquals("张三丰", patchCaptor.getValue().getEmployeeName());
        assertTrue(beforeCaptor.getValue().contains("\"employeeName\":\"张三\""));
        assertTrue(afterCaptor.getValue().contains("\"employeeName\":\"张三丰\""));
    }

    @Test
    void eligibilityConfirm_enforcesPendingAndSeparationOfDuties() {
        CanteenEmployeeEligibility sameCreator = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING, 2L);
        when(eligibilityMapper.selectById(80L)).thenReturn(sameCreator);
        assertEquals("确认人不得为录入人", assertThrows(ServiceException.class,
                () -> eligibilityService.confirm(1L, 80L, null, "k")).getMessage());

        CanteenEmployeeEligibility active = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE, 3L);
        when(eligibilityMapper.selectById(80L)).thenReturn(active);
        assertEquals("仅待确认资格记录可确认", assertThrows(ServiceException.class,
                () -> eligibilityService.confirm(1L, 80L, null, "k")).getMessage());

        CanteenEmployeeEligibility pending = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING, 3L);
        when(eligibilityMapper.selectById(80L)).thenReturn(pending);
        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason(" 复核通过 ");
        eligibilityService.confirm(1L, 80L, request, "k");
        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(eligibilityTxService).confirm(eq(pending), beforeCaptor.capture(), afterCaptor.capture(),
                eq("复核通过"), eq(operator), eq("k"), anyString());
        assertTrue(beforeCaptor.getValue().contains("\"eligibilityStatus\":\"PENDING\""));
        assertTrue(afterCaptor.getValue().contains("\"eligibilityStatus\":\"ACTIVE\""));
        assertTrue(afterCaptor.getValue().contains("\"confirmedBy\":2"));
    }

    @Test
    void eligibilityConfirm_usesDefaultReasonAndReplaysIdempotentResult() {
        CanteenEmployeeEligibility pending = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING, 3L);
        when(eligibilityMapper.selectById(80L)).thenReturn(pending);

        eligibilityService.confirm(1L, 80L, null, "k");

        verify(eligibilityTxService).confirm(eq(pending), anyString(), anyString(),
                eq(CanteenBaseConstants.DEFAULT_ELIGIBILITY_CONFIRM_REASON), eq(operator), eq("k"),
                anyString());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(9L);
        eligibilityService.confirm(1L, 80L, null, "k");
        verify(eligibilityTxService, org.mockito.Mockito.times(1)).confirm(any(), anyString(), anyString(),
                anyString(), any(), anyString(), anyString());
    }

    @Test
    void eligibilityChangeStatus_rejectsPendingToActiveSameInvalidAndAppliesMatrix() {
        CanteenEmployeeEligibility current = eligibility(80L, 1L,
                CanteenBaseConstants.ELIGIBILITY_STATUS_PENDING, 3L);
        when(eligibilityMapper.selectById(80L)).thenReturn(current);

        assertEquals("待确认资格请通过确认接口处理", assertThrows(ServiceException.class,
                () -> eligibilityService.changeStatus(1L, 80L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("目标状态不正确：BAD", assertThrows(ServiceException.class,
                () -> eligibilityService.changeStatus(1L, 80L, statusRequest("BAD"), "k")).getMessage());
        assertEquals("目标状态不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.changeStatus(1L, 80L, statusRequest(null), "k")).getMessage());

        current.setEligibilityStatus(CanteenBaseConstants.ELIGIBILITY_STATUS_ACTIVE);
        assertEquals("就餐资格状态不能从 ACTIVE 变更为 ACTIVE", assertThrows(ServiceException.class,
                () -> eligibilityService.changeStatus(1L, 80L, statusRequest("ACTIVE"), "k")).getMessage());
        assertEquals("就餐资格状态不允许从 ACTIVE 变更为 PENDING", assertThrows(ServiceException.class,
                () -> eligibilityService.changeStatus(1L, 80L, statusRequest("PENDING"), "k")).getMessage());

        eligibilityService.changeStatus(1L, 80L, statusRequest("SUSPENDED"), "k");
        verify(eligibilityTxService).transition(eq(current),
                eq(CanteenBaseConstants.ELIGIBILITY_STATUS_SUSPENDED), anyString(), anyString(),
                eq(CanteenBaseConstants.DEFAULT_STATUS_REASON), eq(operator), eq("k"), anyString());
    }

    @Test
    void eligibilityPageAndDetailGuardsEnforceCompanyScope() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> eligibilityService.page(new CanteenEmployeeEligibilityQuery())).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> eligibilityService.detail(null, 80L)).getMessage());
        assertEquals("就餐资格ID不能为空", assertThrows(ServiceException.class,
                () -> eligibilityService.detail(1L, null)).getMessage());
        assertEquals("就餐资格不存在或无权访问", assertThrows(ServiceException.class,
                () -> eligibilityService.detail(1L, 80L)).getMessage());
    }
}
