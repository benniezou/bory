package com.bory.dms.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

import com.bory.dms.config.FileProperties;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.storage.DisabledFileStorageProvider;

/**
 * 禁用态契约：bory.file.enabled=false 时上传、分片与下载入口必须统一拒绝，不得残留半启用行为。
 */
class DisabledFileServiceContractTest
{
    private FileProperties disabledProperties()
    {
        FileProperties properties = new FileProperties();
        properties.setEnabled(false);
        return properties;
    }

    @Test
    void uploadRejectsWhenFileModuleDisabled()
    {
        FileUploadService service = new FileUploadService(disabledProperties(), null, null,
                new DisabledFileStorageProvider(), null, null, null, null, null);

        FileException error = assertThrows(FileException.class, () -> service.upload(null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void batchUploadRejectsWhenFileModuleDisabled()
    {
        FileUploadService service = new FileUploadService(disabledProperties(), null, null,
                new DisabledFileStorageProvider(), null, null, null, null, null);
        List<MultipartFile> files = List.of(mock(MultipartFile.class));

        FileException error = assertThrows(FileException.class,
                () -> service.batchUpload(files, null, null, null, null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void storeValidatedFileRejectsWhenFileModuleDisabled()
    {
        FileUploadService service = new FileUploadService(disabledProperties(), null, null,
                new DisabledFileStorageProvider(), null, null, null, null, null);

        FileException error = assertThrows(FileException.class,
                () -> service.storeValidatedFile(null, Path.of("temp.bin"), 1L, 1L, null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void contentDownloadRejectsWhenFileModuleDisabled()
    {
        FileContentService service = new FileContentService(disabledProperties(), null, null, null, null,
                new DisabledFileStorageProvider(), null, null);

        FileException error = assertThrows(FileException.class, () -> service.download(1L, null, null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }

    @Test
    void chunkInitRejectsWhenFileModuleDisabled()
    {
        FileChunkUploadService service = new FileChunkUploadService(disabledProperties(), null, null, null,
                new DisabledFileStorageProvider(), null, null, null, null);

        FileException error = assertThrows(FileException.class, () -> service.init(null));

        assertEquals(FileErrorCode.FILE_DISABLED, error.getErrorCode());
    }
}
