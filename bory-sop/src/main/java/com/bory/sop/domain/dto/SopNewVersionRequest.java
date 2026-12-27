package com.bory.sop.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 新建/回退版本请求（ROLLBACK 不把 SUPERSEDED 改回，建新版本走审核发布，release_type=ROLLBACK）。
 */
public class SopNewVersionRequest
{

    /** 正常修订来源版本（可空） */
    private Long sourceVersionId;

    /** 回退内容依据的历史版本（与 source 拆分不混用） */
    private Long rollbackFromVersionId;

    /** 变更原因 */
    private String changeReason;

    /** 是否复制来源版本的步骤/媒体（缺省 true） */
    private Boolean copyContent;

    public Long getSourceVersionId()
    {
        return sourceVersionId;
    }

    public void setSourceVersionId(Long sourceVersionId)
    {
        this.sourceVersionId = sourceVersionId;
    }

    public Long getRollbackFromVersionId()
    {
        return rollbackFromVersionId;
    }

    public void setRollbackFromVersionId(Long rollbackFromVersionId)
    {
        this.rollbackFromVersionId = rollbackFromVersionId;
    }

    public String getChangeReason()
    {
        return changeReason;
    }

    public void setChangeReason(String changeReason)
    {
        this.changeReason = changeReason;
    }

    public Boolean getCopyContent()
    {
        return copyContent;
    }

    public void setCopyContent(Boolean copyContent)
    {
        this.copyContent = copyContent;
    }
}
