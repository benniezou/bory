package com.bory.dms.service;

import java.util.Collection;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import com.bory.dms.domain.dto.FileAccessContext;
import com.bory.dms.domain.dto.FileBindCommand;
import com.bory.dms.domain.dto.FileBusinessQuery;
import com.bory.dms.domain.dto.FileUnbindCommand;
import com.bory.dms.domain.dto.FileUploadCommand;
import com.bory.dms.domain.vo.FileAttachmentVO;
import com.bory.dms.domain.vo.FileBatchUploadResult;
import com.bory.dms.domain.vo.FileInfoVO;
import com.bory.dms.domain.vo.FileRelationRecordVO;
import com.bory.dms.domain.vo.FileRelationResult;
import com.bory.dms.domain.vo.FileUploadResult;
import com.bory.dms.domain.vo.FileVersionVO;

/**
 * 统一文件服务契约：业务模块通过该接口完成上传、绑定、解绑、查询与访问控制，不直接操作文件表。
 */
public interface DmsService
{
    FileUploadResult upload(FileUploadCommand command);

    FileBatchUploadResult batchUpload(List<MultipartFile> files, String uploadPurpose, String businessType,
            String attachmentType, Long directoryId);

    List<FileRelationResult> bind(FileBindCommand command);

    void unbind(FileUnbindCommand command);

    /**
     * 换版：新版本内容追加到锚点文件的版本链并移动内容指针，锚点 ID 与业务绑定保持不变。
     */
    List<FileVersionVO> replaceVersion(String fileId, String incomingFileId, String changeRemark);

    List<FileVersionVO> listVersions(String fileId);

    List<FileAttachmentVO> listByBusiness(FileBusinessQuery query);

    FileInfoVO getFileInfo(Long fileId);

    List<FileInfoVO> getBatchInfo(List<String> fileIds);

    boolean canAccess(Long fileId, FileAccessContext context);

    List<FileRelationRecordVO> getRelationsByIds(Collection<Long> relationIds);

    List<FileRelationRecordVO> getRelationsByBusiness(String businessType, Long businessId);
}
