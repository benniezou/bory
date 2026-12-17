package com.bory.gad.canteen.meal;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.domain.CanteenServicePlan;
import com.bory.gad.canteen.base.dto.CanteenActionRequest;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.base.mapper.CanteenServicePlanMapper;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordQuery;
import com.bory.gad.canteen.meal.dto.CanteenMealRecordUpsertRequest;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.canteen.meal.service.impl.CanteenMealRecordServiceImpl;
import com.bory.gad.canteen.meal.service.impl.CanteenMealRecordTxService;
import com.bory.gad.canteen.meal.service.impl.CanteenMealSubsidyCalculator;
import com.bory.gad.canteen.meal.vo.CanteenMealRecordVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 就餐记录守卫：编号系统生成、防重复消费、补贴由系统计算、仅 NORMAL 可改非消费字段/作废。 */
class CanteenMealRecordGuardTest extends CanteenMealGuardTestBase {

    private CanteenMealRecordTxService txService;
    private CanteenMealRecordMapper recordMapper;
    private CanteenMapper canteenMapper;
    private CanteenMealPeriodMapper periodMapper;
    private CanteenServicePlanMapper planMapper;
    private CanteenMealSubsidyCalculator subsidyCalculator;
    private IdempotencyGuard idempotencyGuard;
    private CompanyScopeResolver companyScopeResolver;
    private CanteenMealRecordServiceImpl service;

    @BeforeEach
    void setUp() {
        txService = mock(CanteenMealRecordTxService.class);
        recordMapper = mock(CanteenMealRecordMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        periodMapper = mock(CanteenMealPeriodMapper.class);
        planMapper = mock(CanteenServicePlanMapper.class);
        subsidyCalculator = mock(CanteenMealSubsidyCalculator.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new CanteenMealRecordServiceImpl(txService, recordMapper, canteenMapper, periodMapper,
                planMapper, subsidyCalculator, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        when(canteenMapper.selectById(10L)).thenReturn(canteen(10L, 1L));
        when(periodMapper.selectById(2L)).thenReturn(period(2L, 10L, 1L));
        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(calculation("5.00"));
        when(txService.create(any(), any(), any(), any(), any(), any())).thenReturn(700L);
    }

    private static Canteen canteen(Long id, Long companyId) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        return canteen;
    }

    private static CanteenMealPeriod period(Long id, Long canteenId, Long companyId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCanteenId(canteenId);
        period.setCompanyId(companyId);
        return period;
    }

    private static CanteenServicePlan plan(Long id, Long canteenId, Long mealPeriodId, Long companyId,
                                           LocalDate serviceDate) {
        CanteenServicePlan plan = new CanteenServicePlan();
        plan.setId(id);
        plan.setCanteenId(canteenId);
        plan.setMealPeriodId(mealPeriodId);
        plan.setCompanyId(companyId);
        plan.setServiceDate(serviceDate);
        return plan;
    }

    private static CanteenMealSubsidyCalculator.Result calculation(String subsidy) {
        CanteenMealSubsidyCalculator.Result result = new CanteenMealSubsidyCalculator.Result();
        result.setGrossAmount(new BigDecimal("20.00"));
        result.setSubsidyAmount(new BigDecimal(subsidy));
        result.setApplied(true);
        result.setEligibilityStatus(CanteenMealConstants.ELIGIBILITY_ACTIVE);
        result.setQualificationStatus(CanteenMealConstants.QUALIFICATION_ACTIVE);
        result.setEmployeeSubsidyId(900L);
        result.setRuleId(500L);
        result.setRuleCode("R-001");
        result.setRuleName("午餐补贴");
        result.setSubsidyMethod(CanteenMealConstants.METHOD_FIXED_AMOUNT);
        result.setRuleSubsidyAmount(new BigDecimal("5.00"));
        return result;
    }

    private static CanteenMealRecordUpsertRequest createRequest() {
        CanteenMealRecordUpsertRequest request = new CanteenMealRecordUpsertRequest();
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setMealPeriodId(2L);
        request.setEmployeeId(100L);
        request.setEmployeeName(" 张三 ");
        request.setDepartmentId(5L);
        request.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0, 500_000_000));
        request.setQuantity(new BigDecimal("1"));
        request.setGrossAmount(new BigDecimal("20"));
        request.setCurrencyCode("cny");
        request.setPaymentMethod("card");
        request.setRemark(" 午餐 ");
        return request;
    }

