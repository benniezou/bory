package com.bory.gad.affair.seal;

import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.seal.constants.SealApplicationConstants;
import com.bory.gad.affair.seal.domain.SealApplication;
import com.bory.gad.affair.seal.domain.SealUsageRecord;
import com.bory.gad.affair.seal.dto.SealUsageRequest;
import com.bory.gad.affair.seal.mapper.SealApplicationMapper;
import com.bory.gad.affair.seal.mapper.SealHistoryQueryMapper;
import com.bory.gad.affair.seal.mapper.SealMapper;
import com.bory.gad.affair.seal.mapper.SealReferenceQueryMapper;
import com.bory.gad.affair.seal.mapper.SealUsageRecordMapper;
import com.bory.gad.affair.seal.service.impl.SealUsageServiceImpl;
import com.bory.gad.affair.seal.service.impl.SealUsageTxService;
import com.bory.gad.affair.seal.support.SealFileSupport;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ADM-09 V2.1 实际用印记录守卫：独立于申请状态维护、从属申请校验、独立状态机
 * PENDING→IN_PROGRESS→COMPLETED / →CANCELLED。
 */
class SealUsageGuardTest extends Affair2BGuardTestBase {

    private SealUsageTxService txService;

    private SealUsageRecordMapper usageMapper;

    private SealApplicationMapper applicationMapper;

    private SealMapper sealMapper;

    private SealReferenceQueryMapper referenceMapper;

    private SealHistoryQueryMapper historyQueryMapper;

    private SealFileSupport fileSupport;

    private IdempotencyGuard idempotencyGuard;

    private SealUsageServiceImpl service;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(SealUsageTxService.class);
        usageMapper = mock(SealUsageRecordMapper.class);
        applicationMapper = mock(SealApplicationMapper.class);
        sealMapper = mock(SealMapper.class);
        referenceMapper = mock(SealReferenceQueryMapper.class);
        historyQueryMapper = mock(SealHistoryQueryMapper.class);
        fileSupport = mock(SealFileSupport.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        service = new SealUsageServiceImpl(txService, usageMapper, applicationMapper, sealMapper,
                referenceMapper, historyQueryMapper, fileSupport, idempotencyGuard);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
        when(referenceMapper.countEmployee(anyLong())).thenReturn(1);
    }

    private SealApplication application(long id, String status) {
        SealApplication app = new SealApplication();
        app.setId(id);
        app.setApplicationNo("ADM-SA-000001");
        app.setSealId(60L);
        app.setApplicationStatus(status);
        return app;
    }

    private SealUsageRecord usage(long id, String status) {
        SealUsageRecord usage = new SealUsageRecord();
        usage.setId(id);
        usage.setUsageNo("ADM-SU-000001");
        usage.setApplicationId(50L);
        usage.setSealId(60L);
        usage.setUsageStatus(status);
        usage.setActualDocumentCount(1);
        usage.setUsageResult(SealApplicationConstants.RESULT_SUCCESS);
        return usage;
    }

    @Test
    void create_worksIndependentlyAndKeepsApplicationUntouched() {
        when(applicationMapper.selectById(50L)).thenReturn(application(50L, SealApplicationConstants.APP_COMPLETED));
        when(txService.create(eq(50L), eq(60L), any(SealUsageRecord.class), eq(operator), eq("k"), anyString()))
                .thenReturn(99L);
        SealUsageRequest request = new SealUsageRequest();
        request.setApplicationId(50L);
        request.setOperatorEmployeeId(100L);
        request.setActualDocumentCount(2);
        request.setUsageResult("success");
        request.setRemark("补录用印");
        assertEquals("99", service.create(request, "k"));

        ArgumentCaptor<SealUsageRecord> captor = ArgumentCaptor.forClass(SealUsageRecord.class);
        verify(txService).create(eq(50L), eq(60L), captor.capture(), eq(operator), eq("k"), anyString());
        SealUsageRecord usage = captor.getValue();
        assertEquals("SUCCESS", usage.getUsageResult());
        assertEquals(2, usage.getActualDocumentCount());
        assertEquals(100L, usage.getOperatorEmployeeId());
        assertEquals("补录用印", usage.getRemark());
        verify(applicationMapper, never()).update(any(), any());
        verify(applicationMapper, never()).updateById(any(SealApplication.class));
    }

    @Test
    void create_rejectsMissingOrCancelledApplication() {
        when(applicationMapper.selectById(50L)).thenReturn(null);
        SealUsageRequest request = new SealUsageRequest();
        request.setApplicationId(50L);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exMissing.getMessage().contains("用印申请不存在"));

