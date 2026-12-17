package com.bory.gad.canteen.finance;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.base.constants.CanteenBaseConstants;
import com.bory.gad.canteen.base.domain.Canteen;
import com.bory.gad.canteen.base.domain.CanteenEmployeeEligibility;
import com.bory.gad.canteen.base.domain.CanteenMealPeriod;
import com.bory.gad.canteen.base.mapper.CanteenEmployeeEligibilityMapper;
import com.bory.gad.canteen.base.mapper.CanteenMapper;
import com.bory.gad.canteen.base.mapper.CanteenMealPeriodMapper;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenDailyStatistics;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsGenerateRequest;
import com.bory.gad.canteen.finance.dto.CanteenDailyStatisticsQuery;
import com.bory.gad.canteen.finance.mapper.CanteenDailyStatisticsMapper;
import com.bory.gad.canteen.finance.service.impl.CanteenDailyStatisticsServiceImpl;
import com.bory.gad.canteen.finance.service.impl.CanteenDailyStatisticsTxService;
import com.bory.gad.canteen.finance.vo.CanteenDailyStatisticsVO;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.mapper.CanteenMealRecordMapper;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 餐厅营业日统计快照守卫（gad_canteen_daily_statistics，批次7C）：按
 * (company_id, canteen_id, statistics_date, meal_period_id) 幂等生成/刷新（meal_period_id NULL=全天）：
 * 只读汇总 7A 就餐资格（ACTIVE、valid_from≤当日、valid_to 空或≥当日、餐厅/餐次为空或匹配、员工去重）与
 * 7B 就餐记录（当日 [00:00,次日00:00)、排除 REVERSED/VOID、可选餐次过滤、就餐人按 employee_id→姓名→
 * 外部流水号→记录ID 去重、数量 4 位/金额 2 位 HALF_UP、币种唯一才回填）；餐厅与餐次归属同公司同餐厅校验；
 * NULL 安全存在性查询（meal_period_id IS NULL）与 CAS 刷新（CAS 冲突/并发 DuplicateKey 转业务冲突）；
 * 批量生成（全天 + 各餐次，或指定餐厅/餐次）；审计 GAD_CANTEEN_DAILY_STATISTICS；分页与详情。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class CanteenDailyStatisticsGuardTest extends CanteenFinanceGuardTestBase {

    private static final LocalDate STAT_DATE = LocalDate.of(2026, 6, 15);

    private CanteenDailyStatisticsMapper snapshotMapper;

    private CanteenMapper canteenMapper;

    private CanteenMealPeriodMapper mealPeriodMapper;

    private CanteenEmployeeEligibilityMapper eligibilityMapper;

    private CanteenMealRecordMapper mealRecordMapper;

    private AuditTrail auditTrail;

    private CompanyScopeResolver companyScopeResolver;

    private CanteenDailyStatisticsServiceImpl service;

    @BeforeEach
    void setUp() {
        snapshotMapper = mock(CanteenDailyStatisticsMapper.class);
        canteenMapper = mock(CanteenMapper.class);
        mealPeriodMapper = mock(CanteenMealPeriodMapper.class);
        eligibilityMapper = mock(CanteenEmployeeEligibilityMapper.class);
        mealRecordMapper = mock(CanteenMealRecordMapper.class);
        auditTrail = mock(AuditTrail.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);

        when(canteenMapper.selectById(3001L)).thenReturn(canteen(3001L, 1L));
        when(canteenMapper.selectList(any())).thenReturn(List.of(canteen(3001L, 1L)));
        when(mealPeriodMapper.selectById(4001L)).thenReturn(mealPeriod(4001L, 1L, 3001L));
        when(mealPeriodMapper.selectList(any())).thenReturn(List.of());
        when(eligibilityMapper.selectList(any())).thenReturn(List.of());
        when(mealRecordMapper.selectList(any())).thenReturn(List.of());
        when(snapshotMapper.selectList(any())).thenReturn(List.of());
        when(snapshotMapper.insert(any(CanteenDailyStatistics.class))).thenAnswer(invocation -> {
            CanteenDailyStatistics entity = invocation.getArgument(0);
            entity.setId(5001L);
            return 1;
        });
        when(snapshotMapper.update(isNull(), any())).thenReturn(1);

        CanteenDailyStatisticsTxService realTx = new CanteenDailyStatisticsTxService(snapshotMapper, auditTrail);
        service = new CanteenDailyStatisticsServiceImpl(realTx, snapshotMapper, canteenMapper,
                mealPeriodMapper, eligibilityMapper, mealRecordMapper, companyScopeResolver);
    }

    // ------------------------------------------------------------ 夹具

    private static Canteen canteen(long id, long companyId) {
        Canteen canteen = new Canteen();
        canteen.setId(id);
        canteen.setCompanyId(companyId);
        return canteen;
    }

    private static CanteenMealPeriod mealPeriod(long id, long companyId, long canteenId) {
        CanteenMealPeriod period = new CanteenMealPeriod();
        period.setId(id);
        period.setCompanyId(companyId);
        period.setCanteenId(canteenId);
        period.setSortOrder(1);
        return period;
    }

    private static CanteenEmployeeEligibility eligibility(Long employeeId) {
        CanteenEmployeeEligibility eligibility = new CanteenEmployeeEligibility();
        eligibility.setEmployeeId(employeeId);
        return eligibility;
    }

    private static CanteenMealRecord mealRecord(Long id, Long employeeId, String employeeName,
                                               String externalRecordNo, String quantity, String grossAmount,
                                               String subsidyAmount, String payableAmount, String currencyCode) {
        CanteenMealRecord record = new CanteenMealRecord();
        record.setId(id);
        record.setEmployeeId(employeeId);
        record.setEmployeeName(employeeName);
        record.setExternalRecordNo(externalRecordNo);
        record.setQuantity(quantity == null ? null : new BigDecimal(quantity));
        record.setGrossAmount(grossAmount == null ? null : new BigDecimal(grossAmount));
        record.setSubsidyAmount(subsidyAmount == null ? null : new BigDecimal(subsidyAmount));
        record.setPayableAmount(payableAmount == null ? null : new BigDecimal(payableAmount));
        record.setCurrencyCode(currencyCode);
        return record;
    }

    private static CanteenDailyStatisticsGenerateRequest generateRequest(Long companyId, Long canteenId,
                                                                         LocalDate date, Long mealPeriodId) {
        CanteenDailyStatisticsGenerateRequest request = new CanteenDailyStatisticsGenerateRequest();
        request.setCompanyId(companyId);
        request.setCanteenId(canteenId);
        request.setStatisticsDate(date);
        request.setMealPeriodId(mealPeriodId);
        return request;
    }

    private static CanteenDailyStatistics existing(long id, long companyId, long canteenId, LocalDate date,
                                                   Long mealPeriodId) {
        CanteenDailyStatistics snapshot = new CanteenDailyStatistics();
        snapshot.setId(id);
        snapshot.setCompanyId(companyId);
        snapshot.setCanteenId(canteenId);
        snapshot.setStatisticsDate(date);
        snapshot.setMealPeriodId(mealPeriodId);
        snapshot.setEligibleCount(99);
        snapshot.setActualDinerCount(88);
        snapshot.setMealQuantity(new BigDecimal("99.0000"));
        snapshot.setGrossAmount(new BigDecimal("99.00"));
        snapshot.setSubsidyAmount(new BigDecimal("9.00"));
        snapshot.setPayableAmount(new BigDecimal("90.00"));
        snapshot.setCurrencyCode("USD");
        snapshot.setGeneratedAt(LocalDateTime.of(2026, 6, 14, 23, 0));
        snapshot.setCreatedAt(LocalDateTime.of(2026, 6, 14, 1, 0));
        return snapshot;
    }

    private static <T> AbstractWrapper<?, ?, ?> captureList(BaseMapper<T> mapper) {
        ArgumentCaptor<Wrapper<T>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    private static <T> AbstractWrapper<?, ?, ?> captureUpdate(BaseMapper<T> mapper) {
        ArgumentCaptor<Wrapper<T>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    // ------------------------------------------------------------ 全天汇总口径

    @Test
    void generate_wholeDay_computesCalibersAndUpsertsWithNullSafeLookup() {
        when(eligibilityMapper.selectList(any())).thenReturn(List.of(
                eligibility(11L), eligibility(11L), eligibility(12L), eligibility(null)));
        when(mealRecordMapper.selectList(any())).thenReturn(List.of(
                mealRecord(901L, 11L, "张三", null, "1.5000", "30.005", "5.00", "25.005", "cny"),
                mealRecord(902L, 11L, "张三", null, "2.0000", "20.00", "0.00", "20.00", "CNY"),
                mealRecord(903L, null, " 张三 ", null, "0.5000", "10.00", "2.00", "8.00", " cny "),
                mealRecord(904L, null, "张三", null, "1.0000", null, null, null, null),
                mealRecord(905L, null, null, "EXT-1", null, null, null, null, "CNY"),
                mealRecord(906L, null, null, " EXT-1 ", null, null, null, null, null),
                mealRecord(907L, null, null, null, null, null, null, null, null)));

        CanteenDailyStatisticsGenerateRequest request = generateRequest(1L, 3001L, STAT_DATE, null);
        request.setReason(" 日终汇总 ");
        CanteenDailyStatisticsVO vo = service.generate(request);

        verify(companyScopeResolver).assertWritable(2L, 1L);
        assertEquals("5001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("3001", vo.getCanteenId());
        assertEquals("2026-06-15", vo.getStatisticsDate());
        assertNull(vo.getMealPeriodId());
        assertEquals(2, vo.getEligibleCount());
        assertEquals(4, vo.getActualDinerCount());
        assertEquals("5.0000", vo.getMealQuantity());
        assertEquals("60.01", vo.getGrossAmount());
        assertEquals("7.00", vo.getSubsidyAmount());
        assertEquals("53.01", vo.getPayableAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        assertNotNull(vo.getGeneratedAt());
        assertNotNull(vo.getCreatedAt());

        ArgumentCaptor<CanteenDailyStatistics> insertCaptor =
                ArgumentCaptor.forClass(CanteenDailyStatistics.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        CanteenDailyStatistics saved = insertCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(3001L, saved.getCanteenId());
        assertEquals(STAT_DATE, saved.getStatisticsDate());
        assertNull(saved.getMealPeriodId());
        assertEquals(2, saved.getEligibleCount());
        assertEquals(4, saved.getActualDinerCount());
        assertEquals(0, new BigDecimal("5.0000").compareTo(saved.getMealQuantity()));
        assertEquals(4, saved.getMealQuantity().scale());
        assertEquals(0, new BigDecimal("60.01").compareTo(saved.getGrossAmount()));
        assertEquals(2, saved.getGrossAmount().scale());
        assertEquals(0, new BigDecimal("7.00").compareTo(saved.getSubsidyAmount()));
        assertEquals(2, saved.getSubsidyAmount().scale());
        assertEquals(0, new BigDecimal("53.01").compareTo(saved.getPayableAmount()));
        assertEquals(2, saved.getPayableAmount().scale());
        assertEquals("CNY", saved.getCurrencyCode());
        assertNotNull(saved.getGeneratedAt());
        assertNotNull(saved.getCreatedAt());
        verify(snapshotMapper, never()).update(isNull(), any());

        AbstractWrapper<?, ?, ?> eligibilityWrapper = captureList(eligibilityMapper);
        String eligibilitySql = eligibilityWrapper.getTargetSql();
        assertTrue(eligibilitySql.contains("company_id ="));
        assertTrue(eligibilitySql.contains("eligibility_status ="));
        assertTrue(eligibilitySql.contains("valid_from <="));
        assertTrue(eligibilitySql.contains("valid_to IS NULL"));
        assertTrue(eligibilitySql.contains("valid_to >="));
        assertTrue(eligibilitySql.contains("canteen_id IS NULL"));
        assertTrue(eligibilitySql.contains("canteen_id ="));
        assertFalse(eligibilitySql.contains("meal_period_id"));
        var eligibilityParams = eligibilityWrapper.getParamNameValuePairs().values();
        assertTrue(eligibilityParams.contains(1L));
        assertTrue(eligibilityParams.contains("ACTIVE"));
        assertTrue(eligibilityParams.contains(STAT_DATE));
        assertTrue(eligibilityParams.contains(3001L));

        AbstractWrapper<?, ?, ?> recordWrapper = captureList(mealRecordMapper);
        String recordSql = recordWrapper.getTargetSql();
        assertTrue(recordSql.contains("company_id ="));
        assertTrue(recordSql.contains("canteen_id ="));
        assertTrue(recordSql.contains("meal_at >="));
        assertTrue(recordSql.contains("meal_at <"));
        assertTrue(recordSql.contains("record_status NOT IN"));
        assertFalse(recordSql.contains("meal_period_id ="));
        var recordParams = recordWrapper.getParamNameValuePairs().values();
        assertTrue(recordParams.contains(1L));
        assertTrue(recordParams.contains(3001L));
        assertTrue(recordParams.contains(LocalDateTime.of(2026, 6, 15, 0, 0)));
        assertTrue(recordParams.contains(LocalDateTime.of(2026, 6, 16, 0, 0)));
        assertTrue(recordParams.contains("REVERSED"));
        assertTrue(recordParams.contains("VOID"));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        String lookupSql = lookupWrapper.getTargetSql();
        assertTrue(lookupSql.contains("company_id ="));
        assertTrue(lookupSql.contains("canteen_id ="));
        assertTrue(lookupSql.contains("statistics_date ="));
        assertTrue(lookupSql.contains("meal_period_id IS NULL"));
        assertFalse(lookupSql.contains("meal_period_id ="));
        var lookupParams = lookupWrapper.getParamNameValuePairs().values();
        assertTrue(lookupParams.contains(1L));
        assertTrue(lookupParams.contains(3001L));
        assertTrue(lookupParams.contains(STAT_DATE));

        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_DAILY_STATISTICS), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED),
                eq(CanteenFinanceConstants.ACTION_GENERATE), eq(operator), eq("日终汇总"));
    }

    @Test
    void generate_mealPeriod_filtersByMealPeriodAndValidatesOwnership() {
        when(eligibilityMapper.selectList(any())).thenReturn(List.of(eligibility(11L)));
        when(mealRecordMapper.selectList(any())).thenReturn(List.of(
                mealRecord(910L, 11L, null, null, "1.0000", "15.00", "3.00", "12.00", "CNY")));

        CanteenDailyStatisticsVO vo = service.generate(generateRequest(1L, 3001L, STAT_DATE, 4001L));

        assertEquals("4001", vo.getMealPeriodId());
        assertEquals(1, vo.getEligibleCount());
        assertEquals(1, vo.getActualDinerCount());
        assertEquals("1.0000", vo.getMealQuantity());
        assertEquals("15.00", vo.getGrossAmount());
        assertEquals("3.00", vo.getSubsidyAmount());
        assertEquals("12.00", vo.getPayableAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        verify(mealPeriodMapper).selectById(4001L);

        AbstractWrapper<?, ?, ?> eligibilityWrapper = captureList(eligibilityMapper);
        String eligibilitySql = eligibilityWrapper.getTargetSql();
        assertTrue(eligibilitySql.contains("meal_period_id IS NULL"));
        assertTrue(eligibilitySql.contains("meal_period_id ="));
        assertTrue(eligibilityWrapper.getParamNameValuePairs().values().contains(4001L));

        AbstractWrapper<?, ?, ?> recordWrapper = captureList(mealRecordMapper);
        String recordSql = recordWrapper.getTargetSql();
        assertTrue(recordSql.contains("meal_period_id ="));
        assertTrue(recordWrapper.getParamNameValuePairs().values().contains(4001L));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        String lookupSql = lookupWrapper.getTargetSql();
        assertTrue(lookupSql.contains("meal_period_id ="));
        assertFalse(lookupSql.contains("meal_period_id IS NULL"));
        assertTrue(lookupWrapper.getParamNameValuePairs().values().contains(4001L));

        ArgumentCaptor<CanteenDailyStatistics> insertCaptor =
                ArgumentCaptor.forClass(CanteenDailyStatistics.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        assertEquals(4001L, insertCaptor.getValue().getMealPeriodId());

        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
        when(mealPeriodMapper.selectById(4002L)).thenReturn(mealPeriod(4002L, 2L, 3001L));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
        when(mealPeriodMapper.selectById(4002L)).thenReturn(mealPeriod(4002L, 1L, 3002L));
        assertEquals("餐次不属于所选餐厅", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
    }

    @Test
    void generate_currenciesDinersAndEmptyRecords_boundaries() {
        when(eligibilityMapper.selectList(any())).thenReturn(null);
        when(mealRecordMapper.selectList(any())).thenReturn(List.of(
                mealRecord(911L, null, null, "X-1", "0.3333", "1.005", "0.005", "1.000", "cny"),
                mealRecord(912L, null, null, null, "0.6667", "2.005", "1.005", "1.000", "usd")));

        CanteenDailyStatisticsVO mixed = service.generate(generateRequest(1L, 3001L, STAT_DATE, null));

        assertEquals(0, mixed.getEligibleCount());
        assertEquals(2, mixed.getActualDinerCount());
        assertEquals("1.0000", mixed.getMealQuantity());
        assertEquals("3.01", mixed.getGrossAmount());
        assertEquals("1.01", mixed.getSubsidyAmount());
        assertEquals("2.00", mixed.getPayableAmount());
        assertNull(mixed.getCurrencyCode());

        clearInvocations(snapshotMapper, eligibilityMapper, mealRecordMapper, auditTrail);
        when(mealRecordMapper.selectList(any())).thenReturn(null);

        CanteenDailyStatisticsVO empty = service.generate(generateRequest(1L, 3001L, STAT_DATE, null));

        assertEquals(0, empty.getEligibleCount());
        assertEquals(0, empty.getActualDinerCount());
        assertEquals("0.0000", empty.getMealQuantity());
        assertEquals("0.00", empty.getGrossAmount());
        assertEquals("0.00", empty.getSubsidyAmount());
        assertEquals("0.00", empty.getPayableAmount());
        assertNull(empty.getCurrencyCode());

        ArgumentCaptor<CanteenDailyStatistics> insertCaptor =
                ArgumentCaptor.forClass(CanteenDailyStatistics.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        CanteenDailyStatistics saved = insertCaptor.getValue();
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getMealQuantity()));
        assertEquals(4, saved.getMealQuantity().scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getGrossAmount()));
        assertEquals(2, saved.getGrossAmount().scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getSubsidyAmount()));
        assertEquals(2, saved.getSubsidyAmount().scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getPayableAmount()));
        assertEquals(2, saved.getPayableAmount().scale());
    }

    @Test
    void generate_guardsRequestCompanyCanteenAndOwnership() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.generate(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(null, 3001L, STAT_DATE, null))).getMessage());
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, null, STAT_DATE, null))).getMessage());
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 0L, STAT_DATE, null))).getMessage());
        assertEquals("餐次ID格式不正确", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, 0L))).getMessage());
        assertEquals("原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.generate(withReason(generateRequest(1L, 3001L, STAT_DATE, null),
                        "x".repeat(1001)))).getMessage());

        when(canteenMapper.selectById(3002L)).thenReturn(null);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3002L, STAT_DATE, null))).getMessage());
        when(canteenMapper.selectById(3002L)).thenReturn(canteen(3002L, 2L));
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3002L, STAT_DATE, null))).getMessage());

        verify(eligibilityMapper, never()).selectList(any());
        verify(mealRecordMapper, never()).selectList(any());
        verify(snapshotMapper, never()).selectList(any());
        verify(snapshotMapper, never()).insert(any(CanteenDailyStatistics.class));
    }

    private static CanteenDailyStatisticsGenerateRequest withReason(
            CanteenDailyStatisticsGenerateRequest request, String reason) {
        request.setReason(reason);
        return request;
    }

    // ------------------------------------------------------------ NULL 安全 upsert

    @Test
    void generate_existingWholeDayRow_refreshesViaIsNullCasAndAuditsRefreshed() {
        when(eligibilityMapper.selectList(any())).thenReturn(List.of(eligibility(11L)));
        when(mealRecordMapper.selectList(any())).thenReturn(List.of(
                mealRecord(920L, 11L, null, null, "2.0000", "20.00", "4.00", "16.00", "CNY")));
        when(snapshotMapper.selectList(any())).thenReturn(List.of(existing(8001L, 1L, 3001L, STAT_DATE, null)));

        CanteenDailyStatisticsVO vo = service.generate(generateRequest(1L, 3001L, STAT_DATE, null));

        assertEquals("8001", vo.getId());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());
        assertEquals(1, vo.getEligibleCount());
        assertEquals(1, vo.getActualDinerCount());
        assertEquals("2.0000", vo.getMealQuantity());
        assertEquals("20.00", vo.getGrossAmount());
        assertEquals("4.00", vo.getSubsidyAmount());
        assertEquals("16.00", vo.getPayableAmount());
        assertEquals("CNY", vo.getCurrencyCode());
        verify(snapshotMapper, never()).insert(any(CanteenDailyStatistics.class));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        assertTrue(lookupWrapper.getTargetSql().contains("meal_period_id IS NULL"));

        AbstractWrapper<?, ?, ?> updateWrapper = captureUpdate(snapshotMapper);
        String updateSql = updateWrapper.getTargetSql();
        assertTrue(updateSql.contains("id ="));
        assertTrue(updateSql.contains("company_id ="));
        assertTrue(updateSql.contains("canteen_id ="));
        assertTrue(updateSql.contains("statistics_date ="));
        assertTrue(updateSql.contains("meal_period_id IS NULL"));
        assertFalse(updateSql.contains("meal_period_id ="));
        String sqlSet = updateWrapper.getSqlSet();
        assertTrue(sqlSet.contains("eligible_count"));
        assertTrue(sqlSet.contains("actual_diner_count"));
        assertTrue(sqlSet.contains("meal_quantity"));
        assertTrue(sqlSet.contains("gross_amount"));
        assertTrue(sqlSet.contains("subsidy_amount"));
        assertTrue(sqlSet.contains("payable_amount"));
        assertTrue(sqlSet.contains("currency_code"));
        assertTrue(sqlSet.contains("generated_at"));
        var params = updateWrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(8001L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(STAT_DATE));
        assertTrue(params.contains(1));
        assertTrue(params.contains(new BigDecimal("2.0000")));
        assertTrue(params.contains(new BigDecimal("20.00")));
        assertTrue(params.contains(new BigDecimal("4.00")));
        assertTrue(params.contains(new BigDecimal("16.00")));
        assertTrue(params.contains("CNY"));

        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_DAILY_STATISTICS), eq(8001L),
                eq(StatusLog.DIM_BUSINESS), eq(CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED),
                eq(CanteenFinanceConstants.SNAPSHOT_STATUS_REFRESHED),
                eq(CanteenFinanceConstants.ACTION_GENERATE), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON));
    }

    @Test
    void generate_existingMealPeriodRow_refreshesUsingMealPeriodEquality() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(8002L, 1L, 3001L, STAT_DATE, 4001L)));

        CanteenDailyStatisticsVO vo = service.generate(generateRequest(1L, 3001L, STAT_DATE, 4001L));

        assertEquals("8002", vo.getId());
        assertEquals("4001", vo.getMealPeriodId());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());
        verify(snapshotMapper, never()).insert(any(CanteenDailyStatistics.class));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        String lookupSql = lookupWrapper.getTargetSql();
        assertTrue(lookupSql.contains("meal_period_id ="));
        assertFalse(lookupSql.contains("meal_period_id IS NULL"));
        assertTrue(lookupWrapper.getParamNameValuePairs().values().contains(4001L));

        AbstractWrapper<?, ?, ?> updateWrapper = captureUpdate(snapshotMapper);
        String updateSql = updateWrapper.getTargetSql();
        assertTrue(updateSql.contains("meal_period_id ="));
        assertFalse(updateSql.contains("meal_period_id IS NULL"));
        var params = updateWrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(8002L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(STAT_DATE));
        assertTrue(params.contains(4001L));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_DAILY_STATISTICS), eq(8002L),
                eq(StatusLog.DIM_BUSINESS), eq(CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED),
                eq(CanteenFinanceConstants.SNAPSHOT_STATUS_REFRESHED),
                eq(CanteenFinanceConstants.ACTION_GENERATE), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON));
    }

    @Test
    void generate_refreshCasConflictAndDuplicateKeyInsert_throwBeforeAudit() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(8001L, 1L, 3001L, STAT_DATE, null)));
        when(snapshotMapper.update(isNull(), any())).thenReturn(0);

        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, null)));
        assertTrue(conflict.getMessage().contains("餐厅营业日统计快照已被他人修改或删除，请刷新后重试"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());

        clearInvocations(snapshotMapper, auditTrail);
        when(snapshotMapper.selectList(any())).thenReturn(null);
        when(snapshotMapper.insert(any(CanteenDailyStatistics.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_canteen_daily_statistics"));

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, 3001L, STAT_DATE, 4001L)));
        assertEquals("餐厅营业日统计快照已存在，请刷新后重试", duplicate.getMessage());
        verify(snapshotMapper, never()).update(any(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 批量生成

    @Test
    void generateAll_wholeDayBatch_generatesSummaryThenEachMealPeriod() {
        long[] sequence = {5000L};
        when(snapshotMapper.insert(any(CanteenDailyStatistics.class))).thenAnswer(invocation -> {
            CanteenDailyStatistics entity = invocation.getArgument(0);
            entity.setId(++sequence[0]);
            return 1;
        });
        when(canteenMapper.selectList(any())).thenReturn(List.of(canteen(3001L, 1L)));
        when(mealPeriodMapper.selectList(any())).thenReturn(List.of(
                mealPeriod(4001L, 1L, 3001L), mealPeriod(4002L, 1L, 3001L)));
        when(eligibilityMapper.selectList(any())).thenReturn(List.of(eligibility(11L)));
        when(mealRecordMapper.selectList(any())).thenReturn(List.of(
                mealRecord(930L, 11L, null, null, "1.5000", "15.00", "3.00", "12.00", "CNY")));

        List<CanteenDailyStatisticsVO> results = service.generateAll(
                generateRequest(1L, null, STAT_DATE, null));

        assertEquals(3, results.size());
        assertEquals("5001", results.get(0).getId());
        assertNull(results.get(0).getMealPeriodId());
        assertEquals("5002", results.get(1).getId());
        assertEquals("4001", results.get(1).getMealPeriodId());
        assertEquals("5003", results.get(2).getId());
        assertEquals("4002", results.get(2).getMealPeriodId());
        for (CanteenDailyStatisticsVO row : results) {
            assertEquals("2026-06-15", row.getStatisticsDate());
            assertEquals(1, row.getEligibleCount());
            assertEquals(1, row.getActualDinerCount());
            assertEquals("1.5000", row.getMealQuantity());
            assertEquals("15.00", row.getGrossAmount());
        }
        verify(companyScopeResolver).assertWritable(2L, 1L);

        AbstractWrapper<?, ?, ?> canteenWrapper = captureList(canteenMapper);
        assertTrue(canteenWrapper.getTargetSql().contains("company_id ="));
        assertTrue(canteenWrapper.getParamNameValuePairs().values().contains(1L));

        AbstractWrapper<?, ?, ?> periodWrapper = captureList(mealPeriodMapper);
        String periodSql = periodWrapper.getTargetSql();
        assertTrue(periodSql.contains("company_id ="));
        assertTrue(periodSql.contains("canteen_id ="));
        var periodParams = periodWrapper.getParamNameValuePairs().values();
        assertTrue(periodParams.contains(1L));
        assertTrue(periodParams.contains(3001L));

        verify(eligibilityMapper, times(3)).selectList(any());
        verify(mealRecordMapper, times(3)).selectList(any());
        verify(snapshotMapper, times(3)).selectList(any());
        verify(snapshotMapper, times(3)).insert(any(CanteenDailyStatistics.class));
        verify(snapshotMapper, never()).update(isNull(), any());
        verify(auditTrail, times(3)).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_DAILY_STATISTICS), any(),
                eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED),
                eq(CanteenFinanceConstants.ACTION_GENERATE), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON));
    }

    @Test
    void generateAll_specifiedCanteen_generatesSummaryAndPeriodsOrSinglePeriod() {
        when(mealPeriodMapper.selectList(any())).thenReturn(List.of(mealPeriod(4001L, 1L, 3001L)));
        when(snapshotMapper.insert(any(CanteenDailyStatistics.class))).thenAnswer(invocation -> {
            CanteenDailyStatistics entity = invocation.getArgument(0);
            entity.setId(entity.getMealPeriodId() == null ? 7001L : 7002L);
            return 1;
        });

        List<CanteenDailyStatisticsVO> wholeDay = service.generateAll(
                generateRequest(1L, 3001L, STAT_DATE, null));

        assertEquals(2, wholeDay.size());
        assertNull(wholeDay.get(0).getMealPeriodId());
        assertEquals("4001", wholeDay.get(1).getMealPeriodId());
        verify(canteenMapper).selectById(3001L);
        verify(canteenMapper, never()).selectList(any());
        verify(mealPeriodMapper).selectList(any());

        clearInvocations(snapshotMapper, canteenMapper, mealPeriodMapper, auditTrail);
        LocalDate before = LocalDate.now();
        List<CanteenDailyStatisticsVO> single = service.generateAll(
                generateRequest(1L, 3001L, null, 4001L));
        LocalDate after = LocalDate.now();

        assertEquals(1, single.size());
        assertEquals("4001", single.get(0).getMealPeriodId());
        LocalDate savedDate = LocalDate.parse(single.get(0).getStatisticsDate());
        assertTrue(savedDate.equals(before) || savedDate.equals(after), "缺省统计日期应取当天");
        verify(mealPeriodMapper).selectById(4001L);
        verify(mealPeriodMapper, never()).selectList(any());
        verify(snapshotMapper, times(1)).insert(any(CanteenDailyStatistics.class));
        verify(auditTrail).logStatus(eq(1L), eq(CanteenFinanceConstants.BIZ_DAILY_STATISTICS), eq(7002L),
                eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(CanteenFinanceConstants.SNAPSHOT_STATUS_GENERATED),
                eq(CanteenFinanceConstants.ACTION_GENERATE), eq(operator),
                eq(CanteenFinanceConstants.DEFAULT_STATISTICS_GENERATE_REASON));
    }

    @Test
    void generateAll_multiCanteenAndGuards() {
        when(canteenMapper.selectList(any())).thenReturn(List.of(canteen(3001L, 1L), canteen(3002L, 1L)));
        long[] sequence = {6000L};
        when(snapshotMapper.insert(any(CanteenDailyStatistics.class))).thenAnswer(invocation -> {
            CanteenDailyStatistics entity = invocation.getArgument(0);
            entity.setId(++sequence[0]);
            return 1;
        });

        List<CanteenDailyStatisticsVO> multi = service.generateAll(
                generateRequest(1L, null, STAT_DATE, null));
        assertEquals(2, multi.size());
        assertNull(multi.get(0).getMealPeriodId());
        assertEquals("3001", multi.get(0).getCanteenId());
        assertNull(multi.get(1).getMealPeriodId());
        assertEquals("3002", multi.get(1).getCanteenId());
        verify(mealPeriodMapper, times(2)).selectList(any());

        clearInvocations(snapshotMapper, canteenMapper, mealPeriodMapper);
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.generateAll(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(null, 3001L, STAT_DATE, 4001L))).getMessage());
        assertEquals("批量生成统计快照指定餐次时必须指定餐厅", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, null, STAT_DATE, 4001L))).getMessage());
        assertEquals("餐厅ID格式不正确", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 0L, STAT_DATE, null))).getMessage());
        assertEquals("餐次ID格式不正确", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 3001L, STAT_DATE, 0L))).getMessage());
        assertEquals("原因超长，最多 1000 字符", assertThrows(ServiceException.class,
                () -> service.generateAll(withReason(generateRequest(1L, 3001L, STAT_DATE, null),
                        "x".repeat(1001)))).getMessage());

        when(canteenMapper.selectById(3003L)).thenReturn(null);
        assertEquals("餐厅不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 3003L, STAT_DATE, null))).getMessage());
        when(mealPeriodMapper.selectById(4002L)).thenReturn(null);
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
        when(mealPeriodMapper.selectById(4002L)).thenReturn(mealPeriod(4002L, 2L, 3001L));
        assertEquals("餐次不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
        when(mealPeriodMapper.selectById(4002L)).thenReturn(mealPeriod(4002L, 1L, 3002L));
        assertEquals("餐次不属于所选餐厅", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(1L, 3001L, STAT_DATE, 4002L))).getMessage());
        verify(snapshotMapper, never()).insert(any(CanteenDailyStatistics.class));
    }

    @Test
    void generateAll_emptyCanteenList_returnsEmptyWithoutInserts() {
        when(canteenMapper.selectList(any())).thenReturn(null);

        List<CanteenDailyStatisticsVO> results = service.generateAll(
                generateRequest(1L, null, STAT_DATE, null));

        assertTrue(results.isEmpty());
        verify(canteenMapper).selectList(any());
        verify(mealPeriodMapper, never()).selectList(any());
        verify(eligibilityMapper, never()).selectList(any());
        verify(mealRecordMapper, never()).selectList(any());
        verify(snapshotMapper, never()).insert(any(CanteenDailyStatistics.class));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 分页与详情

    @Test
    void page_enforcesCompanyAndFormatsVo() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(new CanteenDailyStatisticsQuery())).getMessage());

        CanteenDailyStatisticsQuery badCanteen = new CanteenDailyStatisticsQuery();
        badCanteen.setCompanyId(1L);
        badCanteen.setCanteenId(0L);
        assertEquals("餐厅ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badCanteen)).getMessage());

        CanteenDailyStatisticsQuery badPeriod = new CanteenDailyStatisticsQuery();
        badPeriod.setCompanyId(1L);
        badPeriod.setMealPeriodId(0L);
        assertEquals("餐次ID格式不正确", assertThrows(ServiceException.class,
                () -> service.page(badPeriod)).getMessage());

        CanteenDailyStatisticsQuery query = new CanteenDailyStatisticsQuery();
        query.setCompanyId(1L);
        query.setCanteenId(3001L);
        query.setStatisticsDate(STAT_DATE);
        query.setMealPeriodId(4001L);
        CanteenDailyStatistics row = existing(8002L, 1L, 3001L, STAT_DATE, 4001L);
        row.setGeneratedAt(LocalDateTime.of(2026, 6, 15, 23, 30));
        Page<CanteenDailyStatistics> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(snapshotMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        CanteenDailyStatisticsVO vo = result.getRecords().get(0);
        assertEquals("8002", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("3001", vo.getCanteenId());
        assertEquals("2026-06-15", vo.getStatisticsDate());
        assertEquals("4001", vo.getMealPeriodId());
        assertEquals(99, vo.getEligibleCount());
        assertEquals(88, vo.getActualDinerCount());
        assertEquals("99.0000", vo.getMealQuantity());
        assertEquals("99.00", vo.getGrossAmount());
        assertEquals("9.00", vo.getSubsidyAmount());
        assertEquals("90.00", vo.getPayableAmount());
        assertEquals("USD", vo.getCurrencyCode());
        assertEquals("2026-06-15 23:30:00", vo.getGeneratedAt());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());

        ArgumentCaptor<Wrapper<CanteenDailyStatistics>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(snapshotMapper).selectPage(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("canteen_id ="));
        assertTrue(sql.contains("statistics_date ="));
        assertTrue(sql.contains("meal_period_id ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(3001L));
        assertTrue(params.contains(STAT_DATE));
        assertTrue(params.contains(4001L));

        when(snapshotMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());
    }

    @Test
    void detailAndDetailByDimension_enforceCompanyIsolationAndNullSafeLookup() {
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 8001L)).getMessage());
        assertEquals("统计快照ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        when(snapshotMapper.selectById(8001L)).thenReturn(null);
        assertEquals("餐厅营业日统计快照不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 8001L)).getMessage());
        when(snapshotMapper.selectById(8001L))
                .thenReturn(existing(8001L, 2L, 3001L, STAT_DATE, null));
        assertEquals("餐厅营业日统计快照不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 8001L)).getMessage());
        when(snapshotMapper.selectById(8001L))
                .thenReturn(existing(8001L, 1L, 3001L, STAT_DATE, null));
        CanteenDailyStatisticsVO detail = service.detail(1L, 8001L);
        assertEquals("8001", detail.getId());
        assertEquals("2026-06-15", detail.getStatisticsDate());
        assertNull(detail.getMealPeriodId());

        clearInvocations(snapshotMapper);
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detailByDimension(null, 3001L, STAT_DATE, null)).getMessage());
        assertEquals("统计日期不能为空", assertThrows(ServiceException.class,
                () -> service.detailByDimension(1L, 3001L, null, null)).getMessage());
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.detailByDimension(1L, null, STAT_DATE, null)).getMessage());
        assertEquals("餐厅ID不能为空", assertThrows(ServiceException.class,
                () -> service.detailByDimension(1L, 0L, STAT_DATE, null)).getMessage());
        assertEquals("餐次ID格式不正确", assertThrows(ServiceException.class,
                () -> service.detailByDimension(1L, 3001L, STAT_DATE, 0L)).getMessage());

        when(snapshotMapper.selectList(any())).thenReturn(List.of());
        assertNull(service.detailByDimension(1L, 3001L, STAT_DATE, null));

        clearInvocations(snapshotMapper);
        when(snapshotMapper.selectList(any())).thenReturn(List.of(
                existing(8003L, 1L, 3001L, STAT_DATE, null),
                existing(8001L, 1L, 3001L, STAT_DATE, null)));
        CanteenDailyStatisticsVO summary = service.detailByDimension(1L, 3001L, STAT_DATE, null);
        assertEquals("8003", summary.getId());
        AbstractWrapper<?, ?, ?> summaryWrapper = captureList(snapshotMapper);
        String summarySql = summaryWrapper.getTargetSql();
        assertTrue(summarySql.contains("company_id ="));
        assertTrue(summarySql.contains("canteen_id ="));
        assertTrue(summarySql.contains("statistics_date ="));
        assertTrue(summarySql.contains("meal_period_id IS NULL"));
        assertFalse(summarySql.contains("meal_period_id ="));
        var summaryParams = summaryWrapper.getParamNameValuePairs().values();
        assertTrue(summaryParams.contains(1L));
        assertTrue(summaryParams.contains(3001L));
        assertTrue(summaryParams.contains(STAT_DATE));

        clearInvocations(snapshotMapper);
        when(snapshotMapper.selectList(any())).thenReturn(List.of(
                existing(8002L, 1L, 3001L, STAT_DATE, 4001L)));
        CanteenDailyStatisticsVO period = service.detailByDimension(1L, 3001L, STAT_DATE, 4001L);
        assertEquals("8002", period.getId());
        assertEquals("4001", period.getMealPeriodId());
        AbstractWrapper<?, ?, ?> periodWrapper = captureList(snapshotMapper);
        assertTrue(periodWrapper.getTargetSql().contains("meal_period_id ="));
        assertFalse(periodWrapper.getTargetSql().contains("meal_period_id IS NULL"));
        assertTrue(periodWrapper.getParamNameValuePairs().values().contains(4001L));
    }
}
