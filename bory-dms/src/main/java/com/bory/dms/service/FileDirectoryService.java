package com.bory.dms.service;

import java.util.List;
import com.bory.dms.domain.dto.DirectoryCreateRequest;
import com.bory.dms.domain.dto.DirectoryMoveRequest;
import com.bory.dms.domain.dto.DirectoryStatusRequest;
import com.bory.dms.domain.dto.DirectoryUpdateRequest;
import com.bory.dms.domain.entity.SysFileDirectory;
import com.bory.dms.domain.vo.FileDirectoryVO;

public interface FileDirectoryService
{
    List<FileDirectoryVO> tree(boolean includeDisabled);

    FileDirectoryVO detail(Long directoryId);

    FileDirectoryVO create(DirectoryCreateRequest request);

    FileDirectoryVO update(Long directoryId, DirectoryUpdateRequest request);

    void move(Long directoryId, DirectoryMoveRequest request);

    FileDirectoryVO changeStatus(Long directoryId, DirectoryStatusRequest request);

    void delete(Long directoryId);

    void ensureDefaultDirectories(Long companyId);

    SysFileDirectory getDefaultDirectory(Long companyId);

    SysFileDirectory requireUploadableDirectory(Long companyId, Long directoryId);

    SysFileDirectory resolveDirectoryForUpload(Long companyId, Long directoryId);
}
