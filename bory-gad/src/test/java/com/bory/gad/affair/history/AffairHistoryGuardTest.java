package com.bory.gad.affair.history;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.affair.Affair2BGuardTestBase;
import com.bory.gad.affair.Affair2BTestSupport;
import com.bory.gad.affair.history.constants.AffairHistoryConstants;
import com.bory.gad.affair.history.domain.AffairFile;
import com.bory.gad.affair.history.domain.AffairHistory;
import com.bory.gad.affair.history.dto.AffairFileBindRequest;
import com.bory.gad.affair.history.dto.AffairFileUnbindRequest;
import com.bory.gad.affair.history.dto.AffairHistoryQuery;
import com.bory.gad.affair.history.mapper.AffairFileMapper;
import com.bory.gad.affair.history.mapper.AffairHistoryMapper;
import com.bory.gad.affair.history.service.impl.AffairFileServiceImpl;
import com.bory.gad.affair.history.service.impl.AffairHistoryServiceImpl;
import com.bory.gad.affair.history.service.impl.AffairHistoryTxService;
import com.bory.gad.affair.history.vo.AffairFileVO;
import com.bory.gad.affair.history.vo.AffairHistoryVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 行政事务业务历史与档案附件关联：历史只追加字段/枚举/快照长度校验与公司隔离分页；
 * 附件绑定分类与封面校验、重复绑定拒绝、已解绑重新激活、解绑守卫与幂等回放。
 */
class AffairHistoryGuardTest extends Affair2BGuardTestBase {

    private AffairHistoryTxService txService;

    private AffairHistoryMapper historyMapper;

    private AffairFileMapper fileMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private AffairHistoryServiceImpl historyService;

    private AffairFileServiceImpl fileService;

