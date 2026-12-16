package com.bory.gad.base.file;

import com.bory.common.exception.ServiceException;
import com.bory.gad.base.BaseGuardTestBase;
import com.bory.gad.base.BaseTestSupport;
import com.bory.gad.base.file.constants.FileConstants;
import com.bory.gad.base.file.domain.GadFileRelation;
import com.bory.gad.base.file.dto.FileRelationBindRequest;
import com.bory.gad.base.file.dto.FileRelationItem;
import com.bory.gad.base.file.mapper.GadFileRelationMapper;
import com.bory.gad.base.file.service.impl.FileRelationServiceImpl;
import com.bory.gad.base.file.service.impl.FileRelationTxService;
import com.bory.gad.base.file.vo.FileRelationVO;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公共附件关系：绑定附件非空、同业务对象同文件同版本唯一、默认版本 1 与封面 0、
 * 解绑仅限 ACTIVE 且 CAS 置 INACTIVE、查询缺失拒绝。
 */
class FileRelationServiceImplGuardTest extends BaseGuardTestBase {

    private FileRelationTxService txService;

    private GadFileRelationMapper relationMapper;

    private IdempotencyGuard idempotencyGuard;

    private CompanyScopeResolver companyScopeResolver;

    private FileRelationServiceImpl service;

    @BeforeAll
    static void initTables() {
        BaseTestSupport.initTableInfo();
    }

    @BeforeEach
    void setUp() {
        txService = mock(FileRelationTxService.class);
        relationMapper = mock(GadFileRelationMapper.class);
        idempotencyGuard = mock(IdempotencyGuard.class);
        companyScopeResolver = mock(CompanyScopeResolver.class);
        service = new FileRelationServiceImpl(txService, relationMapper, idempotencyGuard,
                companyScopeResolver);
        when(idempotencyGuard.requireKey("k")).thenReturn("k");
        when(idempotencyGuard.findReplayResult(anyString(), anyString(), anyString())).thenReturn(null);
    }

    private FileRelationItem item(long fileId, String category, String name, Integer version, Integer isCover) {
        FileRelationItem item = new FileRelationItem();
        item.setFileId(fileId);
        item.setFileCategory(category);
        item.setFileName(name);
        item.setFileExtension("pdf");
        item.setMimeType("application/pdf");
        item.setFileSize(1024L);
        item.setFileVersion(version);
        item.setIsCover(isCover);
        return item;
    }

    private FileRelationBindRequest bindRequest(FileRelationItem... items) {
        FileRelationBindRequest request = new FileRelationBindRequest();
        request.setCompanyId(1L);
        request.setBusinessDomain("base");
        request.setBusinessType("GAD_CONTRACT");
        request.setBusinessId(88L);
        request.setFiles(Arrays.asList(items));
        return request;
    }

    private GadFileRelation relation(long id, String status) {
        GadFileRelation relation = new GadFileRelation();
        relation.setId(id);
        relation.setCompanyId(1L);
        relation.setBusinessDomain("base");
        relation.setBusinessType("GAD_CONTRACT");
        relation.setBusinessId(88L);
        relation.setFileId(9L);
        relation.setFileCategory("CONTRACT");
        relation.setFileName("合同.pdf");
        relation.setFileVersion(1);
        relation.setFileSize(1024L);
        relation.setIsCover(0);
        relation.setRelationStatus(status);
        return relation;
    }

    @Test
    void bind_rejectsMissingFiles() {
        FileRelationBindRequest request = bindRequest();
        request.setFiles(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> service.bind(request, "k"));

        assertTrue(ex.getMessage().contains("请至少绑定一个文件"));
        verify(txService, never()).bind(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void bind_rejectsDuplicateFileVersion() {
        when(relationMapper.selectCount(any())).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(item(9L, "CONTRACT", "合同.pdf", null, null)), "k"));

        assertTrue(ex.getMessage().contains("该业务对象已关联相同文件版本：fileId=9"));
        verify(txService, never()).bind(any(), any(), any(), anyString(), anyString());
    }