        when(applicationMapper.selectById(50L)).thenReturn(application(50L, SealApplicationConstants.APP_CANCELLED));
        ServiceException exCancelled = assertThrows(ServiceException.class, () -> service.create(request, "k"));
        assertTrue(exCancelled.getMessage().contains("已取消的用印申请不可新增实际用印记录"));
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
    }

    @Test
    void create_validatesEmployeeAndResult() {
        when(applicationMapper.selectById(50L)).thenReturn(application(50L, SealApplicationConstants.APP_IN_USE));
        SealUsageRequest badResult = new SealUsageRequest();
        badResult.setApplicationId(50L);
        badResult.setUsageResult("UNKNOWN");
        ServiceException exResult = assertThrows(ServiceException.class, () -> service.create(badResult, "k"));
        assertTrue(exResult.getMessage().contains("用印结果不合法"));

        SealUsageRequest badWitness = new SealUsageRequest();
        badWitness.setApplicationId(50L);
        when(referenceMapper.countEmployee(200L)).thenReturn(0);
        badWitness.setWitnessEmployeeId(200L);
        ServiceException exWitness = assertThrows(ServiceException.class, () -> service.create(badWitness, "k"));
        assertTrue(exWitness.getMessage().contains("见证人不存在"));

        SealUsageRequest badCount = new SealUsageRequest();
        badCount.setApplicationId(50L);
        badCount.setActualDocumentCount(0);
        ServiceException exCount = assertThrows(ServiceException.class, () -> service.create(badCount, "k"));
        assertTrue(exCount.getMessage().contains("实际用印份数必须大于 0"));
    }

    @Test
    void update_onlyAllowedPendingOrInProgress() {
        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_COMPLETED));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.update(10L, new SealUsageRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅待用印或进行中的实际用印记录可修改"));

        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_PENDING));
        SealUsageRequest request = new SealUsageRequest();
        request.setActualDocumentCount(3);
        request.setReason("补充份数");
        service.update(10L, request, "k");
        verify(txService).transition(any(SealUsageRecord.class), eq(SealApplicationConstants.USAGE_PENDING),
                eq(SealApplicationConstants.ACTION_UPDATE), any(SealUsageRecord.class), eq("补充份数"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void start_requiresPending() {
        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_COMPLETED));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.start(10L, new SealUsageRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅 PENDING 状态的实际用印记录可开始用印"));

        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_PENDING));
        service.start(10L, new SealUsageRequest(), "k");
        verify(txService).transition(any(SealUsageRecord.class), eq(SealApplicationConstants.USAGE_IN_PROGRESS),
                eq(SealApplicationConstants.ACTION_START_USE), any(SealUsageRecord.class), eq("开始用印"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void complete_requiresInProgress() {
        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_PENDING));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(10L, new SealUsageRequest(), "k"));
        assertTrue(ex.getMessage().contains("仅 IN_PROGRESS 状态的实际用印记录可完成用印"));

        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_IN_PROGRESS));
        service.complete(10L, new SealUsageRequest(), "k");
        verify(txService).transition(any(SealUsageRecord.class), eq(SealApplicationConstants.USAGE_COMPLETED),
                eq(SealApplicationConstants.ACTION_COMPLETE_USE), any(SealUsageRecord.class), eq("完成用印"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void cancel_requiresOpenStatus() {
        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_COMPLETED));
        SealUsageRequest request = new SealUsageRequest();
        request.setReason("操作失误");
        ServiceException ex = assertThrows(ServiceException.class, () -> service.cancel(10L, request, "k"));
        assertTrue(ex.getMessage().contains("当前状态不可取消实际用印记录：COMPLETED"));

        when(usageMapper.selectOne(any())).thenReturn(usage(10L, SealApplicationConstants.USAGE_IN_PROGRESS));
        service.cancel(10L, request, "k");
        verify(txService).transition(any(SealUsageRecord.class), eq(SealApplicationConstants.USAGE_CANCELLED),
                eq(SealApplicationConstants.ACTION_CANCEL), any(SealUsageRecord.class), eq("操作失误"),
                eq(operator), eq("k"), anyString());
    }

    @Test
    void detail_rejectsMissingUsage() {
        when(usageMapper.selectOne(any())).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(10L));
        assertTrue(ex.getMessage().contains("实际用印记录不存在"));
    }

    @Test
    void idempotentReplaySkipsCreate() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(99L);
        SealUsageRequest request = new SealUsageRequest();
        request.setApplicationId(50L);
        assertEquals("99", service.create(request, "k"));
        verify(applicationMapper, never()).selectById(any());
        verify(txService, never()).create(any(), any(), any(), any(), any(), any());
        verify(txService, never()).transition(any(), anyString(), anyString(), any(), any(), any(), anyString(), anyString());
        verify(usageMapper, never()).selectOne(any());
    }
}
