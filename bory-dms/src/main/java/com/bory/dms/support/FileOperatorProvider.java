package com.bory.dms.support;

import org.springframework.stereotype.Component;
import com.bory.dms.exception.FileErrorCode;
import com.bory.dms.exception.FileException;
import com.bory.common.utils.SecurityUtils;

/**
 * 从 Spring Security 上下文解析当前操作者。
 */
@Component
public class FileOperatorProvider
{
    public FileOperator current()
    {
        Long userId;
        try
        {
            userId = SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "未获取到登录用户");
        }
        if (userId == null)
        {
            throw new FileException(FileErrorCode.ACCESS_DENIED, "未获取到登录用户");
        }
        String username = null;
        try
        {
            username = SecurityUtils.getUsername();
        }
        catch (Exception ignored)
        {
            // 用户名仅用于展示与审计冗余
        }
        boolean admin = false;
        try
        {
            admin = SecurityUtils.isAdmin(userId);
        }
        catch (Exception ignored)
        {
            // 非管理员上下文时保持 false
        }
        return new FileOperator(userId, username, admin);
    }
}
