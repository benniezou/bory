package com.bory.dms.domain.dto;

import java.util.List;

/**
 * 文件解绑命令。
 */
public class FileUnbindCommand
{
    private List<String> relationIds;

    private String reason;

    public List<String> getRelationIds()
    {
        return relationIds;
    }

    public void setRelationIds(List<String> relationIds)
    {
        this.relationIds = relationIds;
    }

    public String getReason()
    {
        return reason;
    }

    public void setReason(String reason)
    {
        this.reason = reason;
    }
}
