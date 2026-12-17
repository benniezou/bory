package com.bory.gad.dorm.daily;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.dorm.base.constants.DormBaseConstants;
import com.bory.gad.dorm.base.domain.DormBed;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.mapper.DormBedMapper;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.base.mapper.DormRoomMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormStatisticsSnapshot;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotGenerateRequest;
import com.bory.gad.dorm.daily.dto.DormStatisticsSnapshotQuery;
import com.bory.gad.dorm.daily.mapper.DormExceptionMapper;
import com.bory.gad.dorm.daily.mapper.DormStatisticsSnapshotMapper;
import com.bory.gad.dorm.daily.service.impl.DormStatisticsSnapshotServiceImpl;
import com.bory.gad.dorm.daily.service.impl.DormStatisticsSnapshotTxService;
import com.bory.gad.dorm.daily.vo.DormStatisticsSnapshotVO;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.mapper.DormBillMapper;
import com.bory.gad.dorm.residence.constants.DormResidenceConstants;
import com.bory.gad.dorm.residence.domain.DormAllocation;
import com.bory.gad.dorm.residence.mapper.DormAllocationMapper;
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
 * 宿舍统计快照守卫：只读复用 6A–6D 实体/映射汇总口径（房间含全部状态、床位按状态分类且 SUSPENDED 仅计入总数、
 * CHECKED_IN 分配去重员工、入住率 4 位 HALF_UP 且床位为 0 取 0.0000、当月非 VOID 账单金额与欠费合计、
 * 当日 [00:00,次日 00:00) 异常数）、楼栋归属校验、按 (company_id,snapshot_date,building_id) 的 NULL 安全
 * 先查后写 upsert（汇总行 building_id IS NULL 刷新而非新增）、CAS 冲突、批量生成与公司隔离。
 */
class DormStatisticsSnapshotGuardTest extends DormDailyGuardTestBase {

    private static final LocalDate SNAPSHOT_DATE = LocalDate.of(2026, 6, 15);

    private DormStatisticsSnapshotMapper snapshotMapper;

    private DormBuildingMapper buildingMapper;

    private DormRoomMapper roomMapper;

    private DormBedMapper bedMapper;

    private DormAllocationMapper allocationMapper;

    private DormBillMapper billMapper;

    private DormExceptionMapper exceptionMapper;

    private AuditTrail auditTrail;

    private CompanyScopeResolver companyScopeResolver;

    private DormStatisticsSnapshotServiceImpl service;

