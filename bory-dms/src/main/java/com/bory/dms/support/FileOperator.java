package com.bory.dms.support;

/**
 * 操作者上下文。
 */
public class FileOperator
{
    private final Long userId;

    private final String username;

    private final boolean admin;

    public FileOperator(Long userId, String username, boolean admin)
    {
        this.userId = userId;
        this.username = username;
        this.admin = admin;
    }

    public static FileOperator system()
    {
        return new FileOperator(null, "system", true);
    }

    public Long getUserId()
    {
        return userId;
    }

    public String getUsername()
    {
        return username;
    }

    public boolean isAdmin()
    {
        return admin;
    }
}
