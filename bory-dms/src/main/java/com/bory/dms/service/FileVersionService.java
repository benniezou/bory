package com.bory.dms.service;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dms.config.FileProperties;
import com.bory.dms.domain.entity.SysFile;
import com.bory.dms.domain.entity.SysFileVersion;
import com.bory.dms.domain.enums.FileStatus;
import com.bory.dms.domain.enums.OperationType;
import com.bory.dms.domain.vo.FileVersionVO;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileMapper;
import com.bory.dms.mapper.SysFileRelationMapper;
import com.bory.dms.mapper.SysFileVersionMapper;
import com.bory.dms.support.FileIdUtils;
import com.bory.dms.support.FileOperator;
import com.bory.dms.support.FileOperatorProvider;

/**
 * 文件版本链服务：首次绑定补基线版，换版追加新版并把 sys_file.blob_id 移到新内容；
 * 版本行同时是回收豁免依据（见 FileVersionRecycleGuardTest）。
 */
@Service
public class FileVersionService
{
    private static final int MAX_REMARK_LENGTH = 500;

    private final FileProperties properties;

    private final SysFileMapper fileMapper;

    private final SysFileVersionMapper versionMapper;

    private final SysFileRelationMapper relationMapper;

    private final FileOperatorProvider operatorProvider;

    private final FileAccessService accessService;

    private final FileAuditService auditService;

    public FileVersionService(FileProperties properties, SysFileMapper fileMapper,
            SysFileVersionMapper versionMapper, SysFileRelationMapper relationMapper,
            FileOperatorProvider operatorProvider, FileAccessService accessService, FileAuditService auditService)
    {
        this.properties = properties;
        this.fileMapper = fileMapper;
        this.versionMapper = versionMapper;
        this.relationMapper = relationMapper;
        this.operatorProvider = operatorProvider;
        this.accessService = accessService;
        this.auditService = auditService;
    }

    /**
     * 基线版补写：仅在版本链为空时写入 v1，内容由调用方（绑定事务）保证已落到 sys_file.blob_id。
     */
    @Transactional(rollbackFor = Exception.class)
    public void ensureBaseline(Long fileId, Long companyId, Long operatorId)
    {
        if (fileId == null || operatorId == null)
        {
            return;
        }
        if (versionMapper.selectMaxVersionNo(fileId, companyId) != null)
        {
            return;
        }
        SysFile file = fileMapper.selectForUpdate(fileId, companyId);
        if (file == null || file.getBlobId() == null)
        {
            return;
        }
        append(fileId, companyId, 1, file.getBlobId(), "首次绑定基线版", operatorId, new Date());
    }

    /**
     * 换版：incomingFileId 指向的内容成为锚点文件的下一个版本，锚点 ID 与业务绑定关系保持不变。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<FileVersionVO> replace(String fileId, String incomingFileId, String changeRemark)
    {
        requireEnabled();
        FileOperator operator = operatorProvider.current();
        Long operatorId = operator == null ? null : operator.getUserId();
        if (operatorId == null)
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "换版需要登录用户身份");
        }
        Long companyId = properties.getCompanyId();
        Long anchorId = FileIdUtils.parseLong(fileId);
        SysFile anchor = anchorId == null ? null : fileMapper.selectForUpdate(anchorId, companyId);
        if (anchor == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND, "版本锚点文件不存在");
        }
        if (!FileStatus.ACTIVE.name().equals(anchor.getFileStatus()))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "仅已生效文件可以换版");
        }
        Long incomingId = FileIdUtils.parseLong(incomingFileId);
        if (incomingId == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND, "新版本文件不存在");
        }
        if (incomingId.equals(anchor.getId()))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "不能用同一文件换版");
        }
        SysFile incoming = fileMapper.selectForUpdate(incomingId, companyId);
        if (incoming == null || incoming.getBlobId() == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND, "新版本文件不存在");
        }
        String incomingStatus = incoming.getFileStatus();
        if (!FileStatus.ACTIVE.name().equals(incomingStatus) && !FileStatus.TEMPORARY.name().equals(incomingStatus))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "新版本文件状态不允许换版");
        }
        if (relationMapper.countActiveByFileId(companyId, incomingId) > 0)
        {
            throw new FileException(FileErrorCode.DUPLICATE_BIND, "新版本文件已绑定业务，请先解绑");
        }

        Date now = new Date();
        Integer latest = versionMapper.selectMaxVersionNo(anchor.getId(), companyId);
        if (latest == null)
        {
            append(anchor.getId(), companyId, 1, anchor.getBlobId(), "换版前补建基线版", operatorId, now);
            latest = 1;
        }
        append(anchor.getId(), companyId, latest + 1, incoming.getBlobId(),
                FileIdUtils.truncate(changeRemark, MAX_REMARK_LENGTH), operatorId, now);
        if (fileMapper.updateBlobId(anchor.getId(), companyId, incoming.getBlobId()) != 1)
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "文件状态已变更，换版失败");
        }
        auditService.success(OperationType.UPLOAD, companyId, anchor.getId(), incoming.getBlobId(), null, operatorId);
        return toVersions(versionMapper.selectByFileId(anchor.getId(), companyId));
    }

    public List<FileVersionVO> listVersions(String fileId)
    {
        requireEnabled();
        Long companyId = properties.getCompanyId();
        Long anchorId = FileIdUtils.parseLong(fileId);
        SysFile file = anchorId == null ? null : fileMapper.selectByIdAndCompany(anchorId, companyId);
        if (file == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND);
        }
        FileOperator operator = operatorProvider.current();
        if (!accessService.canAccess(file, operator.getUserId(), companyId, operator.isAdmin()))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED);
        }
        return toVersions(versionMapper.selectByFileId(file.getId(), companyId));
    }

    /**
     * 读取指定版本指向的物理对象：锚点文件的鉴权由调用方完成，此处只负责定位版本行。
     */
    public SysFileVersion resolveForRead(Long fileId, Integer versionNo)
    {
        SysFileVersion version = versionMapper.selectByFileIdAndVersionNo(fileId, properties.getCompanyId(), versionNo);
        if (version == null)
        {
            throw new FileException(FileErrorCode.FILE_NOT_FOUND, "文件版本不存在");
        }
        return version;
    }

    private void append(Long fileId, Long companyId, int versionNo, Long blobId, String remark, Long operatorId,
            Date now)
    {
        SysFileVersion version = new SysFileVersion();
        version.setCompanyId(companyId);
        version.setFileId(fileId);
        version.setVersionNo(versionNo);
        version.setBlobId(blobId);
        version.setChangeRemark(remark);
        version.setUploadedBy(operatorId);
        version.setUploadedAt(now);
        version.setCreateTime(now);
        version.setUpdateTime(now);
        versionMapper.insert(version);
    }

    private List<FileVersionVO> toVersions(List<SysFileVersion> rows)
    {
        List<FileVersionVO> versions = new ArrayList<>();
        if (rows == null)
        {
            return versions;
        }
        for (int i = 0; i < rows.size(); i++)
        {
            SysFileVersion row = rows.get(i);
            FileVersionVO vo = new FileVersionVO();
            vo.setVersionNo(row.getVersionNo());
            vo.setChangeRemark(row.getChangeRemark());
            vo.setUploadedBy(row.getUploadedBy());
            vo.setUploadedAt(row.getUploadedAt());
            vo.setCurrent(i == 0);
            versions.add(vo);
        }
        return versions;
    }

    private void requireEnabled()
    {
        if (!properties.isEnabled())
        {
            throw new FileException(FileErrorCode.FILE_DISABLED);
        }
    }
}
