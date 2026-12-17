package com.bory.gad.dorm.daily;

import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.dorm.base.domain.DormBuilding;
import com.bory.gad.dorm.base.mapper.DormBuildingMapper;
import com.bory.gad.dorm.daily.constants.DormDailyConstants;
import com.bory.gad.dorm.daily.domain.DormCommonAreaUsage;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageActionRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageCompleteRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageQuery;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageStartRequest;
import com.bory.gad.dorm.daily.dto.DormCommonAreaUsageUpsertRequest;
import com.bory.gad.dorm.daily.mapper.DormCommonAreaUsageMapper;
import com.bory.gad.dorm.daily.service.impl.DormCommonAreaUsageServiceImpl;
import com.bory.gad.dorm.daily.service.impl.DormCommonAreaUsageTxService;
import com.bory.gad.dorm.daily.vo.DormCommonAreaUsageVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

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
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 宿舍公共区域使用守卫：发号 GAD_DORM_COMMON_AREA 拒绝手工编号、楼栋归属校验、计划时段必填且 start&lt;end、
 * 同公司同 location 且状态 SUBMITTED/CONFIRMED/IN_USE 的时段重叠判定（planned_start&lt;新结束 且 planned_end&gt;新开始，
 * 编辑/确认排除自身）、状态机 SUBMITTED→CONFIRMED（确认人≠申请人）→IN_USE→COMPLETED 与拒绝/取消
 * （IN_USE 不可取消）、仅 SUBMITTED 可编辑、完成时间不早于开始时间、公司隔离、CAS 与审计（GAD_DORM_COMMON_AREA）。
 */
class DormCommonAreaUsageGuardTest extends DormDailyGuardTestBase {

    private DormCommonAreaUsageMapper usageMapper;

    private DormBuildingMapper buildingMapper;

    private AuditTrail auditTrail;

    private IdempotencyGuard idempotencyGuard;

    private BusinessNumberGenerator numberGenerator;

    private CompanyScopeResolver companyScopeResolver;

    private DormCommonAreaUsageServiceImpl service;

