package com.bory.dms.domain.dto;

/**
 * 文件访问上下文（内部服务调用时的调用身份，不能仅凭 Java 调用绕过公司/用户/业务权限）。
 */
public class FileAccessContext
{
    private Long userId;

    private Long companyId;

    private boolean admin;

    public FileAccessContext()
    {
    }

    public FileAccessContext(Long userId, Long companyId, boolean admin)
    {
        this.userId = userId;
        this.companyId = companyId;
        this.admin = admin;
    }

    public Long getUserId()
    {
        return userId;
    }

    public void setUserId(Long userId)
    {
        this.userId = userId;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public boolean isAdmin()
    {
        return admin;
    }

    public void setAdmin(boolean admin)
    {
        this.admin = admin;
    }
}
