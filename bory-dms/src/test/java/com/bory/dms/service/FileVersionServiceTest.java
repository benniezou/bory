package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileVersion;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.vo.FileVersionVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.mapper.SysFileVersionMapper;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 版本链写入语义：首次绑定补 v1、换版追加 MAX+1 并把 sys_file.blob_id 移到新版内容。
 */
class FileVersionServiceTest
{
    private static final Long COMPANY_ID = 1L;

    private static final long ANCHOR_ID = 100L;

    private static final long INCOMING_ID = 300L;

    private static final long ANCHOR_BLOB = 200L;

    private static final long INCOMING_BLOB = 400L;

    private static final long OPERATOR_ID = 9L;

    private final SysFileMapper fileMapper = mock(SysFileMapper.class);

    private final SysFileVersionMapper versionMapper = mock(SysFileVersionMapper.class);

    private final SysFileRelationMapper relationMapper = mock(SysFileRelationMapper.class);

    private final FileAuditService auditService = mock(FileAuditService.class);

    private final FileOperatorProvider operatorProvider = mock(FileOperatorProvider.class);

    private final FileAccessService accessService = mock(FileAccessService.class);

    // ---------- 基线 v1 ----------

    @Test
    void ensureBaselineWritesV1WithCurrentBlob()
    {
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(versionMapper.selectMaxVersionNo(ANCHOR_ID, COMPANY_ID)).thenReturn(null);
        when(operatorProvider.current()).thenReturn(operator());

        service().ensureBaseline(ANCHOR_ID, COMPANY_ID, OPERATOR_ID);

        SysFileVersion inserted = captureInserted();
        assertEquals(1, inserted.getVersionNo().intValue());
        assertEquals(ANCHOR_BLOB, inserted.getBlobId().longValue());
        assertEquals(ANCHOR_ID, inserted.getFileId().longValue());
        assertEquals(COMPANY_ID, inserted.getCompanyId().longValue());
        assertEquals(OPERATOR_ID, inserted.getUploadedBy().longValue());
        assertNotNull(inserted.getUploadedAt());
    }

    @Test
    void ensureBaselineSkipsFilesThatAlreadyHaveAChain()
    {
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(versionMapper.selectMaxVersionNo(ANCHOR_ID, COMPANY_ID)).thenReturn(3);

        service().ensureBaseline(ANCHOR_ID, COMPANY_ID, OPERATOR_ID);

        verify(versionMapper, never()).insert(any(SysFileVersion.class));
    }

    @Test
    void ensureBaselineIsNoOpWithoutOperatorIdentity()
    {
        service().ensureBaseline(ANCHOR_ID, COMPANY_ID, null);

        verify(versionMapper, never()).insert(any(SysFileVersion.class));
        verify(fileMapper, never()).selectForUpdate(anyLong(), anyLong());
    }

    // ---------- 换版 ----------

