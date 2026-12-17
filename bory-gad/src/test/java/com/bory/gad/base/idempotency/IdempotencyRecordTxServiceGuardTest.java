package com.bory.gad.base.idempotency;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import com.bory.gad.base.idempotency.mapper.GadIdempotencyRecordMapper;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordTxService;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordTxService.AcquireResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 幂等记录写事务：新键插入 PROCESSING；同摘要命中 SUCCESS 重放、PROCESSING 返回处理中、
 * FAILED 经 CAS 复位为 PROCESSING；摘要/动作冲突拒绝；完成/失败仅 PROCESSING 可流转并 CAS 更新。
 */
class IdempotencyRecordTxServiceGuardTest extends BaseGuardTestBase {

    private static final String DIGEST = "a".repeat(64);

    private static final String OTHER_DIGEST = "b".repeat(64);

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 17, 10, 0, 0);

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 17, 10, 5, 0);

    private static final LocalDateTime EXPIRES = LocalDateTime.of(2027, 1, 1, 0, 0, 0);

    private GadIdempotencyRecordMapper recordMapper;

    private IdempotencyRecordTxService txService;

    @BeforeAll
    static void initTables() {
        IdempotencyTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        recordMapper = mock(GadIdempotencyRecordMapper.class);
        txService = new IdempotencyRecordTxService(recordMapper);
    }

    private GadIdempotencyRecord record(long id, String status) {
        GadIdempotencyRecord record = new GadIdempotencyRecord();
        record.setId(id);
        record.setCompanyId(1L);
        record.setIdempotencyKey("key-1");
        record.setBusinessDomain("base");
        record.setBusinessType("GAD_CONTRACT");
        record.setActionCode("CREATE");
        record.setRequestDigest(DIGEST);
        record.setProcessStatus(status);
        record.setCreatedAt(T0);
        return record;
    }

    // ------------------------------------------------------------ acquire

    @Test
    void acquire_newKeyInsertsProcessingRow() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(null);
        when(recordMapper.insert(any(GadIdempotencyRecord.class))).thenAnswer(invocation -> {
            GadIdempotencyRecord inserted = invocation.getArgument(0);
            inserted.setId(700L);
            return 1;
        });

        AcquireResult result = txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                DIGEST, EXPIRES);

        assertTrue(result.isAcquired());
        assertFalse(result.isReplayed());
        GadIdempotencyRecord row = result.getRecord();
        assertEquals(700L, row.getId());
        assertEquals(1L, row.getCompanyId());
        assertEquals("key-1", row.getIdempotencyKey());
        assertEquals("base", row.getBusinessDomain());
        assertEquals("GAD_CONTRACT", row.getBusinessType());
        assertEquals("CREATE", row.getActionCode());
        assertEquals(DIGEST, row.getRequestDigest());
        assertEquals("PROCESSING", row.getProcessStatus());
        assertNull(row.getBusinessId());
        assertNull(row.getResponseSnapshot());
        assertNotNull(row.getCreatedAt());
        assertEquals(EXPIRES, row.getExpiresAt());
        verify(recordMapper).insert(any(GadIdempotencyRecord.class));
        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    void acquire_existingSuccessReplaysOriginalRecord() {
        GadIdempotencyRecord existing = record(700L, "SUCCESS");
        existing.setBusinessId(88L);
        existing.setResponseSnapshot("{\"ok\":true}");
        existing.setCompletedAt(T1);
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);

        AcquireResult result = txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                DIGEST, EXPIRES);

        assertFalse(result.isAcquired());
        assertTrue(result.isReplayed());
        assertSame(existing, result.getRecord());
        assertEquals(88L, result.getRecord().getBusinessId());
        assertEquals("{\"ok\":true}", result.getRecord().getResponseSnapshot());
        verify(recordMapper, never()).insert(any(GadIdempotencyRecord.class));
        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    void acquire_existingProcessingReturnsInProgress() {
        GadIdempotencyRecord existing = record(700L, "PROCESSING");
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);

        AcquireResult result = txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                DIGEST, EXPIRES);

        assertFalse(result.isAcquired());
        assertFalse(result.isReplayed());
        assertSame(existing, result.getRecord());
        verify(recordMapper, never()).insert(any(GadIdempotencyRecord.class));
        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void acquire_existingFailedResetsToProcessingViaCas() {
        GadIdempotencyRecord existing = record(700L, "FAILED");
        existing.setBusinessId(88L);
        existing.setResponseSnapshot("{\"stale\":1}");
        existing.setErrorCode("ERR_1");
        existing.setErrorMessage("boom");
        existing.setCompletedAt(T1);
        existing.setExpiresAt(T1);
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);
        when(recordMapper.update(isNull(), any())).thenReturn(1);

        AcquireResult result = txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                DIGEST, EXPIRES);

        assertTrue(result.isAcquired());
        assertFalse(result.isReplayed());
        GadIdempotencyRecord row = result.getRecord();
        assertEquals(700L, row.getId());
        assertEquals("PROCESSING", row.getProcessStatus());
        assertNull(row.getBusinessId());
        assertNull(row.getResponseSnapshot());
        assertNull(row.getErrorCode());
        assertNull(row.getErrorMessage());
        assertNull(row.getCompletedAt());
        assertEquals(EXPIRES, row.getExpiresAt());

        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(recordMapper).update(isNull(), wrapperCaptor.capture());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("process_status"));
        assertTrue(sqlSet.contains("business_id"));
        assertTrue(sqlSet.contains("response_snapshot"));
        assertTrue(sqlSet.contains("error_code"));
        assertTrue(sqlSet.contains("error_message"));
        assertTrue(sqlSet.contains("completed_at"));
        assertTrue(sqlSet.contains("expires_at"));
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("process_status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("PROCESSING"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("FAILED"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(EXPIRES));
        verify(recordMapper, never()).insert(any(GadIdempotencyRecord.class));
    }

    @Test
    void acquire_failedResetCasConflictThrows() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "FAILED"));
        when(recordMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST,
                        EXPIRES));

        assertTrue(ex.getMessage().contains("幂等记录已被他人修改或删除，请刷新后重试"));
    }

    @Test
    void acquire_digestConflictRejected() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "SUCCESS"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                        OTHER_DIGEST, EXPIRES));

        assertTrue(ex.getMessage().contains("同一幂等键已用于不同的请求内容，请刷新页面后重试"));
        verify(recordMapper, never()).update(any(), any());
        verify(recordMapper, never()).insert(any(GadIdempotencyRecord.class));
    }

    @Test
    void acquire_digestComparisonIsCaseInsensitive() {
        GadIdempotencyRecord existing = record(700L, "SUCCESS");
        existing.setRequestDigest(DIGEST.toUpperCase(Locale.ROOT));
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);

        AcquireResult result = txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                DIGEST, EXPIRES);

        assertFalse(result.isAcquired());
        assertTrue(result.isReplayed());
    }

    @Test
    void acquire_actionConflictRejected() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "SUCCESS"));

        ServiceException domainEx = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "other", "GAD_CONTRACT", "CREATE", DIGEST,
                        EXPIRES));
        assertTrue(domainEx.getMessage().contains("同一幂等键已用于不同的业务动作"));

        ServiceException typeEx = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "base", "GAD_VISIT", "CREATE", DIGEST,
                        EXPIRES));
        assertTrue(typeEx.getMessage().contains("同一幂等键已用于不同的业务动作"));

        ServiceException actionEx = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "DELETE", DIGEST,
                        EXPIRES));
        assertTrue(actionEx.getMessage().contains("同一幂等键已用于不同的业务动作"));
        verify(recordMapper, never()).update(any(), any());
        verify(recordMapper, never()).insert(any(GadIdempotencyRecord.class));
    }

    @Test
    void acquire_unknownStatusRejected() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1"))
                .thenReturn(record(700L, "CANCELLED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST,
                        EXPIRES));

        assertTrue(ex.getMessage().contains("幂等记录状态异常"));
    }

    // ------------------------------------------------------------ complete

    @Test
    void complete_rejectsMissingRowAndDigestConflict() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> txService.complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", EXPIRES));
        assertTrue(exMissing.getMessage().contains("幂等记录不存在"));

        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1"))
                .thenReturn(record(700L, "PROCESSING"));
        ServiceException exDigest = assertThrows(ServiceException.class,
                () -> txService.complete(1L, "key-1", OTHER_DIGEST, 88L, "{\"ok\":true}", EXPIRES));
        assertTrue(exDigest.getMessage().contains("同一幂等键已用于不同的请求内容，请刷新页面后重试"));

        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    void complete_rejectsNonProcessingStatus() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "SUCCESS"));
        ServiceException exSuccess = assertThrows(ServiceException.class,
                () -> txService.complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", EXPIRES));
        assertTrue(exSuccess.getMessage().contains("仅处理中的幂等记录可标记成功"));

        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "FAILED"));
        ServiceException exFailed = assertThrows(ServiceException.class,
                () -> txService.complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", EXPIRES));
        assertTrue(exFailed.getMessage().contains("仅处理中的幂等记录可标记成功"));
        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void complete_successCasUpdatesFieldsAndReturnsUpdated() {
        GadIdempotencyRecord existing = record(700L, "PROCESSING");
        existing.setExpiresAt(T1);
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);
        when(recordMapper.update(isNull(), any())).thenReturn(1);

        GadIdempotencyRecord updated = txService.complete(1L, "key-1", DIGEST, 88L,
                "{\"ok\":true}", EXPIRES);

        assertEquals("SUCCESS", updated.getProcessStatus());
        assertEquals(88L, updated.getBusinessId());
        assertEquals("{\"ok\":true}", updated.getResponseSnapshot());
        assertNull(updated.getErrorCode());
        assertNull(updated.getErrorMessage());
        assertNotNull(updated.getCompletedAt());
        assertEquals(EXPIRES, updated.getExpiresAt());

        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(recordMapper).update(isNull(), wrapperCaptor.capture());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("process_status"));
        assertTrue(sqlSet.contains("business_id"));
        assertTrue(sqlSet.contains("response_snapshot"));
        assertTrue(sqlSet.contains("error_code"));
        assertTrue(sqlSet.contains("error_message"));
        assertTrue(sqlSet.contains("completed_at"));
        assertTrue(sqlSet.contains("expires_at"));
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("process_status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("SUCCESS"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("PROCESSING"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(88L));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("{\"ok\":true}"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(EXPIRES));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void complete_nullExpiresAtPreservesOriginalValue() {
        GadIdempotencyRecord existing = record(700L, "PROCESSING");
        existing.setExpiresAt(T1);
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);
        when(recordMapper.update(isNull(), any())).thenReturn(1);

        GadIdempotencyRecord updated = txService.complete(1L, "key-1", DIGEST, 88L, null, null);

        assertEquals(T1, updated.getExpiresAt());
        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(recordMapper).update(isNull(), wrapperCaptor.capture());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        assertFalse(wrapper.getSqlSet().contains("expires_at"));
        assertTrue(wrapper.getSqlSet().contains("response_snapshot"));
    }

    @Test
    void complete_casConflictThrows() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1"))
                .thenReturn(record(700L, "PROCESSING"));
        when(recordMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", EXPIRES));

        assertTrue(ex.getMessage().contains("幂等记录已被他人修改或删除，请刷新后重试"));
    }

    // ------------------------------------------------------------ fail

    @Test
    void fail_rejectsMissingRowDigestConflictAndNonProcessing() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(null);
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.fail(1L, "key-1", DIGEST, "ERR_1", "处理失败"))
                .getMessage().contains("幂等记录不存在"));

        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1"))
                .thenReturn(record(700L, "PROCESSING"));
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.fail(1L, "key-1", OTHER_DIGEST, "ERR_1", "处理失败"))
                .getMessage().contains("同一幂等键已用于不同的请求内容"));

        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "SUCCESS"));
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.fail(1L, "key-1", DIGEST, "ERR_1", "处理失败"))
                .getMessage().contains("仅处理中的幂等记录可标记失败"));

        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(record(700L, "FAILED"));
        assertTrue(assertThrows(ServiceException.class,
                () -> txService.fail(1L, "key-1", DIGEST, "ERR_1", "处理失败"))
                .getMessage().contains("仅处理中的幂等记录可标记失败"));
        verify(recordMapper, never()).update(any(), any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void fail_successCasUpdatesFieldsAndReturnsUpdated() {
        GadIdempotencyRecord existing = record(700L, "PROCESSING");
        existing.setResponseSnapshot("{\"stale\":1}");
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1")).thenReturn(existing);
        when(recordMapper.update(isNull(), any())).thenReturn(1);

        GadIdempotencyRecord updated = txService.fail(1L, "key-1", DIGEST, "ERR_1", "处理失败");

        assertEquals("FAILED", updated.getProcessStatus());
        assertNull(updated.getResponseSnapshot());
        assertEquals("ERR_1", updated.getErrorCode());
        assertEquals("处理失败", updated.getErrorMessage());
        assertNotNull(updated.getCompletedAt());

        ArgumentCaptor<LambdaUpdateWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(recordMapper).update(isNull(), wrapperCaptor.capture());
        LambdaUpdateWrapper wrapper = wrapperCaptor.getValue();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("process_status"));
        assertTrue(sqlSet.contains("response_snapshot"));
        assertTrue(sqlSet.contains("error_code"));
        assertTrue(sqlSet.contains("error_message"));
        assertTrue(sqlSet.contains("completed_at"));
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("id"));
        assertTrue(sql.contains("process_status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("FAILED"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("PROCESSING"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("ERR_1"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("处理失败"));
    }

    @Test
    void fail_casConflictThrows() {
        when(recordMapper.selectByCompanyKeyForUpdate(1L, "key-1"))
                .thenReturn(record(700L, "PROCESSING"));
        when(recordMapper.update(isNull(), any())).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> txService.fail(1L, "key-1", DIGEST, "ERR_1", "处理失败"));

        assertTrue(ex.getMessage().contains("幂等记录已被他人修改或删除，请刷新后重试"));
    }
}