    private static CanteenMealRecord record(Long id, Long companyId, String status) {
        CanteenMealRecord record = new CanteenMealRecord();
        record.setId(id);
        record.setCompanyId(companyId);
        record.setMealRecordNo("GAD-CMR000001");
        record.setCanteenId(10L);
        record.setMealPeriodId(2L);
        record.setEmployeeId(100L);
        record.setEmployeeName("张三");
        record.setDepartmentId(5L);
        record.setDinerType("EMPLOYEE");
        record.setMealMethod("DINE_IN");
        record.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0));
        record.setQuantity(new BigDecimal("1"));
        record.setGrossAmount(new BigDecimal("20.00"));
        record.setSubsidyAmount(new BigDecimal("5.00"));
        record.setPayableAmount(new BigDecimal("15.00"));
        record.setCurrencyCode("CNY");
        record.setPaymentMethod("CARD");
        record.setRecordSource("MANUAL");
        record.setRecordStatus(status);
        record.setRecordedBy(8L);
        record.setRecordedAt(LocalDateTime.of(2026, 12, 17, 12, 1, 0));
        record.setRemark("午餐");
        return record;
    }

    @Test
    void create_calculatesSubsidyAndPayableAndDelegates() {
        CanteenMealRecordUpsertRequest request = createRequest();

        String id = service.create(request, "k");

        assertEquals("700", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(subsidyCalculator).calculate(1L, 10L, 2L, 100L, 5L, "EMPLOYEE",
                LocalDate.of(2026, 12, 17), new BigDecimal("20.00"));
        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        ArgumentCaptor<Map<String, Object>> snapshotCaptor = ArgumentCaptor.forClass(Map.class);
        verify(txService).create(recordCaptor.capture(), snapshotCaptor.capture(),
                eq(CanteenMealConstants.DEFAULT_CREATE_REASON), same(operator), eq("k"), any());
        CanteenMealRecord saved = recordCaptor.getValue();
        assertNull(saved.getId());
        assertNull(saved.getMealRecordNo());
        assertEquals(1L, saved.getCompanyId());
        assertEquals(10L, saved.getCanteenId());
        assertEquals(2L, saved.getMealPeriodId());
        assertEquals(100L, saved.getEmployeeId());
        assertEquals("张三", saved.getEmployeeName());
        assertEquals(5L, saved.getDepartmentId());
        assertEquals("EMPLOYEE", saved.getDinerType());
        assertEquals("DINE_IN", saved.getMealMethod());
        assertEquals(LocalDateTime.of(2026, 12, 17, 12, 0, 0), saved.getMealAt());
        assertEquals(new BigDecimal("1"), saved.getQuantity());
        assertEquals(new BigDecimal("20.00"), saved.getGrossAmount());
        assertEquals(new BigDecimal("5.00"), saved.getSubsidyAmount());
        assertEquals(new BigDecimal("15.00"), saved.getPayableAmount());
        assertEquals("CNY", saved.getCurrencyCode());
        assertEquals("CARD", saved.getPaymentMethod());
        assertEquals("MANUAL", saved.getRecordSource());
        assertEquals("NORMAL", saved.getRecordStatus());
        assertNull(saved.getExternalRecordNo());
        assertEquals(2L, saved.getRecordedBy());
        assertNotNull(saved.getRecordedAt());
        assertEquals("午餐", saved.getRemark());
        assertEquals("5.00", snapshotCaptor.getValue().get("subsidyAmount"));
        verify(recordMapper, never()).selectCount(any());
    }

    @Test
    void create_rejectsManualMealRecordNo() {
        CanteenMealRecordUpsertRequest request = createRequest();
        request.setMealRecordNo("GAD-CMR999999");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(request, "k"));

        assertEquals("就餐记录编号由系统生成，不允许手工填写", ex.getMessage());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_rejectsNullRequestMissingCompanyAndNonNormalStatus() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.create(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        CanteenMealRecordUpsertRequest noCompany = createRequest();
        noCompany.setCompanyId(null);
        ServiceException companyEx = assertThrows(ServiceException.class, () -> service.create(noCompany, "k"));
        assertEquals("缺少公司ID", companyEx.getMessage());

        CanteenMealRecordUpsertRequest badStatusValue = createRequest();
        badStatusValue.setRecordStatus("UNKNOWN");
        ServiceException unknownEx = assertThrows(ServiceException.class, () -> service.create(badStatusValue, "k"));
        assertEquals("就餐记录状态不正确：UNKNOWN", unknownEx.getMessage());

        CanteenMealRecordUpsertRequest badStatus = createRequest();
        badStatus.setRecordStatus("VOID");
        ServiceException statusEx = assertThrows(ServiceException.class, () -> service.create(badStatus, "k"));
        assertEquals("新建就餐记录状态仅支持 NORMAL", statusEx.getMessage());
    }

    @Test
    void create_defaultsDinerTypeMealMethodAndSourceToManual() {
        CanteenMealRecordUpsertRequest request = createRequest();
        request.setDinerType(null);
        request.setMealMethod(null);
        request.setRecordSource(null);
        request.setPaymentMethod(null);
        request.setEmployeeId(null);
        request.setEmployeeName(null);
        request.setDepartmentId(null);
        request.setRemark(null);

        assertEquals("700", service.create(request, "k"));

        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        verify(txService).create(recordCaptor.capture(), any(), eq(CanteenMealConstants.DEFAULT_CREATE_REASON),
                same(operator), eq("k"), any());
        CanteenMealRecord saved = recordCaptor.getValue();
        assertEquals("EMPLOYEE", saved.getDinerType());
        assertEquals("DINE_IN", saved.getMealMethod());
        assertEquals("MANUAL", saved.getRecordSource());
        assertNull(saved.getPaymentMethod());
        assertNull(saved.getEmployeeId());
        assertNull(saved.getEmployeeName());
        assertNull(saved.getDepartmentId());
        assertNull(saved.getRemark());
    }

    @Test
    void create_requiresExternalRecordNoForExternalSourcesAndChecksDuplicate() {
        CanteenMealRecordUpsertRequest missing = createRequest();
        missing.setRecordSource("device");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(missing, "k"));
        assertEquals("外部消费流水号不能为空", ex.getMessage());

        when(recordMapper.selectCount(any())).thenReturn(1L);
        CanteenMealRecordUpsertRequest duplicate = createRequest();
        duplicate.setRecordSource("API");
        duplicate.setExternalRecordNo(" EXT-1 ");
        ServiceException dupEx = assertThrows(ServiceException.class, () -> service.create(duplicate, "k"));
        assertEquals("外部消费流水已存在，疑似重复消费", dupEx.getMessage());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());

        when(recordMapper.selectCount(any())).thenReturn(0L);
        assertEquals("700", service.create(duplicate, "k"));
        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        verify(txService).create(recordCaptor.capture(), any(), any(), any(), any(), any());
        assertEquals("API", recordCaptor.getValue().getRecordSource());
        assertEquals("EXT-1", recordCaptor.getValue().getExternalRecordNo());
    }

    @Test
    void create_validatesRequestFields() {
        CanteenMealRecordUpsertRequest noCanteen = createRequest();
        noCanteen.setCanteenId(null);
        assertEquals("餐厅ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noCanteen, "k")).getMessage());

        CanteenMealRecordUpsertRequest noPeriod = createRequest();
        noPeriod.setMealPeriodId(null);
        assertEquals("餐次ID不能为空",
                assertThrows(ServiceException.class, () -> service.create(noPeriod, "k")).getMessage());

        CanteenMealRecordUpsertRequest noMealAt = createRequest();
        noMealAt.setMealAt(null);
        assertEquals("就餐时间不能为空",
                assertThrows(ServiceException.class, () -> service.create(noMealAt, "k")).getMessage());

        CanteenMealRecordUpsertRequest nullQuantity = createRequest();
        nullQuantity.setQuantity(null);
        assertEquals("就餐份数不能为空",
                assertThrows(ServiceException.class, () -> service.create(nullQuantity, "k")).getMessage());

        CanteenMealRecordUpsertRequest zeroQuantity = createRequest();
        zeroQuantity.setQuantity(BigDecimal.ZERO);
        assertEquals("就餐份数必须大于 0",
                assertThrows(ServiceException.class, () -> service.create(zeroQuantity, "k")).getMessage());

        CanteenMealRecordUpsertRequest badQuantity = createRequest();
        badQuantity.setQuantity(new BigDecimal("1.12345"));
        assertEquals("就餐份数最多保留 4 位小数",
                assertThrows(ServiceException.class, () -> service.create(badQuantity, "k")).getMessage());

        CanteenMealRecordUpsertRequest noGross = createRequest();
        noGross.setGrossAmount(null);
        assertEquals("原始金额不能为空",
                assertThrows(ServiceException.class, () -> service.create(noGross, "k")).getMessage());

        CanteenMealRecordUpsertRequest badGross = createRequest();
        badGross.setGrossAmount(new BigDecimal("1.234"));
        assertEquals("原始金额最多保留 2 位小数",
                assertThrows(ServiceException.class, () -> service.create(badGross, "k")).getMessage());

        CanteenMealRecordUpsertRequest noCurrency = createRequest();
        noCurrency.setCurrencyCode(" ");
        assertEquals("币种不能为空",
                assertThrows(ServiceException.class, () -> service.create(noCurrency, "k")).getMessage());

        CanteenMealRecordUpsertRequest badDiner = createRequest();
        badDiner.setDinerType("ROBOT");
        assertEquals("就餐人类型不正确：ROBOT",
                assertThrows(ServiceException.class, () -> service.create(badDiner, "k")).getMessage());

        CanteenMealRecordUpsertRequest badMethod = createRequest();
        badMethod.setMealMethod("FLY");
        assertEquals("就餐方式不正确：FLY",
                assertThrows(ServiceException.class, () -> service.create(badMethod, "k")).getMessage());

        CanteenMealRecordUpsertRequest badPayment = createRequest();
        badPayment.setPaymentMethod("CRYPTO");
        assertEquals("支付方式不正确：CRYPTO",
                assertThrows(ServiceException.class, () -> service.create(badPayment, "k")).getMessage());

        CanteenMealRecordUpsertRequest badSource = createRequest();
        badSource.setRecordSource("FAX");
        assertEquals("就餐记录来源不正确：FAX",
                assertThrows(ServiceException.class, () -> service.create(badSource, "k")).getMessage());

        CanteenMealRecordUpsertRequest longName = createRequest();
        longName.setEmployeeName("张".repeat(129));
        assertEquals("员工姓名超长，最多 128 字符",
                assertThrows(ServiceException.class, () -> service.create(longName, "k")).getMessage());

        CanteenMealRecordUpsertRequest badDept = createRequest();
        badDept.setDepartmentId(0L);
        assertEquals("部门ID格式不正确",
                assertThrows(ServiceException.class, () -> service.create(badDept, "k")).getMessage());

        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_validatesReferencesAndServicePlanConsistency() {
        CanteenMealRecordUpsertRequest request = createRequest();
        when(canteenMapper.selectById(10L)).thenReturn(null);
        assertEquals("餐厅不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());
        when(canteenMapper.selectById(10L)).thenReturn(canteen(10L, 9L));
        assertEquals("餐厅不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());
        when(canteenMapper.selectById(10L)).thenReturn(canteen(10L, 1L));

        when(periodMapper.selectById(2L)).thenReturn(null);
        assertEquals("餐次不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());
        when(periodMapper.selectById(2L)).thenReturn(period(2L, 10L, 9L));
        assertEquals("餐次不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());
        when(periodMapper.selectById(2L)).thenReturn(period(2L, 11L, 1L));
        assertEquals("餐次不属于所选餐厅",
                assertThrows(ServiceException.class, () -> service.create(request, "k")).getMessage());
        when(periodMapper.selectById(2L)).thenReturn(period(2L, 10L, 1L));

        CanteenMealRecordUpsertRequest withPlan = createRequest();
        withPlan.setServicePlanId(30L);
        when(planMapper.selectById(30L)).thenReturn(null);
        assertEquals("供餐计划不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(withPlan, "k")).getMessage());
        when(planMapper.selectById(30L)).thenReturn(plan(30L, 10L, 2L, 9L, LocalDate.of(2026, 12, 17)));
        assertEquals("供餐计划不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.create(withPlan, "k")).getMessage());
        when(planMapper.selectById(30L)).thenReturn(plan(30L, 11L, 2L, 1L, LocalDate.of(2026, 12, 17)));
        assertEquals("供餐计划与就餐餐厅不一致",
                assertThrows(ServiceException.class, () -> service.create(withPlan, "k")).getMessage());
        when(planMapper.selectById(30L)).thenReturn(plan(30L, 10L, 3L, 1L, LocalDate.of(2026, 12, 17)));
        assertEquals("供餐计划与就餐餐次不一致",
                assertThrows(ServiceException.class, () -> service.create(withPlan, "k")).getMessage());
        when(planMapper.selectById(30L)).thenReturn(plan(30L, 10L, 2L, 1L, LocalDate.of(2026, 12, 18)));
        assertEquals("供餐计划日期与就餐日期不一致",
                assertThrows(ServiceException.class, () -> service.create(withPlan, "k")).getMessage());

        when(planMapper.selectById(30L)).thenReturn(plan(30L, 10L, 2L, 1L, LocalDate.of(2026, 12, 17)));
        assertEquals("700", service.create(withPlan, "k"));
        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        verify(txService).create(recordCaptor.capture(), any(), any(), any(), any(), any());
        assertEquals(30L, recordCaptor.getValue().getServicePlanId());
    }

    @Test
    void create_rejectsTamperedSubsidyOrPayableAndSubsidyOverGross() {
        CanteenMealRecordUpsertRequest tamperedSubsidy = createRequest();
        tamperedSubsidy.setSubsidyAmount(new BigDecimal("8.00"));
        assertEquals("补贴金额由系统按补贴标准计算，不允许手工指定",
                assertThrows(ServiceException.class, () -> service.create(tamperedSubsidy, "k")).getMessage());

        CanteenMealRecordUpsertRequest matchingSubsidy = createRequest();
        matchingSubsidy.setSubsidyAmount(new BigDecimal("5"));
        matchingSubsidy.setPayableAmount(new BigDecimal("15.00"));
        assertEquals("700", service.create(matchingSubsidy, "k"));

        CanteenMealRecordUpsertRequest tamperedPayable = createRequest();
        tamperedPayable.setPayableAmount(new BigDecimal("12.00"));
        assertEquals("原始金额必须等于补贴金额与个人应付金额之和",
                assertThrows(ServiceException.class, () -> service.create(tamperedPayable, "k")).getMessage());

        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(calculation("25.00"));
        assertEquals("补贴金额不得超过原始金额",
                assertThrows(ServiceException.class, () -> service.create(createRequest(), "k")).getMessage());
    }

    @Test
    void create_supportsZeroSubsidyAndPropagatesEligibilityFailure() {
        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(calculation("0.00"));
        assertEquals("700", service.create(createRequest(), "k"));
        ArgumentCaptor<CanteenMealRecord> recordCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        verify(txService).create(recordCaptor.capture(), any(), any(), any(), any(), any());
        assertEquals(0, BigDecimal.ZERO.compareTo(recordCaptor.getValue().getSubsidyAmount()));
        assertEquals(0, new BigDecimal("20.00").compareTo(recordCaptor.getValue().getPayableAmount()));

        when(subsidyCalculator.calculate(any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new ServiceException("员工就餐资格无效或已失效，无法记录员工就餐"));
        ServiceException ex = assertThrows(ServiceException.class, () -> service.create(createRequest(), "k"));
        assertEquals("员工就餐资格无效或已失效，无法记录员工就餐", ex.getMessage());
    }

    @Test
    void create_replaysIdempotentResult() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(700L);

        assertEquals("700", service.create(createRequest(), "k"));

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(subsidyCalculator, never()).calculate(any(), any(), any(), any(), any(), any(), any(), any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
        verify(canteenMapper, never()).selectById(any());
    }

    @Test
    void update_allowsMutableFieldsForNormalRecordAndBuildsSnapshots() {
        CanteenMealRecord current = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(current);
        CanteenMealRecordUpsertRequest request = new CanteenMealRecordUpsertRequest();
        request.setId(700L);
        request.setCompanyId(1L);
        request.setCanteenId(10L);
        request.setMealPeriodId(2L);
        request.setEmployeeId(100L);
        request.setDinerType("employee");
        request.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 0, 0));
        request.setQuantity(new BigDecimal("1"));
        request.setGrossAmount(new BigDecimal("20"));
        request.setSubsidyAmount(new BigDecimal("5"));
        request.setPayableAmount(new BigDecimal("15"));
        request.setCurrencyCode("cny");
        request.setRecordSource("manual");
        request.setRecordStatus("normal");
        request.setMealMethod("takeaway");
        request.setPaymentMethod("cash");
        request.setEmployeeName(" 李四 ");
        request.setDepartmentId(6L);
        request.setRemark(" 新备注 ");

        service.update(request, "k");

        ArgumentCaptor<CanteenMealRecord> afterCaptor = ArgumentCaptor.forClass(CanteenMealRecord.class);
        ArgumentCaptor<String> beforeJsonCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterJsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).update(same(current), afterCaptor.capture(), beforeJsonCaptor.capture(),
                afterJsonCaptor.capture(), eq(CanteenMealConstants.DEFAULT_UPDATE_REASON), same(operator),
                eq("k"), any());
        CanteenMealRecord after = afterCaptor.getValue();
        assertEquals("TAKEAWAY", after.getMealMethod());
        assertEquals("CASH", after.getPaymentMethod());
        assertEquals("李四", after.getEmployeeName());
        assertEquals(6L, after.getDepartmentId());
        assertEquals("新备注", after.getRemark());
        assertEquals("NORMAL", after.getRecordStatus());
        assertTrue(beforeJsonCaptor.getValue().contains("\"mealMethod\":\"DINE_IN\""));
        assertTrue(beforeJsonCaptor.getValue().contains("\"remark\":\"午餐\""));
        assertTrue(beforeJsonCaptor.getValue().contains("\"id\":700"));
        assertTrue(afterJsonCaptor.getValue().contains("\"mealMethod\":\"TAKEAWAY\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"remark\":\"新备注\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"employeeName\":\"李四\""));
        assertTrue(afterJsonCaptor.getValue().contains("\"id\":700"));
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void update_rejectsInvalidStateImmutableFieldsAndStatusChanges() {
        CanteenMealRecordUpsertRequest base = new CanteenMealRecordUpsertRequest();
        base.setId(700L);
        base.setCompanyId(1L);
        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(base, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.update(base, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        assertEquals("仅正常状态就餐记录允许修改",
                assertThrows(ServiceException.class, () -> service.update(base, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "REVERSED"));
        assertEquals("仅正常状态就餐记录允许修改",
                assertThrows(ServiceException.class, () -> service.update(base, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "NORMAL"));

        CanteenMealRecordUpsertRequest missingId = new CanteenMealRecordUpsertRequest();
        missingId.setCompanyId(1L);
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.update(missingId, "k")).getMessage());

        CanteenMealRecordUpsertRequest noCompany = new CanteenMealRecordUpsertRequest();
        noCompany.setId(700L);
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.update(noCompany, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedCanteen = new CanteenMealRecordUpsertRequest();
        tamperedCanteen.setId(700L);
        tamperedCanteen.setCompanyId(1L);
        tamperedCanteen.setCanteenId(11L);
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedCanteen, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedPeriod = new CanteenMealRecordUpsertRequest();
        tamperedPeriod.setId(700L);
        tamperedPeriod.setCompanyId(1L);
        tamperedPeriod.setMealPeriodId(3L);
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedPeriod, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedEmployee = new CanteenMealRecordUpsertRequest();
        tamperedEmployee.setId(700L);
        tamperedEmployee.setCompanyId(1L);
        tamperedEmployee.setEmployeeId(109L);
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedEmployee, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedDiner = new CanteenMealRecordUpsertRequest();
        tamperedDiner.setId(700L);
        tamperedDiner.setCompanyId(1L);
        tamperedDiner.setDinerType("VISITOR");
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedDiner, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedMealAt = new CanteenMealRecordUpsertRequest();
        tamperedMealAt.setId(700L);
        tamperedMealAt.setCompanyId(1L);
        tamperedMealAt.setMealAt(LocalDateTime.of(2026, 12, 17, 12, 30, 0));
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedMealAt, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedQuantity = new CanteenMealRecordUpsertRequest();
        tamperedQuantity.setId(700L);
        tamperedQuantity.setCompanyId(1L);
        tamperedQuantity.setQuantity(new BigDecimal("2"));
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedQuantity, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedGross = new CanteenMealRecordUpsertRequest();
        tamperedGross.setId(700L);
        tamperedGross.setCompanyId(1L);
        tamperedGross.setGrossAmount(new BigDecimal("21.00"));
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedGross, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedSubsidy = new CanteenMealRecordUpsertRequest();
        tamperedSubsidy.setId(700L);
        tamperedSubsidy.setCompanyId(1L);
        tamperedSubsidy.setSubsidyAmount(new BigDecimal("4.00"));
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedSubsidy, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedPayable = new CanteenMealRecordUpsertRequest();
        tamperedPayable.setId(700L);
        tamperedPayable.setCompanyId(1L);
        tamperedPayable.setPayableAmount(new BigDecimal("16.00"));
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedPayable, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedCurrency = new CanteenMealRecordUpsertRequest();
        tamperedCurrency.setId(700L);
        tamperedCurrency.setCompanyId(1L);
        tamperedCurrency.setCurrencyCode("USD");
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedCurrency, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedExternal = new CanteenMealRecordUpsertRequest();
        tamperedExternal.setId(700L);
        tamperedExternal.setCompanyId(1L);
        tamperedExternal.setExternalRecordNo("EXT-9");
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedExternal, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedSource = new CanteenMealRecordUpsertRequest();
        tamperedSource.setId(700L);
        tamperedSource.setCompanyId(1L);
        tamperedSource.setRecordSource("DEVICE");
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedSource, "k")).getMessage());

        CanteenMealRecordUpsertRequest tamperedPlan = new CanteenMealRecordUpsertRequest();
        tamperedPlan.setId(700L);
        tamperedPlan.setCompanyId(1L);
        tamperedPlan.setServicePlanId(31L);
        assertEquals("就餐记录消费信息不允许修改",
                assertThrows(ServiceException.class, () -> service.update(tamperedPlan, "k")).getMessage());

        CanteenMealRecordUpsertRequest statusChange = new CanteenMealRecordUpsertRequest();
        statusChange.setId(700L);
        statusChange.setCompanyId(1L);
        statusChange.setRecordStatus("VOID");
        assertEquals("就餐记录状态请通过作废或冲销接口维护",
                assertThrows(ServiceException.class, () -> service.update(statusChange, "k")).getMessage());

        CanteenMealRecordUpsertRequest badStatusChange = new CanteenMealRecordUpsertRequest();
        badStatusChange.setId(700L);
        badStatusChange.setCompanyId(1L);
        badStatusChange.setRecordStatus("BROKEN");
        assertEquals("就餐记录状态不正确：BROKEN",
                assertThrows(ServiceException.class, () -> service.update(badStatusChange, "k")).getMessage());

        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void update_replaysIdempotentResultAndRejectsNullRequest() {
        ServiceException nullEx = assertThrows(ServiceException.class, () -> service.update(null, "k"));
        assertEquals("请求体不能为空", nullEx.getMessage());

        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(700L);
        CanteenMealRecordUpsertRequest request = new CanteenMealRecordUpsertRequest();
        request.setId(700L);
        request.setCompanyId(1L);
        service.update(request, "k");
        verify(recordMapper, never()).selectById(any());
        verify(txService, never()).update(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void voidRecord_requiresReasonAndValidRecordState() {
        ServiceException nullReq = assertThrows(ServiceException.class,
                () -> service.voidRecord(1L, 700L, null, "k"));
        assertEquals("作废原因不能为空", nullReq.getMessage());

        CanteenActionRequest blankReason = new CanteenActionRequest();
        ServiceException blankEx = assertThrows(ServiceException.class,
                () -> service.voidRecord(1L, 700L, blankReason, "k"));
        assertEquals("作废原因不能为空", blankEx.getMessage());

        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason("录错");
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.voidRecord(null, 700L, request, "k")).getMessage());
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, null, request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, 700L, request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, 700L, request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "REVERSED"));
        assertEquals("已冲销的就餐记录不允许作废",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, 700L, request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "VOID"));
        assertEquals("就餐记录已作废",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, 700L, request, "k")).getMessage());

        when(recordMapper.selectById(700L)).thenReturn(record(700L, 1L, "LOCKED"));
        assertEquals("仅正常状态就餐记录允许作废",
                assertThrows(ServiceException.class, () -> service.voidRecord(1L, 700L, request, "k")).getMessage());

        verify(txService, never()).voidRecord(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void voidRecord_snapshotsBeforeAndAfterAndDelegates() {
        CanteenMealRecord current = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(current);
        CanteenActionRequest request = new CanteenActionRequest();
        request.setReason(" 重复记账 ");

        service.voidRecord(1L, 700L, request, "k");

        ArgumentCaptor<String> beforeCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> afterCaptor = ArgumentCaptor.forClass(String.class);
        verify(txService).voidRecord(same(current), beforeCaptor.capture(), afterCaptor.capture(),
                eq("重复记账"), same(operator), eq("k"), any());
        assertTrue(beforeCaptor.getValue().contains("\"recordStatus\":\"NORMAL\""));
        assertTrue(afterCaptor.getValue().contains("\"recordStatus\":\"VOID\""));
        assertTrue(afterCaptor.getValue().contains("\"id\":700"));
        assertEquals("NORMAL", current.getRecordStatus());
        verify(companyScopeResolver).assertWritable(2L, 1L);
    }

    @Test
    void voidRecord_replaysIdempotentResultAndAcceptsChangeReason() {
        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(700L);
        CanteenActionRequest request = new CanteenActionRequest();
        request.setChangeReason("重复记账");

        service.voidRecord(1L, 700L, request, "k");
        verify(recordMapper, never()).selectById(any());
        verify(txService, never()).voidRecord(any(), any(), any(), any(), any(), any(), any());

        when(idempotencyGuard.findReplayResult(any(), any(), any())).thenReturn(null);
        CanteenMealRecord current = record(700L, 1L, "NORMAL");
        when(recordMapper.selectById(700L)).thenReturn(current);
        CanteenActionRequest blankReason = new CanteenActionRequest();
        blankReason.setReason("  ");
        blankReason.setChangeReason(" 通过变更原因作废 ");
        service.voidRecord(1L, 700L, blankReason, "k");
        verify(txService).voidRecord(same(current), any(), any(), eq("通过变更原因作废"), same(operator),
                eq("k"), any());
    }

    @Test
    void pageAndDetail_guardFiltersAndCompanyScope() {
        assertEquals("查询条件不能为空",
                assertThrows(ServiceException.class, () -> service.page(null)).getMessage());

        CanteenMealRecordQuery noCompany = new CanteenMealRecordQuery();
        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.page(noCompany)).getMessage());

        CanteenMealRecordQuery badDiner = new CanteenMealRecordQuery();
        badDiner.setCompanyId(1L);
        badDiner.setDinerType("ROBOT");
        assertEquals("就餐人类型不正确：ROBOT",
                assertThrows(ServiceException.class, () -> service.page(badDiner)).getMessage());

        CanteenMealRecordQuery badSource = new CanteenMealRecordQuery();
        badSource.setCompanyId(1L);
        badSource.setRecordSource("FAX");
        assertEquals("就餐记录来源不正确：FAX",
                assertThrows(ServiceException.class, () -> service.page(badSource)).getMessage());

        CanteenMealRecordQuery badStatus = new CanteenMealRecordQuery();
        badStatus.setCompanyId(1L);
        badStatus.setRecordStatus("BROKEN");
        assertEquals("就餐记录状态不正确：BROKEN",
                assertThrows(ServiceException.class, () -> service.page(badStatus)).getMessage());

        CanteenMealRecordQuery query = new CanteenMealRecordQuery();
        query.setCompanyId(1L);
        query.setCanteenId(10L);
        query.setMealPeriodId(2L);
        query.setEmployeeId(100L);
        query.setDinerType(" employee ");
        query.setRecordSource(" manual ");
        query.setRecordStatus(" normal ");
        query.setExternalRecordNo(" EXT-1 ");
        query.setMealAtFrom(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setMealAtTo(LocalDateTime.of(2026, 12, 31, 23, 59));
        query.setKeyword(" 张 ");

        when(recordMapper.selectPage(any(), any())).thenReturn(null);
        Page<?> emptyResult = (Page<?>) service.page(query);
        assertEquals(0L, emptyResult.getTotal());
        assertTrue(emptyResult.getRecords().isEmpty());

        CanteenMealRecord row = record(700L, 1L, "NORMAL");
        row.setCreatedAt(LocalDateTime.of(2026, 12, 17, 12, 2, 0));
        Page<CanteenMealRecord> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(recordMapper.selectPage(any(), any())).thenReturn(page);

        Page<?> result = (Page<?>) service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        CanteenMealRecordVO vo = (CanteenMealRecordVO) result.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-CMR000001", vo.getMealRecordNo());
        assertEquals("10", vo.getCanteenId());
        assertEquals("2", vo.getMealPeriodId());
        assertEquals("100", vo.getEmployeeId());
        assertEquals("张三", vo.getEmployeeName());
        assertEquals("5", vo.getDepartmentId());
        assertEquals("EMPLOYEE", vo.getDinerType());
        assertEquals("DINE_IN", vo.getMealMethod());
        assertEquals("2026-12-17 12:00:00", vo.getMealAt());
        assertEquals("1", vo.getQuantity());
        assertEquals("20.00", vo.getGrossAmount());
        assertEquals("5.00", vo.getSubsidyAmount());
        assertEquals("15.00", vo.getPayableAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertEquals("CARD", vo.getPaymentMethod());
        assertEquals("MANUAL", vo.getRecordSource());
        assertEquals("NORMAL", vo.getRecordStatus());
        assertEquals("8", vo.getRecordedBy());
        assertEquals("2026-12-17 12:01:00", vo.getRecordedAt());
        assertEquals("午餐", vo.getRemark());
        assertEquals("2026-12-17 12:02:00", vo.getCreatedAt());
        verify(recordMapper, times(2)).selectPage(any(), any());

        when(recordMapper.selectById(700L)).thenReturn(row);
        CanteenMealRecordVO detail = service.detail(1L, 700L);
        assertEquals("700", detail.getId());
        assertEquals("2026-12-17 12:00:00", detail.getMealAt());

        assertEquals("缺少公司ID",
                assertThrows(ServiceException.class, () -> service.detail(null, 700L)).getMessage());
        assertEquals("就餐记录ID不能为空",
                assertThrows(ServiceException.class, () -> service.detail(1L, null)).getMessage());
        when(recordMapper.selectById(700L)).thenReturn(null);
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 700L)).getMessage());
        when(recordMapper.selectById(700L)).thenReturn(record(700L, 9L, "NORMAL"));
        assertEquals("就餐记录不存在或无权访问",
                assertThrows(ServiceException.class, () -> service.detail(1L, 700L)).getMessage());
    }
}