    @Test
    void bind_rejectsMissingFileCategory() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.bind(bindRequest(item(9L, "   ", "合同.pdf", null, null)), "k"));

        assertTrue(ex.getMessage().contains("附件分类不能为空"));
        verify(relationMapper, never()).selectCount(any());
    }

    @Test
    void bind_defaultsAndReturnsFirstId() {
        when(relationMapper.selectCount(any())).thenReturn(0L);
        when(txService.bind(eq(1L), anyList(), eq(operator), eq("k"), anyString())).thenReturn(100L);

        String result = service.bind(bindRequest(item(9L, "CONTRACT", "合同.pdf", null, null),
                item(10L, "ATTACHMENT", "附件.jpg", 2, 1)), "k");

        assertEquals("100", result);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<GadFileRelation>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(txService).bind(eq(1L), rowsCaptor.capture(), eq(operator), eq("k"), anyString());
        List<GadFileRelation> rows = rowsCaptor.getValue();
        assertEquals(2, rows.size());
        GadFileRelation first = rows.get(0);
        assertEquals(9L, first.getFileId());
        assertEquals(1, first.getFileVersion());
        assertEquals(0, first.getIsCover());
        assertEquals(FileConstants.STATUS_ACTIVE, first.getRelationStatus());
        assertEquals("CONTRACT", first.getFileCategory());
        assertEquals("合同.pdf", first.getFileName());
        assertEquals("pdf", first.getFileExtension());
        assertEquals("application/pdf", first.getMimeType());
        assertEquals(1024L, first.getFileSize());
        GadFileRelation second = rows.get(1);
        assertEquals(10L, second.getFileId());
        assertEquals(2, second.getFileVersion());
        assertEquals(1, second.getIsCover());
        assertEquals(FileConstants.STATUS_ACTIVE, second.getRelationStatus());
    }

    @Test
    void unbind_rejectsMissingRecord() {
        when(txService.selectInCompany(1L, 82L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.unbind(1L, 82L, "文件替换", "k"));

        assertTrue(ex.getMessage().contains("附件关联记录不存在或无权访问"));
        verify(txService, never()).unbind(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void unbind_rejectsInactiveRecord() {
        when(txService.selectInCompany(1L, 82L)).thenReturn(relation(82L, FileConstants.STATUS_INACTIVE));

        ServiceException ex = assertThrows(ServiceException.class, () -> service.unbind(1L, 82L, null, "k"));

        assertTrue(ex.getMessage().contains("仅有效状态的附件关联可解绑"));
        verify(txService, never()).unbind(any(), any(), any(), any(), any(), anyString(), anyString());
    }

    @Test
    void unbind_activeRowTransitionsToInactive() {
        GadFileRelation current = relation(82L, FileConstants.STATUS_ACTIVE);
        when(txService.selectInCompany(1L, 82L)).thenReturn(current);

        service.unbind(1L, 82L, "文件替换", "k");

        ArgumentCaptor<GadFileRelation> patchCaptor = ArgumentCaptor.forClass(GadFileRelation.class);
        verify(txService).unbind(eq(1L), eq(current), patchCaptor.capture(), eq("文件替换"), eq(operator),
                eq("k"), anyString());
        GadFileRelation patch = patchCaptor.getValue();
        assertEquals(FileConstants.STATUS_INACTIVE, patch.getRelationStatus());
        assertEquals(2L, patch.getUpdatedBy());
        assertNotNull(patch.getUpdatedAt());
    }

    @Test
    void detail_rejectsMissingRecordAndMapsExisting() {
        when(txService.selectInCompany(1L, 82L)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.detail(1L, 82L));

        assertTrue(ex.getMessage().contains("附件关联记录不存在或无权访问"));

        when(txService.selectInCompany(1L, 82L)).thenReturn(relation(82L, FileConstants.STATUS_ACTIVE));

        FileRelationVO vo = service.detail(1L, 82L);

        assertEquals("82", vo.getId());
        assertEquals("1", vo.getCompanyId());
        assertEquals("9", vo.getFileId());
        assertEquals("88", vo.getBusinessId());
        assertEquals("1024", vo.getFileSize());
        assertEquals(FileConstants.STATUS_ACTIVE, vo.getRelationStatus());
    }
}