    @Test
    void replaceAppendsNextVersionAndMovesContentPointer()
    {
        stubReplaceHappyPath();

        List<FileVersionVO> versions = service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID),
                "供应商更换图纸");

        SysFileVersion inserted = captureInserted();
        assertEquals(2, inserted.getVersionNo().intValue());
        assertEquals(ANCHOR_ID, inserted.getFileId().longValue(), "版本行挂在锚点文件上，不随新文件迁移");
        assertEquals(INCOMING_BLOB, inserted.getBlobId().longValue(), "新版行必须指向新内容");
        assertEquals("供应商更换图纸", inserted.getChangeRemark());
        verify(fileMapper).updateBlobId(ANCHOR_ID, COMPANY_ID, INCOMING_BLOB);
        assertFalse(versions.isEmpty());
    }

    @Test
    void replaceCreatesBaselineWhenLegacyFileHasNoChain()
    {
        stubReplaceHappyPath();
        when(versionMapper.selectMaxVersionNo(ANCHOR_ID, COMPANY_ID)).thenReturn(null);

        service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null);

        List<SysFileVersion> rows = captureInsertedAll();
        assertEquals(2, rows.size(), "存量文件换版要先补 v1（旧内容），再追加 v2（新内容）");
        assertEquals(ANCHOR_BLOB, rows.get(0).getBlobId().longValue());
        assertEquals(1, rows.get(0).getVersionNo().intValue());
        assertEquals(INCOMING_BLOB, rows.get(1).getBlobId().longValue());
        assertEquals(2, rows.get(1).getVersionNo().intValue());
    }

    @Test
    void replaceRejectsWhenPointerUpdateDidNotApply()
    {
        stubReplaceHappyPath();
        when(fileMapper.updateBlobId(ANCHOR_ID, COMPANY_ID, INCOMING_BLOB)).thenReturn(0);

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.FILE_STATUS_NOT_ALLOWED, error.getErrorCode());
    }

    @Test
    void replaceRejectsSameFileAsNewVersion()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(ANCHOR_ID), null));

        assertEquals(FileErrorCode.FILE_STATUS_NOT_ALLOWED, error.getErrorCode());
        verify(versionMapper, never()).insert(any(SysFileVersion.class));
    }

    @Test
    void replaceRejectsIncomingFileThatIsAlreadyBound()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(fileMapper.selectForUpdate(INCOMING_ID, COMPANY_ID)).thenReturn(file(INCOMING_ID, INCOMING_BLOB,
                FileStatus.ACTIVE));
        when(relationMapper.countActiveByFileId(COMPANY_ID, INCOMING_ID)).thenReturn(1);

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.DUPLICATE_BIND, error.getErrorCode());
        verify(versionMapper, never()).insert(any(SysFileVersion.class));
    }

    @Test
    void replaceRejectsIncomingFileThatIsNotUploadableContent()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(fileMapper.selectForUpdate(INCOMING_ID, COMPANY_ID)).thenReturn(file(INCOMING_ID, INCOMING_BLOB,
                FileStatus.QUARANTINED));

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.FILE_STATUS_NOT_ALLOWED, error.getErrorCode());
    }

    @Test
    void replaceRejectsAnchorThatWasNeverBound()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.TEMPORARY));

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.FILE_STATUS_NOT_ALLOWED, error.getErrorCode());
    }

    @Test
    void replaceRejectsMissingAnchorFile()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(null);

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.FILE_NOT_FOUND, error.getErrorCode());
    }

    @Test
    void replaceRejectsIllegalIncomingId()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), "not-a-number", null));

        assertEquals(FileErrorCode.FILE_NOT_FOUND, error.getErrorCode());
    }

    @Test
    void replaceRejectsSystemOperatorWithoutUserId()
    {
        when(operatorProvider.current()).thenReturn(FileOperator.system());

        FileException error = assertThrows(FileException.class,
                () -> service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.ACCESS_DENIED, error.getErrorCode());
    }

    @Test
    void replaceRejectsWhenFileModuleDisabled()
    {
        FileProperties disabled = new FileProperties();
        disabled.setEnabled(false);

        FileException error = assertThrows(FileException.class,
                () -> new FileVersionService(disabled, fileMapper, versionMapper, relationMapper, operatorProvider,
                        accessService, auditService).replace(String.valueOf(ANCHOR_ID),
                        String.valueOf(INCOMING_ID), null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void replaceTruncatesChangeRemarkToColumnWidth()
    {
        stubReplaceHappyPath();
        String longRemark = "说".repeat(600);

        service().replace(String.valueOf(ANCHOR_ID), String.valueOf(INCOMING_ID), longRemark);

        assertEquals(500, captureInserted().getChangeRemark().length());
    }

    // ---------- 读取 ----------

    @Test
    void listMarksNewestVersionAsCurrent()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(accessService.canAccess(any(SysFile.class), anyLong(), anyLong(), anyBoolean())).thenReturn(true);
        when(fileMapper.selectByIdAndCompany(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(versionMapper.selectByFileId(ANCHOR_ID, COMPANY_ID))
                .thenReturn(List.of(version(2, INCOMING_BLOB), version(1, ANCHOR_BLOB)));

        List<FileVersionVO> versions = service().listVersions(String.valueOf(ANCHOR_ID));

        assertEquals(2, versions.size());
        assertTrue(versions.get(0).isCurrent());
        assertEquals(2, versions.get(0).getVersionNo().intValue());
        assertFalse(versions.get(1).isCurrent());
        assertEquals(1, versions.get(1).getVersionNo().intValue());
    }

    @Test
    void listRejectsFileWithoutReadAccess()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectByIdAndCompany(ANCHOR_ID, COMPANY_ID)).thenReturn(null);

        FileException error = assertThrows(FileException.class,
                () -> service().listVersions(String.valueOf(ANCHOR_ID)));

        assertEquals(FileErrorCode.FILE_NOT_FOUND, error.getErrorCode());
    }

    @Test
    void resolveForReadReturnsStoredVersionBlob()
    {
        when(versionMapper.selectByFileIdAndVersionNo(ANCHOR_ID, COMPANY_ID, 1))
                .thenReturn(version(1, ANCHOR_BLOB));

        SysFileVersion resolved = service().resolveForRead(ANCHOR_ID, 1);

        assertEquals(ANCHOR_BLOB, resolved.getBlobId().longValue());
    }

    @Test
    void resolveForReadRejectsUnknownVersion()
    {
        when(versionMapper.selectByFileIdAndVersionNo(ANCHOR_ID, COMPANY_ID, 9)).thenReturn(null);

        FileException error = assertThrows(FileException.class, () -> service().resolveForRead(ANCHOR_ID, 9));

        assertEquals(FileErrorCode.FILE_NOT_FOUND, error.getErrorCode());
    }

    // ---------- 夹具 ----------

    private void stubReplaceHappyPath()
    {
        when(operatorProvider.current()).thenReturn(operator());
        when(fileMapper.selectForUpdate(ANCHOR_ID, COMPANY_ID)).thenReturn(file(ANCHOR_ID, ANCHOR_BLOB,
                FileStatus.ACTIVE));
        when(fileMapper.selectForUpdate(INCOMING_ID, COMPANY_ID)).thenReturn(file(INCOMING_ID, INCOMING_BLOB,
                FileStatus.TEMPORARY));
        when(versionMapper.selectMaxVersionNo(ANCHOR_ID, COMPANY_ID)).thenReturn(1);
        when(fileMapper.updateBlobId(ANCHOR_ID, COMPANY_ID, INCOMING_BLOB)).thenReturn(1);
        when(versionMapper.selectByFileId(ANCHOR_ID, COMPANY_ID)).thenReturn(List.of(version(2, INCOMING_BLOB)));
    }

    private FileVersionService service()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(true);
        return new FileVersionService(properties, fileMapper, versionMapper, relationMapper, operatorProvider,
                accessService, auditService);
    }

    private FileOperator operator()
    {
        return new FileOperator(OPERATOR_ID, "tester", false);
    }

    private SysFile file(long id, long blobId, FileStatus status)
    {
        SysFile file = new SysFile();
        file.setId(id);
        file.setCompanyId(COMPANY_ID);
        file.setBlobId(blobId);
        file.setFileStatus(status.name());
        file.setUploadUserId(OPERATOR_ID);
        return file;
    }

    private SysFileVersion version(int versionNo, long blobId)
    {
        SysFileVersion version = new SysFileVersion();
        version.setId((long) versionNo);
        version.setCompanyId(COMPANY_ID);
        version.setFileId(ANCHOR_ID);
        version.setVersionNo(versionNo);
        version.setBlobId(blobId);
        version.setUploadedBy(OPERATOR_ID);
        version.setUploadedAt(new Date());
        return version;
    }

    private SysFileVersion captureInserted()
    {
        return captureInsertedAll().get(0);
    }

    private List<SysFileVersion> captureInsertedAll()
    {
        ArgumentCaptor<SysFileVersion> captor = ArgumentCaptor.forClass(SysFileVersion.class);
        verify(versionMapper, atLeastOnce()).insert(captor.capture());
        return captor.getAllValues();
    }

}