    @BeforeAll
    static void initTables() {
        Affair2BTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(AffairHistoryTxService.class);
        historyMapper = mock(AffairHistoryMapper.class);
        fileMapper = mock(AffairFileMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        historyService = new AffairHistoryServiceImpl(txService, historyMapper);
        fileService = new AffairFileServiceImpl(txService, fileMapper, idempotencyGuard, companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private AffairFileBindRequest bindRequest() {
        AffairFileBindRequest request = new AffairFileBindRequest();
        request.setCompanyId(1L);
        request.setBusinessType("seal");
        request.setBusinessId(20L);
        request.setFileRelationId(500L);
        request.setFileCategory("application");
        return request;
    }

    private AffairFileUnbindRequest unbindRequest() {
        AffairFileUnbindRequest request = new AffairFileUnbindRequest();
        request.setCompanyId(1L);
        request.setBusinessType("SEAL");
        request.setBusinessId(20L);
        request.setFileRelationId(500L);
        return request;
    }

    private AffairFile file(long id, String relationStatus) {
        AffairFile file = new AffairFile();
        file.setId(id);
        file.setCompanyId(1L);
        file.setBusinessType(AffairHistoryConstants.BUSINESS_SEAL);
        file.setBusinessId(20L);
        file.setFileRelationId(500L);
        file.setFileCategory(AffairHistoryConstants.FILE_CATEGORY_APPLICATION);
        file.setIsCover(0);
        file.setRelationStatus(relationStatus);
        file.setCreatedBy(2L);
        return file;
    }

    // ---------------- 业务历史

    @Test
    void record_normalizesAndPersists() {
        when(txService.createHistory(any(AffairHistory.class))).thenReturn(70L);

        Long id = historyService.record(1L, "seal", 20L, "create", null, "{\"a\":1}", "  新申请  ", 2L);

        assertEquals(70L, id);
        ArgumentCaptor<AffairHistory> captor = ArgumentCaptor.forClass(AffairHistory.class);
        verify(txService).createHistory(captor.capture());
        AffairHistory saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(AffairHistoryConstants.BUSINESS_SEAL, saved.getBusinessType());
        assertEquals(20L, saved.getBusinessId());
        assertEquals(AffairHistoryConstants.CHANGE_CREATE, saved.getChangeType());
        assertNull(saved.getBeforeSnapshot());
        assertEquals("{\"a\":1}", saved.getAfterSnapshot());
        assertEquals("新申请", saved.getChangeReason());
        assertEquals(2L, saved.getOperatorId());
    }

    @Test
    void record_validatesRequiredFieldsAndLengths() {
        String longText = "a".repeat(60001);

        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> historyService.record(null, "SEAL", 20L, "CREATE", null, "{}", null, 2L));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        ServiceException exTypeBlank = assertThrows(ServiceException.class,
                () -> historyService.record(1L, " ", 20L, "CREATE", null, "{}", null, 2L));
        assertTrue(exTypeBlank.getMessage().contains("业务类型不能为空"));

        ServiceException exTypeInvalid = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "FOO", 20L, "CREATE", null, "{}", null, 2L));
        assertTrue(exTypeInvalid.getMessage().contains(
                "业务类型不正确，仅支持 SERVICE/MAIL/SEAL/INSPECTION/LOST_FOUND/CLAIM/OTHER"));

        ServiceException exBizId = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", null, "CREATE", null, "{}", null, 2L));
        assertTrue(exBizId.getMessage().contains("业务ID不能为空"));

        ServiceException exChangeBlank = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, " ", null, "{}", null, 2L));
        assertTrue(exChangeBlank.getMessage().contains("变更类型不能为空"));

        ServiceException exChangeInvalid = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "OPEN", null, "{}", null, 2L));
        assertTrue(exChangeInvalid.getMessage().contains(
                "变更类型不正确，仅支持 CREATE/UPDATE/SUBMIT/REVIEW/TRANSFER/CONFIRM/CANCEL/CLOSE"));

        ServiceException exAfterBlank = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "CREATE", null, "  ", null, 2L));
        assertTrue(exAfterBlank.getMessage().contains("变更后快照不能为空"));

        ServiceException exAfterLong = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "CREATE", null, longText, null, 2L));
        assertTrue(exAfterLong.getMessage().contains("变更后快照超长，最多 60000 字符"));

        ServiceException exBeforeLong = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "CREATE", longText, "{}", null, 2L));
        assertTrue(exBeforeLong.getMessage().contains("变更前快照超长，最多 60000 字符"));

        String longReason = "r".repeat(1001);
        ServiceException exReason = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "CREATE", null, "{}", longReason, 2L));
        assertTrue(exReason.getMessage().contains("变更原因超长，最多 1000 字符"));

        ServiceException exOperator = assertThrows(ServiceException.class,
                () -> historyService.record(1L, "SEAL", 20L, "CREATE", null, "{}", null, null));
        assertTrue(exOperator.getMessage().contains("操作人不能为空"));
        verify(txService, never()).createHistory(any());
    }

    @Test
    void detail_isolatesByCompanyAndMapsFields() {
        ServiceException exCompany = assertThrows(ServiceException.class, () -> historyService.detail(null, 70L));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        ServiceException exId = assertThrows(ServiceException.class, () -> historyService.detail(1L, null));
        assertTrue(exId.getMessage().contains("业务历史ID不能为空"));

        when(historyMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class, () -> historyService.detail(2L, 70L));
        assertTrue(exMissing.getMessage().contains("业务历史不存在或无权访问"));

        AffairHistory history = new AffairHistory();
        history.setId(70L);
        history.setCompanyId(1L);
        history.setBusinessType(AffairHistoryConstants.BUSINESS_SEAL);
        history.setBusinessId(20L);
        history.setChangeType(AffairHistoryConstants.CHANGE_UPDATE);
        history.setBeforeSnapshot("{\"v\":1}");
        history.setAfterSnapshot("{\"v\":2}");
        history.setChangeReason("修订");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        when(historyMapper.selectOne(any())).thenReturn(history);

        AffairHistoryVO vo = historyService.detail(1L, 70L);

        assertEquals("70", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals(AffairHistoryConstants.BUSINESS_SEAL, vo.getBusinessType());
        assertEquals("20", vo.getBusinessId());
        assertEquals(AffairHistoryConstants.CHANGE_UPDATE, vo.getChangeType());
        assertEquals("{\"v\":1}", vo.getBeforeSnapshot());
        assertEquals("{\"v\":2}", vo.getAfterSnapshot());
        assertEquals("修订", vo.getChangeReason());
        assertEquals("2", vo.getOperatorId());
        assertNotNull(vo.getOperatedAt());
    }

    @Test
    void page_validatesAndMapsRecords() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> historyService.page(null));
        assertTrue(exNull.getMessage().contains("查询条件不能为空"));

        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> historyService.page(new AffairHistoryQuery()));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        AffairHistoryQuery query = new AffairHistoryQuery();
        query.setCompanyId(1L);
        query.setBusinessType("seal");
        query.setChangeType("create");
        AffairHistory history = new AffairHistory();
        history.setId(70L);
        history.setCompanyId(1L);
        history.setBusinessType(AffairHistoryConstants.BUSINESS_SEAL);
        history.setBusinessId(20L);
        history.setChangeType(AffairHistoryConstants.CHANGE_CREATE);
        history.setAfterSnapshot("{}");
        history.setOperatorId(2L);
        history.setOperatedAt(LocalDateTime.of(2026, 12, 17, 10, 0));
        Page<AffairHistory> sourcePage = new Page<>(1L, 10L, 1L);
        sourcePage.setRecords(Collections.singletonList(history));
        doReturn(sourcePage).when(historyMapper).selectPage(any(), any());

        var result = historyService.page(query);

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        AffairHistoryVO vo = result.getRecords().get(0);
        assertEquals("70", vo.getId());
        assertEquals(AffairHistoryConstants.BUSINESS_SEAL, vo.getBusinessType());
        assertEquals("2", vo.getOperatorId());
    }

    // ---------------- 档案附件关联

    @Test
    void fileList_validatesAndReturnsActiveFiles() {
        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> fileService.list(null, "SEAL", 20L));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        ServiceException exType = assertThrows(ServiceException.class,
                () -> fileService.list(1L, " ", 20L));
        assertTrue(exType.getMessage().contains("业务类型不能为空"));

        ServiceException exBadType = assertThrows(ServiceException.class,
                () -> fileService.list(1L, "FOO", 20L));
        assertTrue(exBadType.getMessage().contains("业务类型不正确"));

        ServiceException exBizId = assertThrows(ServiceException.class,
                () -> fileService.list(1L, "SEAL", null));
        assertTrue(exBizId.getMessage().contains("业务ID不能为空"));

        when(fileMapper.selectList(any())).thenReturn(Collections.singletonList(
                file(90L, AffairHistoryConstants.RELATION_ACTIVE)));
        List<AffairFileVO> files = fileService.list(1L, "seal", 20L);
        assertEquals(1, files.size());
        assertEquals("90", files.get(0).getId());
        assertEquals("500", files.get(0).getFileRelationId());
        assertEquals(AffairHistoryConstants.FILE_CATEGORY_APPLICATION, files.get(0).getFileCategory());
        assertEquals(AffairHistoryConstants.RELATION_ACTIVE, files.get(0).getRelationStatus());
    }

    @Test
    void bind_validatesRequestAndCategory() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> fileService.bind(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        AffairFileBindRequest noCompany = bindRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class, () -> fileService.bind(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        AffairFileBindRequest badType = bindRequest();
        badType.setBusinessType("FOO");
        ServiceException exType = assertThrows(ServiceException.class, () -> fileService.bind(badType, "k"));
        assertTrue(exType.getMessage().contains("业务类型不正确"));

        AffairFileBindRequest noBizId = bindRequest();
        noBizId.setBusinessId(null);
        ServiceException exBizId = assertThrows(ServiceException.class, () -> fileService.bind(noBizId, "k"));
        assertTrue(exBizId.getMessage().contains("业务ID不能为空"));

        AffairFileBindRequest noRelation = bindRequest();
        noRelation.setFileRelationId(null);
        ServiceException exRelation = assertThrows(ServiceException.class,
                () -> fileService.bind(noRelation, "k"));
        assertTrue(exRelation.getMessage().contains("附件关系ID不能为空"));

        AffairFileBindRequest noCategory = bindRequest();
        noCategory.setFileCategory(" ");
        ServiceException exCategory = assertThrows(ServiceException.class,
                () -> fileService.bind(noCategory, "k"));
        assertTrue(exCategory.getMessage().contains("附件分类不能为空"));

        AffairFileBindRequest badCategory = bindRequest();
        badCategory.setFileCategory("VIDEO");
        ServiceException exBadCategory = assertThrows(ServiceException.class,
                () -> fileService.bind(badCategory, "k"));
        assertTrue(exBadCategory.getMessage().contains(
                "附件分类不正确，仅支持 APPLICATION/PROOF/PHOTO/REPORT/CONTRACT/OTHER"));

        AffairFileBindRequest badCover = bindRequest();
        badCover.setIsCover(2);
        ServiceException exCover = assertThrows(ServiceException.class, () -> fileService.bind(badCover, "k"));
        assertTrue(exCover.getMessage().contains("是否封面只能为 0 或 1"));
        verify(fileMapper, never()).selectOne(any());
        verify(txService, never()).createFile(any(), any(), any(), any());
    }

    @Test
    void bind_rejectsActiveDuplicate() {
        when(fileMapper.selectOne(any())).thenReturn(file(90L, AffairHistoryConstants.RELATION_ACTIVE));

        ServiceException ex = assertThrows(ServiceException.class, () -> fileService.bind(bindRequest(), "k"));

        assertTrue(ex.getMessage().contains("附件已绑定，请勿重复绑定"));
        verify(txService, never()).createFile(any(), any(), any(), any());
        verify(txService, never()).reactivateFile(any(), any(), any(), any(), any(), any());
    }

    @Test
    void bind_createsNewBinding() {
        when(fileMapper.selectOne(any())).thenReturn(null);
        when(txService.createFile(any(AffairFile.class), eq(operator), eq("k"), anyString())).thenReturn(90L);

        String result = fileService.bind(bindRequest(), "k");

        assertEquals("90", result);
        ArgumentCaptor<AffairFile> captor = ArgumentCaptor.forClass(AffairFile.class);
        verify(txService).createFile(captor.capture(), eq(operator), eq("k"), anyString());
        AffairFile saved = captor.getValue();
        assertEquals(1L, saved.getCompanyId());
        assertEquals(AffairHistoryConstants.BUSINESS_SEAL, saved.getBusinessType());
        assertEquals(20L, saved.getBusinessId());
        assertEquals(500L, saved.getFileRelationId());
        assertEquals(AffairHistoryConstants.FILE_CATEGORY_APPLICATION, saved.getFileCategory());
        assertEquals(0, saved.getIsCover());
        assertEquals(AffairHistoryConstants.RELATION_ACTIVE, saved.getRelationStatus());
        assertEquals(2L, saved.getCreatedBy());
    }

    @Test
    void bind_reactivatesInactiveBinding() {
        when(fileMapper.selectOne(any())).thenReturn(file(91L, AffairHistoryConstants.RELATION_INACTIVE));
        AffairFileBindRequest request = bindRequest();
        request.setFileCategory("proof");
        request.setIsCover(1);

        String result = fileService.bind(request, "k");

        assertEquals("91", result);
        ArgumentCaptor<AffairFile> captor = ArgumentCaptor.forClass(AffairFile.class);
        verify(txService).reactivateFile(eq(1L), eq(91L), captor.capture(), eq(operator), eq("k"), anyString());
        AffairFile target = captor.getValue();
        assertEquals(AffairHistoryConstants.FILE_CATEGORY_PROOF, target.getFileCategory());
        assertEquals(1, target.getIsCover());
        assertEquals(AffairHistoryConstants.RELATION_ACTIVE, target.getRelationStatus());
        verify(txService, never()).createFile(any(), any(), any(), any());
    }

    @Test
    void bind_idempotentReplayReturnsRecordedId() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(90L);

        assertEquals("90", fileService.bind(bindRequest(), "k"));

        verify(fileMapper, never()).selectOne(any());
        verify(txService, never()).createFile(any(), any(), any(), any());
        verify(txService, never()).reactivateFile(any(), any(), any(), any(), any(), any());
    }

    @Test
    void unbind_validatesAndGuards() {
        ServiceException exNull = assertThrows(ServiceException.class, () -> fileService.unbind(null, "k"));
        assertTrue(exNull.getMessage().contains("请求体不能为空"));

        AffairFileUnbindRequest noCompany = unbindRequest();
        noCompany.setCompanyId(null);
        ServiceException exCompany = assertThrows(ServiceException.class,
                () -> fileService.unbind(noCompany, "k"));
        assertTrue(exCompany.getMessage().contains("缺少公司ID"));

        when(fileMapper.selectOne(any())).thenReturn(null);
        ServiceException exMissing = assertThrows(ServiceException.class,
                () -> fileService.unbind(unbindRequest(), "k"));
        assertTrue(exMissing.getMessage().contains("附件关联不存在或已解绑"));

        when(fileMapper.selectOne(any())).thenReturn(file(91L, AffairHistoryConstants.RELATION_INACTIVE));
        ServiceException exInactive = assertThrows(ServiceException.class,
                () -> fileService.unbind(unbindRequest(), "k"));
        assertTrue(exInactive.getMessage().contains("附件关联不存在或已解绑"));
        verify(txService, never()).unbindFile(any(), any(), any(), any(), any());

        when(fileMapper.selectOne(any())).thenReturn(file(92L, AffairHistoryConstants.RELATION_ACTIVE));
        fileService.unbind(unbindRequest(), "k");
        verify(txService).unbindFile(eq(1L), eq(92L), eq(operator), eq("k"), anyString());
    }

    @Test
    void unbind_idempotentReplaySkipsLookup() {
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(1L);

        fileService.unbind(unbindRequest(), "k");

        verify(fileMapper, never()).selectOne(any());
        verify(txService, never()).unbindFile(any(), any(), any(), any(), any());
    }
}