    @BeforeEach
    void setUp() {
        snapshotMapper = mock(DormStatisticsSnapshotMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        roomMapper = mock(DormRoomMapper.class);
        bedMapper = mock(DormBedMapper.class);
        allocationMapper = mock(DormAllocationMapper.class);
        billMapper = mock(DormBillMapper.class);
        exceptionMapper = mock(DormExceptionMapper.class);
        auditTrail = mock(AuditTrail.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormStatisticsSnapshotTxService realTx = new DormStatisticsSnapshotTxService(snapshotMapper, auditTrail);
        service = new DormStatisticsSnapshotServiceImpl(realTx, snapshotMapper, buildingMapper, roomMapper,
                bedMapper, allocationMapper, billMapper, exceptionMapper, companyScopeResolver);

        when(roomMapper.selectCount(any())).thenReturn(5L);
        when(bedMapper.selectList(any())).thenReturn(List.of(
                bed(DormBaseConstants.BED_STATUS_OCCUPIED),
                bed(DormBaseConstants.BED_STATUS_OCCUPIED),
                bed(DormBaseConstants.BED_STATUS_RESERVED),
                bed(DormBaseConstants.BED_STATUS_AVAILABLE),
                bed(DormBaseConstants.BED_STATUS_AVAILABLE),
                bed(DormBaseConstants.BED_STATUS_MAINTENANCE),
                bed(DormBaseConstants.BED_STATUS_SUSPENDED)));
        when(allocationMapper.selectList(any())).thenReturn(List.of(
                allocation(11L), allocation(11L), allocation(12L), allocation(null)));
        when(billMapper.selectList(any())).thenReturn(List.of(
                bill("100.00", "40.00"), bill("50.50", null)));
        when(exceptionMapper.selectCount(any())).thenReturn(3L);
        when(snapshotMapper.selectList(any())).thenReturn(List.of());
        when(snapshotMapper.insert(any(DormStatisticsSnapshot.class))).thenAnswer(invocation -> {
            DormStatisticsSnapshot entity = invocation.getArgument(0);
            entity.setId(5001L);
            return 1;
        });
        when(snapshotMapper.update(isNull(), any())).thenReturn(1);
        when(buildingMapper.selectById(7L)).thenReturn(building(7L, 1L));
        when(buildingMapper.selectList(any())).thenReturn(List.of(building(10L, 1L), building(11L, 1L)));
    }

    // ------------------------------------------------------------ 夹具

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormBed bed(String status) {
        DormBed bed = new DormBed();
        bed.setStatus(status);
        return bed;
    }

    private static DormAllocation allocation(Long employeeId) {
        DormAllocation allocation = new DormAllocation();
        allocation.setEmployeeId(employeeId);
        allocation.setStatus(DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN);
        return allocation;
    }

    private static DormBill bill(String totalAmount, String outstandingAmount) {
        DormBill bill = new DormBill();
        bill.setTotalAmount(totalAmount == null ? null : new BigDecimal(totalAmount));
        bill.setOutstandingAmount(outstandingAmount == null ? null : new BigDecimal(outstandingAmount));
        return bill;
    }

    private static DormStatisticsSnapshotGenerateRequest generateRequest(Long companyId, LocalDate date,
                                                                         Long buildingId) {
        DormStatisticsSnapshotGenerateRequest request = new DormStatisticsSnapshotGenerateRequest();
        request.setCompanyId(companyId);
        request.setSnapshotDate(date);
        request.setBuildingId(buildingId);
        return request;
    }

    private static DormStatisticsSnapshot existing(long id, long companyId, LocalDate date, Long buildingId) {
        DormStatisticsSnapshot snapshot = new DormStatisticsSnapshot();
        snapshot.setId(id);
        snapshot.setCompanyId(companyId);
        snapshot.setSnapshotDate(date);
        snapshot.setBuildingId(buildingId);
        snapshot.setRoomTotal(99);
        snapshot.setBedTotal(99);
        snapshot.setBedOccupied(99);
        snapshot.setBedReserved(0);
        snapshot.setBedAvailable(0);
        snapshot.setBedMaintenance(0);
        snapshot.setEmployeeCount(0);
        snapshot.setOccupancyRate(new BigDecimal("0.5000"));
        snapshot.setMonthlyFeeAmount(new BigDecimal("1.00"));
        snapshot.setOutstandingAmount(new BigDecimal("1.00"));
        snapshot.setExceptionCount(0);
        snapshot.setGeneratedAt(LocalDateTime.of(2026, 6, 14, 23, 0));
        snapshot.setCreatedAt(LocalDateTime.of(2026, 6, 14, 1, 0));
        return snapshot;
    }

    @SuppressWarnings("unchecked")
    private static <T> AbstractWrapper<?, ?, ?> captureCount(BaseMapper<T> mapper) {
        ArgumentCaptor<Wrapper<T>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectCount(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    @SuppressWarnings("unchecked")
    private static <T> AbstractWrapper<?, ?, ?> captureList(BaseMapper<T> mapper) {
        ArgumentCaptor<Wrapper<T>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    @SuppressWarnings("unchecked")
    private static <T> AbstractWrapper<?, ?, ?> captureUpdate(BaseMapper<T> mapper) {
        ArgumentCaptor<Wrapper<T>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    // ------------------------------------------------------------ 汇总口径

    @Test
    void generate_summary_computesAllCalibersAndUpsertsWithNullSafeLookup() {
        DormStatisticsSnapshotGenerateRequest request = generateRequest(1L, SNAPSHOT_DATE, null);
        request.setReason("日终快照");

        DormStatisticsSnapshotVO vo = service.generate(request);

        verify(companyScopeResolver).assertWritable(2L, 1L);
        assertNotNull(vo);
        assertEquals("5001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2026-06-15", vo.getSnapshotDate());
        assertNull(vo.getBuildingId());
        assertEquals(5, vo.getRoomTotal());
        assertEquals(7, vo.getBedTotal());
        assertEquals(2, vo.getBedOccupied());
        assertEquals(1, vo.getBedReserved());
        assertEquals(2, vo.getBedAvailable());
        assertEquals(1, vo.getBedMaintenance());
        assertEquals(2, vo.getEmployeeCount());
        assertEquals("0.2857", vo.getOccupancyRate());
        assertEquals("150.50", vo.getMonthlyFeeAmount());
        assertEquals("40.00", vo.getOutstandingAmount());
        assertEquals(3, vo.getExceptionCount());
        assertNotNull(vo.getGeneratedAt());
        assertNotNull(vo.getCreatedAt());

        ArgumentCaptor<DormStatisticsSnapshot> insertCaptor = ArgumentCaptor.forClass(DormStatisticsSnapshot.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        DormStatisticsSnapshot saved = insertCaptor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(SNAPSHOT_DATE, saved.getSnapshotDate());
        assertNull(saved.getBuildingId());
        assertEquals(5, saved.getRoomTotal());
        assertEquals(7, saved.getBedTotal());
        assertEquals(2, saved.getBedOccupied());
        assertEquals(1, saved.getBedReserved());
        assertEquals(2, saved.getBedAvailable());
        assertEquals(1, saved.getBedMaintenance());
        assertEquals(2, saved.getEmployeeCount());
        assertEquals(0, new BigDecimal("0.2857").compareTo(saved.getOccupancyRate()));
        assertEquals(4, saved.getOccupancyRate().scale());
        assertEquals(0, new BigDecimal("150.50").compareTo(saved.getMonthlyFeeAmount()));
        assertEquals(2, saved.getMonthlyFeeAmount().scale());
        assertEquals(0, new BigDecimal("40.00").compareTo(saved.getOutstandingAmount()));
        assertEquals(2, saved.getOutstandingAmount().scale());
        assertEquals(3, saved.getExceptionCount());
        assertNotNull(saved.getGeneratedAt());
        assertNotNull(saved.getCreatedAt());
        verify(snapshotMapper, never()).update(isNull(), any());

        AbstractWrapper<?, ?, ?> roomWrapper = captureCount(roomMapper);
        assertTrue(roomWrapper.getTargetSql().contains("company_id ="));
        assertFalse(roomWrapper.getTargetSql().contains("building_id"));
        assertTrue(roomWrapper.getParamNameValuePairs().values().contains(1L));

        AbstractWrapper<?, ?, ?> bedWrapper = captureList(bedMapper);
        assertTrue(bedWrapper.getTargetSql().contains("company_id ="));
        assertFalse(bedWrapper.getTargetSql().contains("building_id"));
        assertTrue(bedWrapper.getParamNameValuePairs().values().contains(1L));

        AbstractWrapper<?, ?, ?> allocationWrapper = captureList(allocationMapper);
        String allocationSql = allocationWrapper.getTargetSql();
        assertTrue(allocationSql.contains("company_id ="));
        assertTrue(allocationSql.contains("status ="));
        assertFalse(allocationSql.contains("building_id"));
        var allocationParams = allocationWrapper.getParamNameValuePairs().values();
        assertTrue(allocationParams.contains(1L));
        assertTrue(allocationParams.contains(DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN));

        AbstractWrapper<?, ?, ?> billWrapper = captureList(billMapper);
        String billSql = billWrapper.getTargetSql();
        assertTrue(billSql.contains("company_id ="));
        assertTrue(billSql.contains("billing_period ="));
        assertTrue(billSql.contains("bill_status"));
        assertTrue(billSql.contains("<>"));
        assertFalse(billSql.contains("building_id"));
        var billParams = billWrapper.getParamNameValuePairs().values();
        assertTrue(billParams.contains(1L));
        assertTrue(billParams.contains("2026-06"));
        assertTrue(billParams.contains("VOID"));

        AbstractWrapper<?, ?, ?> exceptionWrapper = captureCount(exceptionMapper);
        String exceptionSql = exceptionWrapper.getTargetSql();
        assertTrue(exceptionSql.contains("company_id ="));
        assertTrue(exceptionSql.contains("occurred_at >="));
        assertTrue(exceptionSql.contains("occurred_at <"));
        assertFalse(exceptionSql.contains("building_id"));
        var exceptionParams = exceptionWrapper.getParamNameValuePairs().values();
        assertTrue(exceptionParams.contains(1L));
        assertTrue(exceptionParams.contains(LocalDateTime.of(2026, 6, 15, 0, 0)));
        assertTrue(exceptionParams.contains(LocalDateTime.of(2026, 6, 16, 0, 0)));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        String lookupSql = lookupWrapper.getTargetSql();
        assertTrue(lookupSql.contains("company_id ="));
        assertTrue(lookupSql.contains("snapshot_date ="));
        assertTrue(lookupSql.contains("building_id IS NULL"), "汇总行存在性查询必须使用 building_id IS NULL");
        assertFalse(lookupSql.contains("building_id ="));
        var lookupParams = lookupWrapper.getParamNameValuePairs().values();
        assertTrue(lookupParams.contains(1L));
        assertTrue(lookupParams.contains(SNAPSHOT_DATE));

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), isNull(),
                eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator), eq("日终快照"));
    }

    @Test
    void generate_buildingScope_filtersEveryStatQueryByBuildingAndValidatesOwnership() {
        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, 7L));

        verify(buildingMapper).selectById(7L);
        assertEquals("7", vo.getBuildingId());
        assertEquals("2026-06-15", vo.getSnapshotDate());

        for (AbstractWrapper<?, ?, ?> wrapper : List.of(
                captureCount(roomMapper),
                captureList(bedMapper),
                captureList(allocationMapper),
                captureList(billMapper),
                captureCount(exceptionMapper))) {
            String sql = wrapper.getTargetSql();
            assertTrue(sql.contains("company_id ="));
            assertTrue(sql.contains("building_id ="), "楼栋维度统计必须按 building_id 过滤");
            assertTrue(wrapper.getParamNameValuePairs().values().contains(7L));
        }
        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        assertTrue(lookupWrapper.getTargetSql().contains("building_id ="));
        assertFalse(lookupWrapper.getTargetSql().contains("building_id IS NULL"));
        assertTrue(lookupWrapper.getParamNameValuePairs().values().contains(7L));

        ArgumentCaptor<DormStatisticsSnapshot> insertCaptor = ArgumentCaptor.forClass(DormStatisticsSnapshot.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        assertEquals(7L, insertCaptor.getValue().getBuildingId());
    }

    @Test
    void generate_defaultsSnapshotDateToTodayWhenAbsent() {
        LocalDate before = LocalDate.now();
        service.generate(generateRequest(1L, null, null));
        LocalDate after = LocalDate.now();

        ArgumentCaptor<DormStatisticsSnapshot> insertCaptor = ArgumentCaptor.forClass(DormStatisticsSnapshot.class);
        verify(snapshotMapper).insert(insertCaptor.capture());
        LocalDate savedDate = insertCaptor.getValue().getSnapshotDate();
        assertTrue(savedDate.equals(before) || savedDate.equals(after), "缺省快照日期应取当天");
        AbstractWrapper<?, ?, ?> billWrapper = captureList(billMapper);
        assertTrue(billWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(value -> value instanceof String && ((String) value).matches("\\d{4}-\\d{2}")));
    }

    @Test
    void generate_rejectsForeignBuildingAndInvalidRequests() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.generate(null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(null, SNAPSHOT_DATE, null))).getMessage());

        DormStatisticsSnapshotGenerateRequest zeroBuilding = generateRequest(1L, SNAPSHOT_DATE, 0L);
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.generate(zeroBuilding)).getMessage());

        when(buildingMapper.selectById(8L)).thenReturn(null);
        DormStatisticsSnapshotGenerateRequest missing = generateRequest(1L, SNAPSHOT_DATE, 8L);
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(missing)).getMessage());

        when(buildingMapper.selectById(8L)).thenReturn(building(8L, 2L));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.generate(missing)).getMessage());

        verify(roomMapper, never()).selectCount(any());
        verify(snapshotMapper, never()).insert(any(DormStatisticsSnapshot.class));
        verify(snapshotMapper, never()).selectList(any());
    }

    // ------------------------------------------------------------ 边界与归一

    @Test
    void generate_zeroBedsEmptyBillsAndNullCounts_areNormalizedToZero() {
        when(roomMapper.selectCount(any())).thenReturn(null);
        when(bedMapper.selectList(any())).thenReturn(List.of());
        when(allocationMapper.selectList(any())).thenReturn(null);
        when(billMapper.selectList(any())).thenReturn(List.of(
                bill("-10.00", "-5.00"), bill(null, null)));
        when(exceptionMapper.selectCount(any())).thenReturn(null);

        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals(0, vo.getRoomTotal());
        assertEquals(0, vo.getBedTotal());
        assertEquals(0, vo.getBedOccupied());
        assertEquals(0, vo.getEmployeeCount());
        assertEquals("0.0000", vo.getOccupancyRate());
        assertEquals("0.00", vo.getMonthlyFeeAmount());
        assertEquals("0.00", vo.getOutstandingAmount());
        assertEquals(0, vo.getExceptionCount());

        ArgumentCaptor<DormStatisticsSnapshot> captor = ArgumentCaptor.forClass(DormStatisticsSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        DormStatisticsSnapshot saved = captor.getValue();
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getOccupancyRate()));
        assertEquals(4, saved.getOccupancyRate().scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getMonthlyFeeAmount()));
        assertEquals(2, saved.getMonthlyFeeAmount().scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(saved.getOutstandingAmount()));
        assertEquals(2, saved.getOutstandingAmount().scale());
    }

    @Test
    void generate_occupancyRateRoundsHalfUpAndMoneyKeepsTwoDecimals() {
        when(bedMapper.selectList(any())).thenReturn(List.of(
                bed("OCCUPIED"), bed("OCCUPIED"), bed("AVAILABLE")));
        when(billMapper.selectList(any())).thenReturn(List.of(bill("10.005", "0.004")));

        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals(3, vo.getBedTotal());
        assertEquals("0.6667", vo.getOccupancyRate());
        assertEquals("10.01", vo.getMonthlyFeeAmount());
        assertEquals("0.00", vo.getOutstandingAmount());
    }

    @Test
    void generate_singleBedOccupied_hasNoRoundingBias() {
        when(bedMapper.selectList(any())).thenReturn(List.of(
                bed("OCCUPIED"), bed("AVAILABLE"), bed("AVAILABLE"), bed("AVAILABLE")));
        when(billMapper.selectList(any())).thenReturn(List.of());

        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals("0.2500", vo.getOccupancyRate());
        assertEquals("0.00", vo.getMonthlyFeeAmount());
        assertEquals("0.00", vo.getOutstandingAmount());
    }

    // ------------------------------------------------------------ NULL 安全 upsert

    @Test
    void generate_existingSummaryRow_refreshesViaCasWithIsNullAndAuditsRefreshed() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(6001L, 1L, SNAPSHOT_DATE, null)));

        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals("6001", vo.getId());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());
        assertEquals(5, vo.getRoomTotal());
        assertEquals(7, vo.getBedTotal());
        assertEquals("0.2857", vo.getOccupancyRate());
        assertEquals("150.50", vo.getMonthlyFeeAmount());
        assertEquals("40.00", vo.getOutstandingAmount());

        verify(snapshotMapper, never()).insert(any(DormStatisticsSnapshot.class));
        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        assertTrue(lookupWrapper.getTargetSql().contains("building_id IS NULL"));

        AbstractWrapper<?, ?, ?> updateWrapper = captureUpdate(snapshotMapper);
        String updateSql = updateWrapper.getTargetSql();
        assertTrue(updateSql.contains("id ="));
        assertTrue(updateSql.contains("company_id ="));
        assertTrue(updateSql.contains("snapshot_date ="));
        assertTrue(updateSql.contains("building_id IS NULL"), "刷新汇总行必须按 building_id IS NULL 定位");
        assertFalse(updateSql.contains("building_id ="));
        var params = updateWrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(6001L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(SNAPSHOT_DATE));
        assertTrue(params.contains(5));
        assertTrue(params.contains(7));
        assertTrue(params.contains(new BigDecimal("0.2857")));
        assertTrue(params.contains(new BigDecimal("150.50")));
        assertTrue(params.contains(new BigDecimal("40.00")));
        assertTrue(params.contains(3));

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(6001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.SNAPSHOT_STATUS_REFRESHED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
    }

    @Test
    void generate_existingBuildingRow_refreshesUsingBuildingEquality() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(6002L, 1L, SNAPSHOT_DATE, 7L)));

        DormStatisticsSnapshotVO vo = service.generate(generateRequest(1L, SNAPSHOT_DATE, 7L));

        assertEquals("6002", vo.getId());
        assertEquals("7", vo.getBuildingId());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());
        verify(snapshotMapper, never()).insert(any(DormStatisticsSnapshot.class));

        AbstractWrapper<?, ?, ?> lookupWrapper = captureList(snapshotMapper);
        String lookupSql = lookupWrapper.getTargetSql();
        assertTrue(lookupSql.contains("building_id ="));
        assertFalse(lookupSql.contains("building_id IS NULL"));
        assertTrue(lookupWrapper.getParamNameValuePairs().values().contains(7L));

        AbstractWrapper<?, ?, ?> updateWrapper = captureUpdate(snapshotMapper);
        String updateSql = updateWrapper.getTargetSql();
        assertTrue(updateSql.contains("building_id ="));
        assertFalse(updateSql.contains("building_id IS NULL"));
        var params = updateWrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(6002L));
        assertTrue(params.contains(7L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(6002L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.SNAPSHOT_STATUS_REFRESHED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
    }

    @Test
    void generate_refreshCasConflict_throwsBeforeAudit() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(6001L, 1L, SNAPSHOT_DATE, null)));
        when(snapshotMapper.update(isNull(), any())).thenReturn(0);

        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, SNAPSHOT_DATE, null)));
        assertTrue(conflict.getMessage().contains("宿舍统计快照已被他人修改或删除，请刷新后重试"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    @Test
    void generate_insertDuplicateKey_wrapsFailureAndNullLookupTreatedAsAbsent() {
        when(snapshotMapper.selectList(any())).thenReturn(null);
        when(snapshotMapper.insert(any(DormStatisticsSnapshot.class)))
                .thenThrow(new DuplicateKeyException("uk_gad_dormitory_statistics"));

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.generate(generateRequest(1L, SNAPSHOT_DATE, 7L)));
        assertEquals("统计快照已存在，请刷新后重试", duplicate.getMessage());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 批量生成

    @Test
    void generateAll_generatesSummaryThenEveryCompanyBuilding() {
        long[] sequence = {5000L};
        when(snapshotMapper.insert(any(DormStatisticsSnapshot.class))).thenAnswer(invocation -> {
            DormStatisticsSnapshot entity = invocation.getArgument(0);
            entity.setId(++sequence[0]);
            return 1;
        });

        List<DormStatisticsSnapshotVO> results = service.generateAll(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals(3, results.size());
        assertEquals("5001", results.get(0).getId());
        assertNull(results.get(0).getBuildingId());
        assertEquals("5002", results.get(1).getId());
        assertEquals("10", results.get(1).getBuildingId());
        assertEquals("5003", results.get(2).getId());
        assertEquals("11", results.get(2).getBuildingId());
        for (DormStatisticsSnapshotVO row : results) {
            assertEquals("2026-06-15", row.getSnapshotDate());
            assertEquals(5, row.getRoomTotal());
            assertEquals("0.2857", row.getOccupancyRate());
            assertEquals("150.50", row.getMonthlyFeeAmount());
        }

        verify(companyScopeResolver).assertWritable(2L, 1L);
        AbstractWrapper<?, ?, ?> buildingWrapper = captureList(buildingMapper);
        assertTrue(buildingWrapper.getTargetSql().contains("company_id ="));
        assertTrue(buildingWrapper.getParamNameValuePairs().values().contains(1L));

        verify(roomMapper, times(3)).selectCount(any());
        verify(bedMapper, times(3)).selectList(any());
        verify(allocationMapper, times(3)).selectList(any());
        verify(billMapper, times(3)).selectList(any());
        verify(exceptionMapper, times(3)).selectCount(any());
        verify(snapshotMapper, times(3)).selectList(any());
        verify(snapshotMapper, times(3)).insert(any(DormStatisticsSnapshot.class));
        verify(snapshotMapper, never()).update(isNull(), any());
        verify(auditTrail, times(3)).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), any(),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(5001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(5002L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_STATISTICS), eq(5003L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.SNAPSHOT_STATUS_GENERATED),
                eq(DormDailyConstants.ACTION_GENERATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_SNAPSHOT_GENERATE_REASON));
    }

    @Test
    void generateAll_rejectsSpecifiedBuildingAndInvalidCompany() {
        assertEquals("请求体不能为空", assertThrows(ServiceException.class,
                () -> service.generateAll(null)).getMessage());

        DormStatisticsSnapshotGenerateRequest withBuilding = generateRequest(1L, SNAPSHOT_DATE, 7L);
        assertEquals("批量生成统计快照不接受指定楼栋，请使用单条生成接口", assertThrows(ServiceException.class,
                () -> service.generateAll(withBuilding)).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.generateAll(generateRequest(null, SNAPSHOT_DATE, null))).getMessage());

        verify(buildingMapper, never()).selectById(any());
        verify(buildingMapper, never()).selectList(any());
        verify(roomMapper, never()).selectCount(any());
        verify(snapshotMapper, never()).insert(any(DormStatisticsSnapshot.class));
    }

    @Test
    void generateAll_nullBuildingList_emitsSummaryOnly() {
        when(buildingMapper.selectList(any())).thenReturn(null);

        List<DormStatisticsSnapshotVO> results = service.generateAll(generateRequest(1L, SNAPSHOT_DATE, null));

        assertEquals(1, results.size());
        assertNull(results.get(0).getBuildingId());
        verify(snapshotMapper, times(1)).insert(any(DormStatisticsSnapshot.class));
    }

    // ------------------------------------------------------------ 按日期查询

    @Test
    void byDate_isNullSafeAndPicksLatestRow() {
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(6003L, 1L, SNAPSHOT_DATE, null),
                        existing(6001L, 1L, SNAPSHOT_DATE, null)));

        DormStatisticsSnapshotVO summary = service.byDate(1L, SNAPSHOT_DATE, null);

        assertEquals("6003", summary.getId());
        assertNull(summary.getBuildingId());
        assertEquals("2026-06-15", summary.getSnapshotDate());
        AbstractWrapper<?, ?, ?> summaryWrapper = captureList(snapshotMapper);
        String summarySql = summaryWrapper.getTargetSql();
        assertTrue(summarySql.contains("company_id ="));
        assertTrue(summarySql.contains("snapshot_date ="));
        assertTrue(summarySql.contains("building_id IS NULL"));
        assertFalse(summarySql.contains("building_id ="));
        var summaryParams = summaryWrapper.getParamNameValuePairs().values();
        assertTrue(summaryParams.contains(1L));
        assertTrue(summaryParams.contains(SNAPSHOT_DATE));

        clearInvocations(snapshotMapper);
        when(snapshotMapper.selectList(any()))
                .thenReturn(List.of(existing(6002L, 1L, SNAPSHOT_DATE, 7L)));
        DormStatisticsSnapshotVO building = service.byDate(1L, SNAPSHOT_DATE, 7L);

        assertEquals("6002", building.getId());
        assertEquals("7", building.getBuildingId());
        AbstractWrapper<?, ?, ?> buildingWrapper = captureList(snapshotMapper);
        assertTrue(buildingWrapper.getTargetSql().contains("building_id ="));
        assertFalse(buildingWrapper.getTargetSql().contains("building_id IS NULL"));
        assertTrue(buildingWrapper.getParamNameValuePairs().values().contains(7L));

        clearInvocations(snapshotMapper);
        when(snapshotMapper.selectList(any())).thenReturn(List.of());
        assertNull(service.byDate(1L, SNAPSHOT_DATE, null));

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.byDate(null, SNAPSHOT_DATE, null)).getMessage());
        assertEquals("快照日期不能为空", assertThrows(ServiceException.class,
                () -> service.byDate(1L, null, null)).getMessage());
        assertEquals("楼栋ID格式不正确", assertThrows(ServiceException.class,
                () -> service.byDate(1L, SNAPSHOT_DATE, 0L)).getMessage());
    }

    // ------------------------------------------------------------ 分页与详情

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void pageAndDetail_enforceCompanyIsolationValidationAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormStatisticsSnapshotQuery missingCompany = new DormStatisticsSnapshotQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());

        DormStatisticsSnapshotQuery query = new DormStatisticsSnapshotQuery();
        query.setCompanyId(1L);
        query.setSnapshotDate(SNAPSHOT_DATE);
        query.setBuildingId(7L);

        DormStatisticsSnapshot row = existing(6002L, 1L, SNAPSHOT_DATE, 7L);
        row.setGeneratedAt(LocalDateTime.of(2026, 6, 15, 23, 30));
        Page<DormStatisticsSnapshot> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(snapshotMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormStatisticsSnapshotVO vo = result.getRecords().get(0);
        assertEquals("6002", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("2026-06-15", vo.getSnapshotDate());
        assertEquals("7", vo.getBuildingId());
        assertEquals(99, vo.getRoomTotal());
        assertEquals(99, vo.getBedTotal());
        assertEquals(99, vo.getBedOccupied());
        assertEquals(0, vo.getBedReserved());
        assertEquals(0, vo.getBedAvailable());
        assertEquals(0, vo.getBedMaintenance());
        assertEquals(0, vo.getEmployeeCount());
        assertEquals("0.5000", vo.getOccupancyRate());
        assertEquals("1.00", vo.getMonthlyFeeAmount());
        assertEquals("1.00", vo.getOutstandingAmount());
        assertEquals(0, vo.getExceptionCount());
        assertEquals("2026-06-15 23:30:00", vo.getGeneratedAt());
        assertEquals("2026-06-14 01:00:00", vo.getCreatedAt());

        ArgumentCaptor<Wrapper<DormStatisticsSnapshot>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(snapshotMapper).selectPage(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("snapshot_date ="));
        assertTrue(sql.contains("building_id ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(SNAPSHOT_DATE));
        assertTrue(params.contains(7L));

        when(snapshotMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("统计快照ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 6002L)).getMessage());
        when(snapshotMapper.selectById(6002L)).thenReturn(existing(6002L, 2L, SNAPSHOT_DATE, 7L));
        assertEquals("宿舍统计快照不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6002L)).getMessage());
        when(snapshotMapper.selectById(6002L)).thenReturn(null);
        assertEquals("宿舍统计快照不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 6002L)).getMessage());
        when(snapshotMapper.selectById(6002L)).thenReturn(row);
        DormStatisticsSnapshotVO detail = service.detail(1L, 6002L);
        assertEquals("6002", detail.getId());
        assertEquals("2026-06-15", detail.getSnapshotDate());
        assertEquals("0.5000", detail.getOccupancyRate());
        assertEquals("2026-06-15 23:30:00", detail.getGeneratedAt());
    }
}
