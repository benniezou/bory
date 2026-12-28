package com.bory.dms.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 文件上传人员候选项（仅姓名与工号）。
 */
public class FileUploadUserVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    private String cnName;

    private String jobCode;

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }

    public String getCnName()
    {
        return cnName;
    }

    public void setCnName(String cnName)
    {
        this.cnName = cnName;
    }

    public String getJobCode()
    {
        return jobCode;
    }

    public void setJobCode(String jobCode)
    {
        this.jobCode = jobCode;
    }
}
