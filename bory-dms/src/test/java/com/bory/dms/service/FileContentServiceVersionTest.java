package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileBlob;
import com.bory.dms.domain.entity.SysFileVersion;
import com.bory.dms.domain.enums.BlobStatus;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileBlobMapper;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.storage.FileStorageProvider;
import com.bory.dms.storage.StorageMetadata;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 指定版本下载：锚点文件的六层鉴权不变，仅把读取的物理对象换成版本行指向的 blob。
 */
class FileContentServiceVersionTest
{
    private static final Long COMPANY_ID = 1L;

    private static final long FILE_ID = 100L;

    private static final long CURRENT_BLOB = 200L;

    private static final long HISTORY_BLOB = 201L;

    private static final long OPERATOR_ID = 9L;

    private static final String HISTORY_KEY = "dms/2026/12/history.txt";

    private final FileProperties properties = mock(FileProperties.class);

    private final FileOperatorProvider operatorProvider = mock(FileOperatorProvider.class);

    private final FileAccessService accessService = mock(FileAccessService.class);

    private final SysFileMapper fileMapper = mock(SysFileMapper.class);

    private final SysFileBlobMapper blobMapper = mock(SysFileBlobMapper.class);

    private final FileStorageProvider storageProvider = mock(FileStorageProvider.class);

    private final FileAuditService auditService = mock(FileAuditService.class);

    private final FileVersionService versionService = mock(FileVersionService.class);

    private final ByteArrayOutputStream sent = new ByteArrayOutputStream();

    @Test
    void downloadVersionServesTheVersionsBlobNotTheCurrentOne()
    {
        stubAccessibleAnchor();
        when(versionService.resolveForRead(FILE_ID, 1)).thenReturn(version(1, HISTORY_BLOB));
        when(blobMapper.selectByIdAndCompany(HISTORY_BLOB, COMPANY_ID)).thenReturn(blob(HISTORY_BLOB, HISTORY_KEY));
        when(storageProvider.getMetadata(HISTORY_KEY)).thenReturn(new StorageMetadata(HISTORY_KEY, true, 4L, 0L));
        when(storageProvider.get(HISTORY_KEY))
                .thenReturn(new ByteArrayInputStream("OLDN".getBytes(StandardCharsets.UTF_8)));

        HttpServletResponse response = response();
        service().downloadVersion(FILE_ID, 1, request(), response);

        assertArrayEquals("OLDN".getBytes(StandardCharsets.UTF_8), sent.toByteArray(), "应输出历史版内容");
        verify(blobMapper, never()).selectByIdAndCompany(CURRENT_BLOB, COMPANY_ID);
    }

    @Test
    void downloadVersionRequiresAnchorReadAccess()
    {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getCompanyId()).thenReturn(COMPANY_ID);
        when(operatorProvider.current()).thenReturn(new FileOperator(OPERATOR_ID, "tester", false));
        when(fileMapper.selectByIdAndCompany(FILE_ID, COMPANY_ID)).thenReturn(anchor());
        when(accessService.canAccess(any(SysFile.class), anyLong(), anyLong(), anyBoolean())).thenReturn(false);

        FileException error = assertThrows(FileException.class,
                () -> service().downloadVersion(FILE_ID, 1, request(), response()));

        assertEquals(FileErrorCode.ACCESS_DENIED, error.getErrorCode());
        verifyNoInteractions(storageProvider);
    }

    @Test
    void downloadVersionRejectsUnknownVersionBeforeTouchingResponse()
    {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getCompanyId()).thenReturn(COMPANY_ID);
        when(operatorProvider.current()).thenReturn(new FileOperator(OPERATOR_ID, "tester", false));
        when(fileMapper.selectByIdAndCompany(FILE_ID, COMPANY_ID)).thenReturn(anchor());
        when(accessService.canAccess(any(SysFile.class), anyLong(), anyLong(), anyBoolean())).thenReturn(true);
        when(versionService.resolveForRead(FILE_ID, 9))
                .thenThrow(new FileException(FileErrorCode.FILE_NOT_FOUND, "文件版本不存在"));

        FileException error = assertThrows(FileException.class,
                () -> service().downloadVersion(FILE_ID, 9, request(), response()));

        assertEquals(FileErrorCode.FILE_NOT_FOUND, error.getErrorCode());
        assertEquals(0, sent.size(), "版本行不存在时不应开始输出响应体");
        verifyNoInteractions(storageProvider);
    }

    private FileContentService service()
    {
        return new FileContentService(properties, operatorProvider, accessService, fileMapper, blobMapper,
                storageProvider, auditService, versionService);
    }

    private void stubAccessibleAnchor()
    {
        when(properties.isEnabled()).thenReturn(true);
        when(properties.getCompanyId()).thenReturn(COMPANY_ID);
        when(operatorProvider.current()).thenReturn(new FileOperator(OPERATOR_ID, "tester", false));
        when(fileMapper.selectByIdAndCompany(FILE_ID, COMPANY_ID)).thenReturn(anchor());
        when(accessService.canAccess(any(SysFile.class), anyLong(), anyLong(), anyBoolean())).thenReturn(true);
    }

    private SysFile anchor()
    {
        SysFile file = new SysFile();
        file.setId(FILE_ID);
        file.setCompanyId(COMPANY_ID);
        file.setBlobId(CURRENT_BLOB);
        file.setFileStatus(FileStatus.ACTIVE.name());
        file.setOriginalName("history.txt");
        file.setFileExt("txt");
        file.setContentType("text/plain");
        return file;
    }

    private SysFileVersion version(int versionNo, long blobId)
    {
        SysFileVersion version = new SysFileVersion();
        version.setFileId(FILE_ID);
        version.setCompanyId(COMPANY_ID);
        version.setVersionNo(versionNo);
        version.setBlobId(blobId);
        return version;
    }

    private SysFileBlob blob(long blobId, String storageKey)
    {
        SysFileBlob blob = new SysFileBlob();
        blob.setId(blobId);
        blob.setCompanyId(COMPANY_ID);
        blob.setStorageKey(storageKey);
        blob.setBlobStatus(BlobStatus.ACTIVE.name());
        return blob;
    }

    private HttpServletRequest request()
    {
        return mock(HttpServletRequest.class);
    }

    private HttpServletResponse response()
    {
        HttpServletResponse response = mock(HttpServletResponse.class);
        try
        {
            when(response.getOutputStream()).thenReturn(capturingStream());
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
        return response;
    }

    private ServletOutputStream capturingStream()
    {
        return new ServletOutputStream()
        {
            @Override
            public void write(int b)
            {
                sent.write(b);
            }

            @Override
            public void write(byte[] b, int off, int len)
            {
                sent.write(b, off, len);
            }

            @Override
            public boolean isReady()
            {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener listener)
            {
                // 测试用同步写出，无需异步写监听
            }
        };
    }
}
