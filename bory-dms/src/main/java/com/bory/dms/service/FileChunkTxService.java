package com.bory.dms.service;

import java.util.Date;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.dms.domain.entity.SysFileUploadSession;
import com.bory.dms.domain.enums.UploadSessionStatus;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.dms.mapper.SysFileUploadSessionMapper;

/**
 * 分片上传会话状态迁移事务服务：所有状态推进均使用行锁与条件校验。
 */
@Service
public class FileChunkTxService
{
    private final SysFileUploadSessionMapper sessionMapper;

    public FileChunkTxService(SysFileUploadSessionMapper sessionMapper)
    {
        this.sessionMapper = sessionMapper;
    }

    private boolean isActive(String status)
    {
        return UploadSessionStatus.INITIALIZED.name().equals(status)
                || UploadSessionStatus.UPLOADING.name().equals(status)
                || UploadSessionStatus.FAILED.name().equals(status);
    }

    @Transactional(rollbackFor = Exception.class)
    public SysFileUploadSession beginCompleting(Long sessionId, Long companyId, Long userId, boolean admin, Date now)
    {
        SysFileUploadSession session = sessionMapper.selectForUpdate(sessionId, companyId);
        if (session == null)
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED, "上传会话不存在或已过期");
        }
        checkOwner(session, userId, admin);
        String status = session.getSessionStatus();
        if (UploadSessionStatus.COMPLETED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话已完成");
        }
        if (UploadSessionStatus.COMPLETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话正在合并");
        }
        if (UploadSessionStatus.EXPIRED.name().equals(status))
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED);
        }
        if (session.getExpireTime() != null && !session.getExpireTime().after(now))
        {
            sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.EXPIRED.name(),
                    session.getUploadedChunks());
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED);
        }
        sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.COMPLETING.name(),
                session.getUploadedChunks());
        session.setSessionStatus(UploadSessionStatus.COMPLETING.name());
        return session;
    }

    @Transactional(rollbackFor = Exception.class)
    public void markFailed(Long sessionId, Long companyId)
    {
        SysFileUploadSession session = sessionMapper.selectForUpdate(sessionId, companyId);
        if (session == null || !UploadSessionStatus.COMPLETING.name().equals(session.getSessionStatus()))
        {
            return;
        }
        sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.FAILED.name(),
                session.getUploadedChunks());
    }

    @Transactional(rollbackFor = Exception.class)
    public void markCompleted(Long sessionId, Long companyId)
    {
        SysFileUploadSession session = sessionMapper.selectForUpdate(sessionId, companyId);
        if (session == null || !UploadSessionStatus.COMPLETING.name().equals(session.getSessionStatus()))
        {
            return;
        }
        int totalChunks = session.getTotalChunks() == null ? 0 : session.getTotalChunks();
        sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.COMPLETED.name(), totalChunks);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markExpiredIfDue(Long sessionId, Long companyId, Date now)
    {
        SysFileUploadSession session = sessionMapper.selectForUpdate(sessionId, companyId);
        if (session == null || !isActive(session.getSessionStatus()))
        {
            return;
        }
        if (session.getExpireTime() != null && !session.getExpireTime().after(now))
        {
            sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.EXPIRED.name(),
                    session.getUploadedChunks());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public SysFileUploadSession cancel(Long sessionId, Long companyId, Long userId, boolean admin)
    {
        SysFileUploadSession session = sessionMapper.selectForUpdate(sessionId, companyId);
        if (session == null)
        {
            throw new FileException(FileErrorCode.UPLOAD_SESSION_EXPIRED, "上传会话不存在或已过期");
        }
        checkOwner(session, userId, admin);
        String status = session.getSessionStatus();
        if (UploadSessionStatus.COMPLETED.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话已完成，无法取消");
        }
        if (UploadSessionStatus.COMPLETING.name().equals(status))
        {
            throw new FileException(FileErrorCode.FILE_STATUS_NOT_ALLOWED, "上传会话正在合并，无法取消");
        }
        if (isActive(status))
        {
            sessionMapper.updateProgress(session.getId(), companyId, UploadSessionStatus.EXPIRED.name(),
                    session.getUploadedChunks());
            session.setSessionStatus(UploadSessionStatus.EXPIRED.name());
        }
        return session;
    }

    private void checkOwner(SysFileUploadSession session, Long userId, boolean admin)
    {
        if (admin)
        {
            return;
        }
        if (userId == null || !userId.equals(session.getUploadUserId()))
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "无权操作该上传会话");
        }
    }
}
