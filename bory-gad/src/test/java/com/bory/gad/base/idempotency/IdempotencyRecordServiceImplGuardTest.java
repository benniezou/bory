package com.bory.gad.base.idempotency;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.idempotency.domain.GadIdempotencyRecord;
import com.bory.gad.base.idempotency.dto.IdempotencyAcquireRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyCompleteRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyFailRequest;
import com.bory.gad.base.idempotency.dto.IdempotencyRecordQuery;
import com.bory.gad.base.idempotency.mapper.GadIdempotencyRecordMapper;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordServiceImpl;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordTxService;
import com.bory.gad.base.idempotency.service.impl.IdempotencyRecordTxService.AcquireResult;
import com.bory.gad.base.idempotency.vo.IdempotencyAcquireVO;
import com.bory.gad.base.idempotency.vo.IdempotencyRecordVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 幂等记录服务编排：公司必填且校验可写、幂等键/业务域/类型/动作/摘要/过期时间校验、
 * 摘要统一小写、占用结果三态映射（占用/重放/处理中/失败重试）、完成与失败字段校验、
 * 分页归一与状态枚举校验、按公司隔离的详情查询。
 */
class IdempotencyRecordServiceImplGuardTest extends BaseGuardTestBase {

    private static final String DIGEST = "a".repeat(64);

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 17, 10, 0, 0);

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 17, 10, 5, 0);

    private IdempotencyRecordTxService txService;

    private GadIdempotencyRecordMapper recordMapper;

    private CompanyScopeResolver companyScopeResolver;

    private IdempotencyRecordServiceImpl service;

    @BeforeAll
    static void initTables() {
        IdempotencyTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(IdempotencyRecordTxService.class);
        recordMapper = mock(GadIdempotencyRecordMapper.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new IdempotencyRecordServiceImpl(txService, recordMapper, companyScopeResolver);
    }

    private IdempotencyAcquireRequest acquireRequest() {
        IdempotencyAcquireRequest request = new IdempotencyAcquireRequest();
        request.setCompanyId(1L);
        request.setIdempotencyKey("key-1");
        request.setBusinessDomain("base");
        request.setBusinessType("GAD_CONTRACT");
        request.setActionCode("CREATE");
        request.setRequestDigest(DIGEST);
        return request;
    }

    private IdempotencyCompleteRequest completeRequest() {
        IdempotencyCompleteRequest request = new IdempotencyCompleteRequest();
        request.setCompanyId(1L);
        request.setIdempotencyKey("key-1");
        request.setRequestDigest(DIGEST);
        return request;
    }

    private IdempotencyFailRequest failRequest() {
        IdempotencyFailRequest request = new IdempotencyFailRequest();
        request.setCompanyId(1L);
        request.setIdempotencyKey("key-1");
        request.setRequestDigest(DIGEST);
        return request;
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
    void acquire_rejectsNullRequestAndMissingCompany() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.acquire(null));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        IdempotencyAcquireRequest missingCompany = acquireRequest();
        missingCompany.setCompanyId(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.acquire(missingCompany));
        assertTrue(exMissing.getMessage().contains("缺少公司ID"));

        IdempotencyAcquireRequest zeroCompany = acquireRequest();
        zeroCompany.setCompanyId(0L);
        ServiceException exZero = assertThrows(ServiceException.class,
                () -> service.acquire(zeroCompany));
        assertTrue(exZero.getMessage().contains("缺少公司ID"));

        verifyNoInteractions(companyScopeResolver);
        verifyNoInteractions(txService);
    }

    @Test
    void acquire_rejectsInvalidKeyAndTextFields() {
        IdempotencyAcquireRequest blankKey = acquireRequest();
        blankKey.setIdempotencyKey("  ");
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(blankKey))
                .getMessage().contains("幂等键不能为空"));

        IdempotencyAcquireRequest longKey = acquireRequest();
        longKey.setIdempotencyKey("k".repeat(129));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(longKey))
                .getMessage().contains("幂等键超长，最多 128 字符"));

        IdempotencyAcquireRequest blankDomain = acquireRequest();
        blankDomain.setBusinessDomain("  ");
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(blankDomain))
                .getMessage().contains("业务域不能为空"));

        IdempotencyAcquireRequest longDomain = acquireRequest();
        longDomain.setBusinessDomain("d".repeat(41));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(longDomain))
                .getMessage().contains("业务域超长，最多 40 字符"));

        IdempotencyAcquireRequest blankType = acquireRequest();
        blankType.setBusinessType(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(blankType))
                .getMessage().contains("业务对象类型不能为空"));

        IdempotencyAcquireRequest longType = acquireRequest();
        longType.setBusinessType("t".repeat(81));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(longType))
                .getMessage().contains("业务对象类型超长，最多 80 字符"));

        IdempotencyAcquireRequest blankAction = acquireRequest();
        blankAction.setActionCode(" ");
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(blankAction))
                .getMessage().contains("业务动作编码不能为空"));

        IdempotencyAcquireRequest longAction = acquireRequest();
        longAction.setActionCode("a".repeat(61));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(longAction))
                .getMessage().contains("业务动作编码超长，最多 60 字符"));

        verify(companyScopeResolver, times(8)).assertWritable(2L, 1L);
        verifyNoInteractions(txService);
    }

    @Test
    void acquire_rejectsInvalidDigest() {
        IdempotencyAcquireRequest blank = acquireRequest();
        blank.setRequestDigest("   ");
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(blank))
                .getMessage().contains("请求摘要不能为空"));

        IdempotencyAcquireRequest tooShort = acquireRequest();
        tooShort.setRequestDigest("a".repeat(63));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(tooShort))
                .getMessage().contains("请求摘要必须为 64 位十六进制 SHA-256 值"));

        IdempotencyAcquireRequest nonHex = acquireRequest();
        nonHex.setRequestDigest("g".repeat(64));
        assertTrue(assertThrows(ServiceException.class, () -> service.acquire(nonHex))
                .getMessage().contains("请求摘要必须为 64 位十六进制 SHA-256 值"));

        verifyNoInteractions(txService);
    }

    @Test
    void acquire_normalizesDigestAndFieldsForNewKey() {
        IdempotencyAcquireRequest request = acquireRequest();
        request.setIdempotencyKey("  key-1  ");
        request.setBusinessDomain("  base  ");
        request.setRequestDigest("A".repeat(64));
        GadIdempotencyRecord created = record(700L, "PROCESSING");
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenReturn(new AcquireResult(created, true, false));

        IdempotencyAcquireVO vo = service.acquire(request);

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE",
                "a".repeat(64), null);
        assertTrue(vo.isAcquired());
        assertFalse(vo.isReplayed());
        assertNotNull(vo.getRecord());
        assertEquals("700", vo.getRecord().getId());
        assertEquals("1", vo.getRecord().getCompanyId());
        assertEquals("key-1", vo.getRecord().getIdempotencyKey());
        assertEquals("PROCESSING", vo.getRecord().getProcessStatus());
        assertNull(vo.getRecord().getBusinessId());
        assertEquals("2026-12-17 10:00:00", vo.getRecord().getCreatedAt());
    }

    @Test
    void acquire_rejectsExpiresAtInPast() {
        IdempotencyAcquireRequest request = acquireRequest();
        request.setExpiresAt(LocalDateTime.now().minusMinutes(1));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.acquire(request));

        assertTrue(ex.getMessage().contains("过期时间不能早于当前时间"));
        verifyNoInteractions(txService);
    }

    @Test
    void acquire_replayedSuccessReturnsOriginalResult() {
        GadIdempotencyRecord success = record(700L, "SUCCESS");
        success.setBusinessId(88L);
        success.setResponseSnapshot("{\"code\":\"OK\"}");
        success.setCompletedAt(T1);
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenReturn(new AcquireResult(success, false, true));

        IdempotencyAcquireVO vo = service.acquire(acquireRequest());

        assertFalse(vo.isAcquired());
        assertTrue(vo.isReplayed());
        assertEquals("88", vo.getRecord().getBusinessId());
        assertEquals("{\"code\":\"OK\"}", vo.getRecord().getResponseSnapshot());
        assertEquals("SUCCESS", vo.getRecord().getProcessStatus());
        assertEquals("2026-12-17 10:05:00", vo.getRecord().getCompletedAt());
    }

    @Test
    void acquire_processingReturnsNotAcquiredNotReplayed() {
        GadIdempotencyRecord processing = record(700L, "PROCESSING");
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenReturn(new AcquireResult(processing, false, false));

        IdempotencyAcquireVO vo = service.acquire(acquireRequest());

        assertFalse(vo.isAcquired());
        assertFalse(vo.isReplayed());
        assertEquals("PROCESSING", vo.getRecord().getProcessStatus());
    }

    @Test
    void acquire_failedRetryReturnsAcquiredTrue() {
        GadIdempotencyRecord reset = record(700L, "PROCESSING");
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenReturn(new AcquireResult(reset, true, false));

        IdempotencyAcquireVO vo = service.acquire(acquireRequest());

        assertTrue(vo.isAcquired());
        assertFalse(vo.isReplayed());
        assertEquals("PROCESSING", vo.getRecord().getProcessStatus());
        assertNull(vo.getRecord().getBusinessId());
        assertNull(vo.getRecord().getResponseSnapshot());
    }

    @Test
    void acquire_translatesDuplicateKeyException() {
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenThrow(new DuplicateKeyException("dup"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acquire(acquireRequest()));

        assertTrue(ex.getMessage().contains("相同幂等键记录已存在或正在处理，请稍后重试"));
    }

    @Test
    void acquire_throwsWhenTxReturnsNull() {
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acquire(acquireRequest()));

        assertTrue(ex.getMessage().contains("幂等记录不存在"));
    }

    @Test
    void acquire_propagatesDigestConflict() {
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenThrow(new ServiceException("同一幂等键已用于不同的请求内容，请刷新页面后重试"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acquire(acquireRequest()));

        assertTrue(ex.getMessage().contains("同一幂等键已用于不同的请求内容"));
    }

    @Test
    void acquire_propagatesActionConflict() {
        when(txService.acquire(1L, "key-1", "base", "GAD_CONTRACT", "CREATE", DIGEST, null))
                .thenThrow(new ServiceException("同一幂等键已用于不同的业务动作"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.acquire(acquireRequest()));

        assertTrue(ex.getMessage().contains("同一幂等键已用于不同的业务动作"));
    }

    // ------------------------------------------------------------ complete

    @Test
    void complete_validatesRequestAndFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.complete(null));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        IdempotencyCompleteRequest missingCompany = completeRequest();
        missingCompany.setCompanyId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(missingCompany))
                .getMessage().contains("缺少公司ID"));

        IdempotencyCompleteRequest blankKey = completeRequest();
        blankKey.setIdempotencyKey("  ");
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(blankKey))
                .getMessage().contains("幂等键不能为空"));

        IdempotencyCompleteRequest badDigest = completeRequest();
        badDigest.setRequestDigest("xyz");
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(badDigest))
                .getMessage().contains("请求摘要必须为 64 位十六进制 SHA-256 值"));

        IdempotencyCompleteRequest zeroBusinessId = completeRequest();
        zeroBusinessId.setBusinessId(0L);
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(zeroBusinessId))
                .getMessage().contains("业务ID不能为空"));

        IdempotencyCompleteRequest badSnapshot = completeRequest();
        badSnapshot.setResponseSnapshot("{bad");
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(badSnapshot))
                .getMessage().contains("响应快照必须是合法的 JSON"));

        IdempotencyCompleteRequest nullSnapshotLiteral = completeRequest();
        nullSnapshotLiteral.setResponseSnapshot("null");
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(nullSnapshotLiteral))
                .getMessage().contains("响应快照必须是合法的 JSON"));

        IdempotencyCompleteRequest expired = completeRequest();
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        assertTrue(assertThrows(ServiceException.class, () -> service.complete(expired))
                .getMessage().contains("过期时间不能早于当前时间"));

        verify(txService, never()).complete(any(), any(), any(), any(), any(), any());
    }

    @Test
    void complete_blankSnapshotAndNullBusinessIdAllowed() {
        IdempotencyCompleteRequest request = completeRequest();
        request.setRequestDigest("A".repeat(64));
        request.setBusinessId(null);
        request.setResponseSnapshot("   ");
        GadIdempotencyRecord success = record(700L, "SUCCESS");
        success.setCompletedAt(T1);
        when(txService.complete(1L, "key-1", DIGEST, null, null, null)).thenReturn(success);

        IdempotencyRecordVO vo = service.complete(request);

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).complete(1L, "key-1", "a".repeat(64), null, null, null);
        assertEquals("700", vo.getId());
        assertEquals("SUCCESS", vo.getProcessStatus());
        assertNull(vo.getBusinessId());
        assertNull(vo.getResponseSnapshot());
        assertEquals("2026-12-17 10:05:00", vo.getCompletedAt());
    }

    @Test
    void complete_successPassesTrimmedSnapshotAndMapsVo() {
        IdempotencyCompleteRequest request = completeRequest();
        request.setBusinessId(88L);
        request.setResponseSnapshot("  {\"ok\":true}  ");
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(7);
        request.setExpiresAt(expiresAt);
        GadIdempotencyRecord success = record(700L, "SUCCESS");
        success.setBusinessId(88L);
        success.setResponseSnapshot("{\"ok\":true}");
        success.setCompletedAt(T1);
        success.setExpiresAt(expiresAt);
        when(txService.complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", expiresAt))
                .thenReturn(success);

        IdempotencyRecordVO vo = service.complete(request);

        verify(txService).complete(1L, "key-1", DIGEST, 88L, "{\"ok\":true}", expiresAt);
        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("key-1", vo.getIdempotencyKey());
        assertEquals("base", vo.getBusinessDomain());
        assertEquals("GAD_CONTRACT", vo.getBusinessType());
        assertEquals("CREATE", vo.getActionCode());
        assertEquals(DIGEST, vo.getRequestDigest());
        assertEquals("SUCCESS", vo.getProcessStatus());
        assertEquals("88", vo.getBusinessId());
        assertEquals("{\"ok\":true}", vo.getResponseSnapshot());
        assertNull(vo.getErrorCode());
        assertNull(vo.getErrorMessage());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("2026-12-17 10:05:00", vo.getCompletedAt());
        assertNotNull(vo.getExpiresAt());
    }

    @Test
    void complete_propagatesStatusError() {
        when(txService.complete(1L, "key-1", DIGEST, null, null, null))
                .thenThrow(new ServiceException("仅处理中的幂等记录可标记成功"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(completeRequest()));

        assertTrue(ex.getMessage().contains("仅处理中的幂等记录可标记成功"));
    }

    @Test
    void complete_propagatesDigestConflict() {
        when(txService.complete(1L, "key-1", DIGEST, null, null, null))
                .thenThrow(new ServiceException("同一幂等键已用于不同的请求内容，请刷新页面后重试"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.complete(completeRequest()));

        assertTrue(ex.getMessage().contains("同一幂等键已用于不同的请求内容"));
    }

    // ------------------------------------------------------------ fail

    @Test
    void fail_validatesFields() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.fail(null));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        IdempotencyFailRequest missingCompany = failRequest();
        missingCompany.setCompanyId(null);
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(missingCompany))
                .getMessage().contains("缺少公司ID"));

        IdempotencyFailRequest blankKey = failRequest();
        blankKey.setIdempotencyKey("  ");
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(blankKey))
                .getMessage().contains("幂等键不能为空"));

        IdempotencyFailRequest badDigest = failRequest();
        badDigest.setRequestDigest("xyz");
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(badDigest))
                .getMessage().contains("请求摘要必须为 64 位十六进制 SHA-256 值"));

        IdempotencyFailRequest longCode = failRequest();
        longCode.setErrorCode("e".repeat(81));
        longCode.setErrorMessage("处理失败");
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(longCode))
                .getMessage().contains("错误编码超长，最多 80 字符"));

        IdempotencyFailRequest blankMessage = failRequest();
        blankMessage.setErrorMessage("  ");
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(blankMessage))
                .getMessage().contains("错误信息不能为空"));

        IdempotencyFailRequest longMessage = failRequest();
        longMessage.setErrorMessage("m".repeat(1001));
        assertTrue(assertThrows(ServiceException.class, () -> service.fail(longMessage))
                .getMessage().contains("错误信息超长，最多 1000 字符"));

        verify(txService, never()).fail(any(), any(), any(), any(), any());
    }

    @Test
    void fail_successTrimsFieldsAndMapsVo() {
        IdempotencyFailRequest request = failRequest();
        request.setErrorCode("  ERR_TIMEOUT  ");
        request.setErrorMessage("  处理超时  ");
        GadIdempotencyRecord failed = record(700L, "FAILED");
        failed.setErrorCode("ERR_TIMEOUT");
        failed.setErrorMessage("处理超时");
        failed.setCompletedAt(T1);
        when(txService.fail(1L, "key-1", DIGEST, "ERR_TIMEOUT", "处理超时")).thenReturn(failed);

        IdempotencyRecordVO vo = service.fail(request);

        verify(companyScopeResolver).assertWritable(2L, 1L);
        verify(txService).fail(1L, "key-1", DIGEST, "ERR_TIMEOUT", "处理超时");
        assertEquals("700", vo.getId());
        assertEquals("FAILED", vo.getProcessStatus());
        assertEquals("ERR_TIMEOUT", vo.getErrorCode());
        assertEquals("处理超时", vo.getErrorMessage());
        assertNull(vo.getResponseSnapshot());
        assertEquals("2026-12-17 10:05:00", vo.getCompletedAt());
    }

    @Test
    void fail_blankErrorCodeBecomesNull() {
        IdempotencyFailRequest request = failRequest();
        request.setErrorCode("   ");
        request.setErrorMessage("处理失败");
        GadIdempotencyRecord failed = record(700L, "FAILED");
        failed.setErrorMessage("处理失败");
        failed.setCompletedAt(T1);
        when(txService.fail(1L, "key-1", DIGEST, null, "处理失败")).thenReturn(failed);

        IdempotencyRecordVO vo = service.fail(request);

        verify(txService).fail(1L, "key-1", DIGEST, null, "处理失败");
        assertNull(vo.getErrorCode());
        assertEquals("处理失败", vo.getErrorMessage());
    }

    @Test
    void fail_propagatesStatusError() {
        IdempotencyFailRequest request = failRequest();
        request.setErrorMessage("处理失败");
        when(txService.fail(1L, "key-1", DIGEST, null, "处理失败"))
                .thenThrow(new ServiceException("仅处理中的幂等记录可标记失败"));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.fail(request));

        assertTrue(ex.getMessage().contains("仅处理中的幂等记录可标记失败"));
    }

    // ------------------------------------------------------------ detail

    @Test
    void detail_rejectsInvalidArgsAndNotFound() {
        ServiceException exNullCompany = assertThrows(ServiceException.class,
                () -> service.detail(null, 700L));
        assertTrue(exNullCompany.getMessage().contains("缺少公司ID"));

        ServiceException exZeroCompany = assertThrows(ServiceException.class,
                () -> service.detail(0L, 700L));
        assertTrue(exZeroCompany.getMessage().contains("缺少公司ID"));

        ServiceException exNullId = assertThrows(ServiceException.class,
                () -> service.detail(1L, null));
        assertTrue(exNullId.getMessage().contains("缺少幂等记录ID"));

        when(recordMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> service.detail(1L, 700L));
        assertTrue(exMissing.getMessage().contains("幂等记录不存在或无权访问"));
    }

    @Test
    void detail_mapsRecordAndRawSnapshot() {
        GadIdempotencyRecord record = record(700L, "SUCCESS");
        record.setBusinessId(88L);
        record.setResponseSnapshot("{\"a\":1}");
        record.setCompletedAt(T1);
        record.setExpiresAt(T1);
        when(recordMapper.selectOne(any())).thenReturn(record);

        IdempotencyRecordVO vo = service.detail(1L, 700L);

        assertEquals("700", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("key-1", vo.getIdempotencyKey());
        assertEquals("base", vo.getBusinessDomain());
        assertEquals("GAD_CONTRACT", vo.getBusinessType());
        assertEquals("CREATE", vo.getActionCode());
        assertEquals(DIGEST, vo.getRequestDigest());
        assertEquals("SUCCESS", vo.getProcessStatus());
        assertEquals("88", vo.getBusinessId());
        assertEquals("{\"a\":1}", vo.getResponseSnapshot());
        assertEquals("2026-12-17 10:00:00", vo.getCreatedAt());
        assertEquals("2026-12-17 10:05:00", vo.getCompletedAt());
        assertEquals("2026-12-17 10:05:00", vo.getExpiresAt());
    }

    // ------------------------------------------------------------ page

    @Test
    void page_validatesQueryCompanyAndStatus() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> service.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        IdempotencyRecordQuery missingCompany = new IdempotencyRecordQuery();
        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> service.page(missingCompany));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        IdempotencyRecordQuery badStatus = new IdempotencyRecordQuery();
        badStatus.setCompanyId(1L);
        badStatus.setProcessStatus("DONE");
        ServiceException exStatus = assertThrows(ServiceException.class,
                () -> service.page(badStatus));
        assertTrue(exStatus.getMessage().contains("处理状态不正确"));

        verify(recordMapper, never()).selectPage(any(), any());
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void page_normalizesPaginationAndBlankStatusNotFiltered() {
        when(recordMapper.selectPage(any(), any())).thenReturn(null);
        IdempotencyRecordQuery blankStatus = new IdempotencyRecordQuery();
        blankStatus.setCompanyId(1L);
        blankStatus.setPageNum(0);
        blankStatus.setPageSize(0);
        blankStatus.setProcessStatus("   ");

        IPage<IdempotencyRecordVO> result = service.page(blankStatus);

        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(recordMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertEquals(1L, pageCaptor.getValue().getCurrent());
        assertEquals(10L, pageCaptor.getValue().getSize());
        LambdaQueryWrapper wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("company_id"));
        assertFalse(sql.contains("process_status"));
        assertFalse(sql.contains("idempotency_key"));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void page_capsPageSizeAt200AndNormalizesStatus() {
        when(recordMapper.selectPage(any(), any())).thenReturn(null);
        IdempotencyRecordQuery query = new IdempotencyRecordQuery();
        query.setCompanyId(1L);
        query.setPageNum(3);
        query.setPageSize(999);
        query.setProcessStatus(" success ");

        service.page(query);

        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(recordMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertEquals(3L, pageCaptor.getValue().getCurrent());
        assertEquals(200L, pageCaptor.getValue().getSize());
        LambdaQueryWrapper wrapper = wrapperCaptor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("process_status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("SUCCESS"));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void page_appliesFiltersAndMapsRecords() {
        IdempotencyRecordQuery query = new IdempotencyRecordQuery();
        query.setCompanyId(1L);
        query.setIdempotencyKey(" key ");
        query.setBusinessDomain("base");
        query.setBusinessType("GAD_CONTRACT");
        query.setBusinessId(88L);
        query.setActionCode("CREATE");
        query.setProcessStatus("success");
        query.setStartTime(T0);
        query.setEndTime(T1);
        Page<GadIdempotencyRecord> source = new Page<>(1, 10, 1);
        GadIdempotencyRecord record = record(700L, "SUCCESS");
        record.setBusinessId(88L);
        source.setRecords(List.of(record));
        when(recordMapper.selectPage(any(), any())).thenReturn(source);

        IPage<IdempotencyRecordVO> result = service.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        IdempotencyRecordVO vo = result.getRecords().get(0);
        assertEquals("700", vo.getId());
        assertEquals("88", vo.getBusinessId());
        assertEquals("SUCCESS", vo.getProcessStatus());

        ArgumentCaptor<LambdaQueryWrapper> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(recordMapper).selectPage(any(), wrapperCaptor.capture());
        LambdaQueryWrapper wrapper = wrapperCaptor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("company_id"));
        assertTrue(sql.contains("idempotency_key"));
        assertTrue(sql.contains("business_domain"));
        assertTrue(sql.contains("business_type"));
        assertTrue(sql.contains("business_id"));
        assertTrue(sql.contains("action_code"));
        assertTrue(sql.contains("process_status"));
        assertTrue(sql.contains("created_at"));
        var params = wrapper.getParamNameValuePairs();
        assertTrue(params.values().stream().anyMatch(v -> String.valueOf(v).contains("key")));
        assertTrue(params.containsValue("base"));
        assertTrue(params.containsValue("GAD_CONTRACT"));
        assertTrue(params.containsValue(88L));
        assertTrue(params.containsValue("CREATE"));
        assertTrue(params.containsValue("SUCCESS"));
        assertTrue(params.containsValue(T0));
        assertTrue(params.containsValue(T1));
    }
}