    @BeforeEach
    void setUp() {
        usageMapper = mock(DormCommonAreaUsageMapper.class);
        buildingMapper = mock(DormBuildingMapper.class);
        auditTrail = mock(AuditTrail.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        numberGenerator = mock(BusinessNumberGenerator.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        DormCommonAreaUsageTxService realTx = new DormCommonAreaUsageTxService(usageMapper, auditTrail,
                idempotencyGuard, numberGenerator);
        service = new DormCommonAreaUsageServiceImpl(realTx, usageMapper, buildingMapper,
                idempotencyGuard, companyScopeResolver);

        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.requireKey("k2")).thenReturn("k2");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(numberGenerator.next(eq(DormDailyConstants.NUMBER_COMMON_AREA), isNull()))
                .thenReturn("GAD-DCA000001");
        when(usageMapper.insert(any(DormCommonAreaUsage.class))).thenAnswer(invocation -> {
            DormCommonAreaUsage entity = invocation.getArgument(0);
            entity.setId(2001L);
            return 1;
        });
        when(usageMapper.update(isNull(), any())).thenReturn(1);
        when(usageMapper.selectCount(any())).thenReturn(0L);
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
    }

    // ------------------------------------------------------------ 夹具

    private static DormBuilding building(long id, long companyId) {
        DormBuilding building = new DormBuilding();
        building.setId(id);
        building.setCompanyId(companyId);
        return building;
    }

    private static DormCommonAreaUsage usage(long id, long companyId, String status) {
        DormCommonAreaUsage usage = new DormCommonAreaUsage();
        usage.setId(id);
        usage.setCompanyId(companyId);
        usage.setUsageNo("GAD-DCA000001");
        usage.setBuildingId(10L);
        usage.setLocationId(30L);
        usage.setAreaName("活动室");
        usage.setApplicantEmployeeId(5001L);
        usage.setPlannedStartAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        usage.setPlannedEndAt(LocalDateTime.of(2026, 6, 1, 11, 0));
        usage.setUsagePurpose("部门活动");
        usage.setStatus(status);
        usage.setRemark("备注");
        usage.setCreatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        usage.setUpdatedAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        return usage;
    }

    private static DormCommonAreaUsageUpsertRequest createRequest(Long companyId) {
        DormCommonAreaUsageUpsertRequest request = new DormCommonAreaUsageUpsertRequest();
        request.setCompanyId(companyId);
        request.setBuildingId(10L);
        request.setLocationId(30L);
        request.setAreaName("活动室");
        request.setApplicantEmployeeId(5001L);
        request.setPlannedStartAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setPlannedEndAt(LocalDateTime.of(2026, 6, 1, 11, 0));
        request.setUsagePurpose("部门活动");
        request.setRemark("备注");
        return request;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static AbstractWrapper<?, ?, ?> captureUpdateWrapper(DormCommonAreaUsageMapper mapper) {
        ArgumentCaptor<Wrapper<DormCommonAreaUsage>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        wrapper.getTargetSql();
        return wrapper;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private AbstractWrapper<?, ?, ?> captureConflictWrapper() {
        ArgumentCaptor<Wrapper<DormCommonAreaUsage>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(usageMapper).selectCount(captor.capture());
        return (AbstractWrapper<?, ?, ?>) captor.getValue();
    }

    // ------------------------------------------------------------ 新建

    @Test
    void create_success_validatesBuildingChecksOverlapThenAudits() {
        String id = service.create(createRequest(1L), "k");

        assertEquals("2001", id);
        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(numberGenerator).next(DormDailyConstants.NUMBER_COMMON_AREA, null);
        verify(buildingMapper).selectById(10L);

        ArgumentCaptor<DormCommonAreaUsage> captor = ArgumentCaptor.forClass(DormCommonAreaUsage.class);
        verify(usageMapper).insert(captor.capture());
        DormCommonAreaUsage saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals("GAD-DCA000001", saved.getUsageNo());
        assertEquals(10L, saved.getBuildingId());
        assertEquals(30L, saved.getLocationId());
        assertEquals("活动室", saved.getAreaName());
        assertEquals(5001L, saved.getApplicantEmployeeId());
        assertEquals(LocalDateTime.of(2026, 6, 1, 9, 0), saved.getPlannedStartAt());
        assertEquals(LocalDateTime.of(2026, 6, 1, 11, 0), saved.getPlannedEndAt());
        assertEquals("部门活动", saved.getUsagePurpose());
        assertEquals(DormDailyConstants.AREA_STATUS_SUBMITTED, saved.getStatus());
        assertNull(saved.getConfirmedBy());
        assertNull(saved.getConfirmedAt());
        assertNull(saved.getActualStartAt());
        assertNull(saved.getActualEndAt());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), isNull(), eq(DormDailyConstants.AREA_STATUS_SUBMITTED),
                eq(DormDailyConstants.ACTION_CREATE), eq(operator),
                eq(DormDailyConstants.DEFAULT_AREA_CREATE_REASON));
        ArgumentCaptor<String> fingerprintCaptor = ArgumentCaptor.forClass(String.class);
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"),
                fingerprintCaptor.capture(), eq(2001L), eq(1L), eq(2L));
        assertNotNull(fingerprintCaptor.getValue());

        AbstractWrapper<?, ?, ?> wrapper = captureConflictWrapper();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("location_id ="));
        assertTrue(sql.contains("status IN"));
        assertTrue(sql.contains("planned_start_at <"));
        assertTrue(sql.contains("planned_end_at >"));
        assertTrue(!sql.contains("<>"), "新建时不应排除任何记录");
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(30L));
        assertTrue(params.contains(LocalDateTime.of(2026, 6, 1, 11, 0)));
        assertTrue(params.contains(LocalDateTime.of(2026, 6, 1, 9, 0)));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_CONFIRMED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_IN_USE));
    }

    @Test
    void create_rejectsManualNumberInvalidFieldsAndBadTimeRange() {
        DormCommonAreaUsageUpsertRequest manual = createRequest(1L);
        manual.setUsageNo("GAD-DCA999999");
        assertEquals("公共区域使用编号由系统生成，不允许手工指定", assertThrows(ServiceException.class,
                () -> service.create(manual, "k")).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.create(createRequest(null), "k")).getMessage());

        DormCommonAreaUsageUpsertRequest missingBuilding = createRequest(1L);
        missingBuilding.setBuildingId(null);
        assertEquals("楼栋ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingBuilding, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest missingLocation = createRequest(1L);
        missingLocation.setLocationId(0L);
        assertEquals("公共区域位置ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingLocation, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest blankArea = createRequest(1L);
        blankArea.setAreaName("  ");
        assertEquals("公共区域名称不能为空", assertThrows(ServiceException.class,
                () -> service.create(blankArea, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest missingApplicant = createRequest(1L);
        missingApplicant.setApplicantEmployeeId(null);
        assertEquals("申请人员工ID不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingApplicant, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest missingStart = createRequest(1L);
        missingStart.setPlannedStartAt(null);
        assertEquals("计划开始时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingStart, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest missingEnd = createRequest(1L);
        missingEnd.setPlannedEndAt(null);
        assertEquals("计划结束时间不能为空", assertThrows(ServiceException.class,
                () -> service.create(missingEnd, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest sameTime = createRequest(1L);
        sameTime.setPlannedEndAt(sameTime.getPlannedStartAt());
        assertEquals("计划开始时间必须早于计划结束时间", assertThrows(ServiceException.class,
                () -> service.create(sameTime, "k")).getMessage());

        DormCommonAreaUsageUpsertRequest reversed = createRequest(1L);
        reversed.setPlannedEndAt(LocalDateTime.of(2026, 6, 1, 8, 0));
        assertEquals("计划开始时间必须早于计划结束时间", assertThrows(ServiceException.class,
                () -> service.create(reversed, "k")).getMessage());

        verify(usageMapper, never()).insert(any(DormCommonAreaUsage.class));
        verify(usageMapper, never()).selectCount(any());
        verify(numberGenerator, never()).next(anyString(), any());
    }

    @Test
    void create_rejectsForeignBuildingAndOverlappingSlot() {
        when(buildingMapper.selectById(10L)).thenReturn(null);
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(usageMapper.selectCount(any())).thenReturn(1L);
        assertEquals("该公共区域在所选时段已被占用", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        when(usageMapper.selectCount(any())).thenReturn(3L);
        assertEquals("该公共区域在所选时段已被占用", assertThrows(ServiceException.class,
                () -> service.create(createRequest(1L), "k")).getMessage());

        verify(usageMapper, never()).insert(any(DormCommonAreaUsage.class));
    }

    @Test
    void create_replaysIdempotentResultWithoutWriting() {
        when(idempotencyGuard.findReplayResult(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString()))
                .thenReturn(2888L);

        assertEquals("2888", service.create(createRequest(1L), "k"));
        verify(usageMapper, never()).insert(any(DormCommonAreaUsage.class));
        verify(usageMapper, never()).selectCount(any());
        verify(numberGenerator, never()).next(anyString(), any());
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
    }

    // ------------------------------------------------------------ 编辑

    @Test
    void update_onlySubmittedRevalidatesAndExcludesSelfFromConflict() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        DormCommonAreaUsageUpsertRequest request = createRequest(1L);
        request.setAreaName("新活动室");

        service.update(2001L, request, "k");

        verify(companyScopeResolver).assertWritable(2L, 1L);
        AbstractWrapper<?, ?, ?> conflict = captureConflictWrapper();
        String conflictSql = conflict.getTargetSql();
        assertTrue(conflictSql.contains("id <>"), "编辑时冲突查询必须排除自身");
        assertTrue(conflictSql.contains("status IN"));
        var conflictParams = conflict.getParamNameValuePairs().values();
        assertTrue(conflictParams.contains(2001L));
        assertTrue(conflictParams.contains(1L));
        assertTrue(conflictParams.contains(30L));
        assertTrue(conflictParams.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));
        assertTrue(conflictParams.contains(DormDailyConstants.AREA_STATUS_CONFIRMED));
        assertTrue(conflictParams.contains(DormDailyConstants.AREA_STATUS_IN_USE));

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains("新活动室"));
        assertTrue(params.contains("部门活动"));
        assertTrue(params.contains(2001L));
        assertTrue(params.contains(1L));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));

        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_SUBMITTED),
                eq(DormDailyConstants.AREA_STATUS_SUBMITTED), eq(DormDailyConstants.ACTION_UPDATE),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_UPDATE_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void update_rejectsNonSubmittedConflictForeignBuildingAndCompany() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        assertEquals("仅已提交(SUBMITTED)状态的公共区域使用记录可修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "IN_USE"));
        assertEquals("仅已提交(SUBMITTED)状态的公共区域使用记录可修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "COMPLETED"));
        assertEquals("仅已提交(SUBMITTED)状态的公共区域使用记录可修改", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 2L));
        assertEquals("楼栋不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(buildingMapper.selectById(10L)).thenReturn(building(10L, 1L));
        when(usageMapper.selectCount(any())).thenReturn(1L);
        assertEquals("该公共区域在所选时段已被占用", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 2L, "SUBMITTED"));
        assertEquals("公共区域使用记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(null);
        assertEquals("公共区域使用记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k")).getMessage());

        verify(usageMapper, never()).update(isNull(), any());
    }

    @Test
    void update_replayAndCasConflict() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(2001L);
        service.update(2001L, createRequest(1L), "k");
        verify(usageMapper, never()).selectById(any());
        verify(usageMapper, never()).update(isNull(), any());

        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        when(usageMapper.update(isNull(), any())).thenReturn(0);
        clearInvocations(auditTrail, idempotencyGuard);
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.update(2001L, createRequest(1L), "k2"));
        assertTrue(conflict.getMessage().contains("公共区域使用记录已被他人修改或删除，请刷新后重试"));
        verify(auditTrail, never()).logStatus(any(), anyString(), any(), anyString(), any(), any(),
                anyString(), any(), anyString());
        verify(idempotencyGuard, never()).record(anyString(), anyString(), anyString(), any(), any(), any());
    }

    // ------------------------------------------------------------ 确认

    @Test
    void confirm_rechecksConflictExcludingSelfAndAudits() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        DormCommonAreaUsageActionRequest request = new DormCommonAreaUsageActionRequest();
        request.setReason("同意使用");

        service.confirm(1L, 2001L, request, "k");

        AbstractWrapper<?, ?, ?> conflict = captureConflictWrapper();
        assertTrue(conflict.getTargetSql().contains("id <>"));
        assertTrue(conflict.getParamNameValuePairs().values().contains(2001L));

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("id ="));
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("status ="));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_CONFIRMED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));
        assertTrue(params.contains(2L));
        assertTrue(params.contains(2001L));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_SUBMITTED),
                eq(DormDailyConstants.AREA_STATUS_CONFIRMED), eq(DormDailyConstants.ACTION_CONFIRM),
                eq(operator), eq("同意使用"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));
    }

    @Test
    void confirm_enforcesApplicantSeparationStateAndConflict() {
        DormCommonAreaUsage applicantSelf = usage(2001L, 1L, "SUBMITTED");
        applicantSelf.setApplicantEmployeeId(2L);
        when(usageMapper.selectById(2001L)).thenReturn(applicantSelf);
        assertEquals("确认人不得为申请人", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        assertEquals("公共区域使用记录已确认，不允许重复确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "IN_USE"));
        assertEquals("仅已提交(SUBMITTED)状态的公共区域使用记录可确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "COMPLETED"));
        assertEquals("仅已提交(SUBMITTED)状态的公共区域使用记录可确认", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        when(usageMapper.selectCount(any())).thenReturn(1L);
        assertEquals("该公共区域在所选时段已被占用", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 2L, "SUBMITTED"));
        assertEquals("公共区域使用记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, null, "k")).getMessage());

        DormCommonAreaUsageActionRequest mismatch = new DormCommonAreaUsageActionRequest();
        mismatch.setCompanyId(2L);
        assertEquals("请求体公司ID与路径公司ID不一致", assertThrows(ServiceException.class,
                () -> service.confirm(1L, 2001L, mismatch, "k")).getMessage());

        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.confirm(null, 2001L, null, "k")).getMessage());
        assertEquals("公共区域使用记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.confirm(1L, null, null, "k")).getMessage());

        verify(usageMapper, never()).update(isNull(), any());
    }

    // ------------------------------------------------------------ 拒绝 / 取消

    @Test
    void reject_allowsSubmittedAndConfirmedOnly() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        DormCommonAreaUsageActionRequest request = new DormCommonAreaUsageActionRequest();
        request.setReason("时段冲突");
        service.reject(1L, 2001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_REJECTED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));
        assertTrue(wrapper.getTargetSql().contains("status ="));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_SUBMITTED),
                eq(DormDailyConstants.AREA_STATUS_REJECTED), eq(DormDailyConstants.ACTION_REJECT),
                eq(operator), eq("时段冲突"));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(usageMapper, auditTrail);
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        service.reject(1L, 2001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_CONFIRMED),
                eq(DormDailyConstants.AREA_STATUS_REJECTED), eq(DormDailyConstants.ACTION_REJECT),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_REJECT_REASON));

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "REJECTED"));
        assertEquals("公共区域使用记录已拒绝，不允许重复拒绝", assertThrows(ServiceException.class,
                () -> service.reject(1L, 2001L, null, "k2")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "IN_USE"));
        assertEquals("当前状态不允许拒绝公共区域使用记录", assertThrows(ServiceException.class,
                () -> service.reject(1L, 2001L, null, "k2")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "COMPLETED"));
        assertEquals("当前状态不允许拒绝公共区域使用记录", assertThrows(ServiceException.class,
                () -> service.reject(1L, 2001L, null, "k2")).getMessage());
    }

    @Test
    void cancel_blocksInUseAndTerminalStates() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        service.cancel(1L, 2001L, null, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_CANCELLED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_SUBMITTED));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_SUBMITTED),
                eq(DormDailyConstants.AREA_STATUS_CANCELLED), eq(DormDailyConstants.ACTION_CANCEL),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_CANCEL_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(usageMapper, auditTrail);
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        service.cancel(1L, 2001L, null, "k2");
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_CONFIRMED),
                eq(DormDailyConstants.AREA_STATUS_CANCELLED), eq(DormDailyConstants.ACTION_CANCEL),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_CANCEL_REASON));

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "IN_USE"));
        assertEquals("使用中(IN_USE)的公共区域使用记录不允许取消", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, null, "k2")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CANCELLED"));
        assertEquals("公共区域使用记录已取消，不允许重复取消", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, null, "k2")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "COMPLETED"));
        assertEquals("当前状态不允许取消公共区域使用记录", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, null, "k2")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "REJECTED"));
        assertEquals("当前状态不允许取消公共区域使用记录", assertThrows(ServiceException.class,
                () -> service.cancel(1L, 2001L, null, "k2")).getMessage());
    }

    // ------------------------------------------------------------ 开始 / 完成

    @Test
    void start_requiresConfirmedAndUsesProvidedOrDefaultTime() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        assertEquals("仅已确认(CONFIRMED)状态的公共区域使用记录可开始使用", assertThrows(ServiceException.class,
                () -> service.start(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "IN_USE"));
        assertEquals("公共区域使用记录已开始使用，不允许重复开始", assertThrows(ServiceException.class,
                () -> service.start(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        LocalDateTime startAt = LocalDateTime.of(2026, 6, 1, 9, 5);
        DormCommonAreaUsageStartRequest request = new DormCommonAreaUsageStartRequest();
        request.setActualStartAt(startAt);
        service.start(1L, 2001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_IN_USE));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_CONFIRMED));
        assertTrue(params.contains(startAt));
        assertTrue(wrapper.getTargetSql().contains("status ="));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_CONFIRMED),
                eq(DormDailyConstants.AREA_STATUS_IN_USE), eq(DormDailyConstants.ACTION_START),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_START_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(usageMapper, auditTrail);
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        service.start(1L, 2001L, null, "k2");
        AbstractWrapper<?, ?, ?> defaultWrapper = captureUpdateWrapper(usageMapper);
        assertTrue(defaultWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_CONFIRMED),
                eq(DormDailyConstants.AREA_STATUS_IN_USE), eq(DormDailyConstants.ACTION_START),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_START_REASON));
    }

    @Test
    void complete_requiresInUseAndRejectsEndBeforeStart() {
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "CONFIRMED"));
        assertEquals("仅使用中(IN_USE)状态的公共区域使用记录可完成使用", assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, null, "k")).getMessage());

        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "COMPLETED"));
        assertEquals("公共区域使用记录已完成，不允许重复完成", assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, null, "k")).getMessage());

        DormCommonAreaUsage inUse = usage(2001L, 1L, "IN_USE");
        inUse.setActualStartAt(LocalDateTime.of(2026, 6, 1, 9, 0));
        when(usageMapper.selectById(2001L)).thenReturn(inUse);
        DormCommonAreaUsageCompleteRequest early = new DormCommonAreaUsageCompleteRequest();
        early.setActualEndAt(LocalDateTime.of(2026, 6, 1, 8, 59));
        assertEquals("实际结束时间不得早于实际开始时间", assertThrows(ServiceException.class,
                () -> service.complete(1L, 2001L, early, "k")).getMessage());

        LocalDateTime endAt = LocalDateTime.of(2026, 6, 1, 10, 30);
        DormCommonAreaUsageCompleteRequest request = new DormCommonAreaUsageCompleteRequest();
        request.setActualEndAt(endAt);
        service.complete(1L, 2001L, request, "k");

        AbstractWrapper<?, ?, ?> wrapper = captureUpdateWrapper(usageMapper);
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_COMPLETED));
        assertTrue(params.contains(DormDailyConstants.AREA_STATUS_IN_USE));
        assertTrue(params.contains(endAt));
        assertTrue(wrapper.getTargetSql().contains("status ="));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_IN_USE),
                eq(DormDailyConstants.AREA_STATUS_COMPLETED), eq(DormDailyConstants.ACTION_COMPLETE),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_COMPLETE_REASON));
        verify(idempotencyGuard).record(eq(DormDailyConstants.BIZ_COMMON_AREA), eq("k"), anyString(),
                eq(2001L), eq(1L), eq(2L));

        clearInvocations(usageMapper, auditTrail);
        DormCommonAreaUsage inUseEarlier = usage(2001L, 1L, "IN_USE");
        inUseEarlier.setActualStartAt(LocalDateTime.now().minusMinutes(10));
        when(usageMapper.selectById(2001L)).thenReturn(inUseEarlier);
        service.complete(1L, 2001L, null, "k2");
        AbstractWrapper<?, ?, ?> defaultWrapper = captureUpdateWrapper(usageMapper);
        assertTrue(defaultWrapper.getParamNameValuePairs().values().stream()
                .anyMatch(value -> value instanceof LocalDateTime));
        verify(auditTrail).logStatus(eq(1L), eq(DormDailyConstants.BIZ_COMMON_AREA), eq(2001L),
                eq(StatusLog.DIM_BUSINESS), eq(DormDailyConstants.AREA_STATUS_IN_USE),
                eq(DormDailyConstants.AREA_STATUS_COMPLETED), eq(DormDailyConstants.ACTION_COMPLETE),
                eq(operator), eq(DormDailyConstants.DEFAULT_AREA_COMPLETE_REASON));
    }

    @Test
    void complete_atExactlyStartTime_isAllowed() {
        DormCommonAreaUsage inUse = usage(2001L, 1L, "IN_USE");
        LocalDateTime startAt = LocalDateTime.of(2026, 6, 1, 9, 0);
        inUse.setActualStartAt(startAt);
        when(usageMapper.selectById(2001L)).thenReturn(inUse);
        DormCommonAreaUsageCompleteRequest request = new DormCommonAreaUsageCompleteRequest();
        request.setActualEndAt(startAt);

        service.complete(1L, 2001L, request, "k");

        verify(usageMapper).update(isNull(), any());
    }

    // ------------------------------------------------------------ 查询与详情

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void pageAndDetail_enforceCompanyIsolationValidationAndFormatVO() {
        assertEquals("查询条件不能为空", assertThrows(ServiceException.class,
                () -> service.page(null)).getMessage());
        DormCommonAreaUsageQuery missingCompany = new DormCommonAreaUsageQuery();
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.page(missingCompany)).getMessage());
        DormCommonAreaUsageQuery badStatus = new DormCommonAreaUsageQuery();
        badStatus.setCompanyId(1L);
        badStatus.setStatus("x");
        assertEquals("公共区域使用状态不正确：X", assertThrows(ServiceException.class,
                () -> service.page(badStatus)).getMessage());

        DormCommonAreaUsageQuery query = new DormCommonAreaUsageQuery();
        query.setCompanyId(1L);
        query.setBuildingId(10L);
        query.setLocationId(30L);
        query.setApplicantEmployeeId(5001L);
        query.setStatus("confirmed");
        query.setKeyword(" 活动 ");
        query.setPlannedStartFrom(LocalDateTime.of(2026, 6, 1, 0, 0));
        query.setPlannedStartTo(LocalDateTime.of(2026, 6, 2, 0, 0));
        query.setPlannedEndFrom(LocalDateTime.of(2026, 6, 1, 0, 0));
        query.setPlannedEndTo(LocalDateTime.of(2026, 6, 2, 0, 0));

        DormCommonAreaUsage row = usage(2001L, 1L, "CONFIRMED");
        row.setConfirmedBy(2L);
        row.setConfirmedAt(LocalDateTime.of(2026, 6, 1, 8, 30));
        row.setActualStartAt(LocalDateTime.of(2026, 6, 1, 9, 5));
        row.setActualEndAt(LocalDateTime.of(2026, 6, 1, 10, 50));
        Page<DormCommonAreaUsage> page = new Page<>(1, 10, 1);
        page.setRecords(List.of(row));
        when(usageMapper.selectPage(any(), any())).thenReturn(page);

        var result = service.page(query);
        assertEquals(1, result.getRecords().size());
        DormCommonAreaUsageVO vo = result.getRecords().get(0);
        assertEquals("2001", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("GAD-DCA000001", vo.getUsageNo());
        assertEquals("10", vo.getBuildingId());
        assertEquals("30", vo.getLocationId());
        assertEquals("活动室", vo.getAreaName());
        assertEquals("5001", vo.getApplicantEmployeeId());
        assertEquals("2026-06-01 09:00:00", vo.getPlannedStartAt());
        assertEquals("2026-06-01 11:00:00", vo.getPlannedEndAt());
        assertEquals("2026-06-01 09:05:00", vo.getActualStartAt());
        assertEquals("2026-06-01 10:50:00", vo.getActualEndAt());
        assertEquals("部门活动", vo.getUsagePurpose());
        assertEquals("CONFIRMED", vo.getStatus());
        assertEquals("2", vo.getConfirmedBy());
        assertEquals("2026-06-01 08:30:00", vo.getConfirmedAt());
        assertEquals("备注", vo.getRemark());
        assertEquals("2026-06-01 08:00:00", vo.getCreatedAt());

        ArgumentCaptor<Wrapper<DormCommonAreaUsage>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(usageMapper).selectPage(any(), captor.capture());
        AbstractWrapper<?, ?, ?> wrapper = (AbstractWrapper<?, ?, ?>) captor.getValue();
        String sql = wrapper.getTargetSql();
        assertTrue(sql.contains("company_id ="));
        assertTrue(sql.contains("building_id ="));
        assertTrue(sql.contains("location_id ="));
        assertTrue(sql.contains("applicant_employee_id ="));
        assertTrue(sql.contains("status ="));
        assertTrue(sql.contains("planned_start_at >="));
        assertTrue(sql.contains("planned_start_at <="));
        assertTrue(sql.contains("planned_end_at >="));
        assertTrue(sql.contains("planned_end_at <="));
        assertTrue(sql.contains("LIKE"));
        var params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(1L));
        assertTrue(params.contains(10L));
        assertTrue(params.contains(30L));
        assertTrue(params.contains(5001L));
        assertTrue(params.contains("CONFIRMED"));
        assertTrue(params.stream().anyMatch(value -> value instanceof String && ((String) value).contains("活动")));

        when(usageMapper.selectPage(any(), any())).thenReturn(null);
        var empty = service.page(query);
        assertTrue(empty.getRecords().isEmpty());
        assertEquals(0L, empty.getTotal());

        assertEquals("公共区域使用记录ID不能为空", assertThrows(ServiceException.class,
                () -> service.detail(1L, null)).getMessage());
        assertEquals("缺少公司ID", assertThrows(ServiceException.class,
                () -> service.detail(null, 2001L)).getMessage());
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 2L, "SUBMITTED"));
        assertEquals("公共区域使用记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 2001L)).getMessage());
        when(usageMapper.selectById(2001L)).thenReturn(null);
        assertEquals("公共区域使用记录不存在或无权访问", assertThrows(ServiceException.class,
                () -> service.detail(1L, 2001L)).getMessage());
        when(usageMapper.selectById(2001L)).thenReturn(usage(2001L, 1L, "SUBMITTED"));
        DormCommonAreaUsageVO detail = service.detail(1L, 2001L);
        assertEquals("2001", detail.getId());
        assertEquals("SUBMITTED", detail.getStatus());
        assertEquals("2026-06-01 09:00:00", detail.getPlannedStartAt());
        assertNull(detail.getConfirmedBy());
        assertNull(detail.getActualStartAt());
    }
}
