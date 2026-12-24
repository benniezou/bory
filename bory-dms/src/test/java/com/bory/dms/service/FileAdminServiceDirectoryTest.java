package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.dto.FileMoveRequest;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;

class FileAdminServiceDirectoryTest
{
    private FileProperties properties;

    private SysFileMapper fileMapper;

    private SysFileBlobMapper blobMapper;

    private SysFileRelationMapper relationMapper;

    private FileDirectoryService directoryService;

    private FileAdminService service;

    @BeforeEach
    void setUp()
    {
        properties = new FileProperties();
        properties.setCompanyId(1L);
        fileMapper = mock(SysFileMapper.class);
        blobMapper = mock(SysFileBlobMapper.class);
        relationMapper = mock(SysFileRelationMapper.class);
        directoryService = mock(FileDirectoryService.class);
        service = new FileAdminService(properties, null, fileMapper, blobMapper, relationMapper, null, null, null, null,
                null, directoryService);
    }

    @Test
    void moveFileRejectsBlankTargetDirectory()
    {
        FileMoveRequest request = new FileMoveRequest();

        FileException ex = assertThrows(FileException.class, () -> service.moveFile(100L, request));

        assertEquals(FileErrorCode.FILE_VALIDATION_FAILED, ex.getErrorCode());
        verifyNoInteractions(fileMapper);
    }

    @Test
    void moveFileRejectsDeletedFile()
    {
        SysFile file = file(100L, 10L, "DELETED");
        when(fileMapper.selectForUpdate(100L, 1L)).thenReturn(file);
        FileMoveRequest request = moveRequest(20L);

        FileException ex = assertThrows(FileException.class, () -> service.moveFile(100L, request));

        assertEquals(FileErrorCode.FILE_STATUS_NOT_ALLOWED, ex.getErrorCode());
        verifyNoInteractions(directoryService);
        verify(fileMapper, never()).updateDirectory(anyLong(), anyLong(), anyLong(), any(Date.class));
    }

    @Test
    void moveFileSameDirectoryIsIdempotent()
    {
        SysFile file = file(100L, 10L, "ACTIVE");
        SysFileDirectory target = directory(10L);
        when(fileMapper.selectForUpdate(100L, 1L)).thenReturn(file);
        when(directoryService.requireUploadableDirectory(1L, 10L)).thenReturn(target);

        service.moveFile(100L, moveRequest(10L));

        verify(fileMapper, never()).updateDirectory(anyLong(), anyLong(), anyLong(), any(Date.class));
        verifyNoInteractions(relationMapper, blobMapper);
    }

    @Test
    void moveFileUpdatesDirectoryWithoutTouchingRelationsOrBlobs()
    {
        SysFile file = file(100L, 10L, "ACTIVE");
        SysFileDirectory target = directory(20L);
        when(fileMapper.selectForUpdate(100L, 1L)).thenReturn(file);
        when(directoryService.requireUploadableDirectory(1L, 20L)).thenReturn(target);
        when(fileMapper.updateDirectory(eq(100L), eq(1L), eq(20L), any(Date.class))).thenReturn(1);

        service.moveFile(100L, moveRequest(20L));

        verify(fileMapper).updateDirectory(eq(100L), eq(1L), eq(20L), any(Date.class));
        verifyNoInteractions(relationMapper, blobMapper);
    }

    @Test
    void moveFileRejectsDisabledTargetDirectory()
    {
        SysFile file = file(100L, 10L, "ACTIVE");
        when(fileMapper.selectForUpdate(100L, 1L)).thenReturn(file);
        when(directoryService.requireUploadableDirectory(1L, 20L))
                .thenThrow(new FileException(FileErrorCode.DIRECTORY_DISABLED));

        FileException ex = assertThrows(FileException.class, () -> service.moveFile(100L, moveRequest(20L)));

        assertEquals(FileErrorCode.DIRECTORY_DISABLED, ex.getErrorCode());
        verify(fileMapper, never()).updateDirectory(anyLong(), anyLong(), anyLong(), any(Date.class));
    }

    private FileMoveRequest moveRequest(Long directoryId)
    {
        FileMoveRequest request = new FileMoveRequest();
        request.setDirectoryId(directoryId);
        return request;
    }

    private SysFile file(long id, long directoryId, String status)
    {
        SysFile file = new SysFile();
        file.setId(id);
        file.setCompanyId(1L);
        file.setDirectoryId(directoryId);
        file.setFileStatus(status);
        return file;
    }

    private SysFileDirectory directory(long id)
    {
        SysFileDirectory dir = new SysFileDirectory();
        dir.setId(id);
        dir.setCompanyId(1L);
        dir.setStatus("ENABLED");
        dir.setDelFlag("0");
        return dir;
    }
}
