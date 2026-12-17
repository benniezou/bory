package com.bory.fms.support;

import com.bory.common.core.domain.entity.User;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;

import com.bory.fms.base.domain.FinanceBaseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
/**
 * FMS 操作人取值：与房内审计口径一致（账号维度 update_by，展示维度 update_by_name）。
 * <p>
 * 稀疏 {@code update(null, wrapper)} 不携带实体，MP 的 updateFill 不会触发，
 * 只能由调用方显式 set 这几列；无登录态（单测、定时任务）回落 system 而不是抛异常。
 */
public final class AuditSupport
{
    private static final Logger log = LoggerFactory.getLogger(AuditSupport.class);

    private static final String SYSTEM_OPERATOR = "system";

    private AuditSupport()
    {
    }

    /** 当前登录用户ID；无登录态返回 null */
    public static Long currentUserId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户ID失败，按空值处理", e);
            return null;
        }
    }

    public static String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录账号失败，操作人回退为 system", e);
            return SYSTEM_OPERATOR;
        }
    }

    public static String currentOperatorName()
    {
        try
        {
            User user = SecurityUtils.getLoginUser().getUser();
            if (user != null && StringUtils.isNotEmpty(user.getCnName()))
            {
                return user.getCnName();
            }
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户姓名失败，操作人姓名回退为 system", e);
            return SYSTEM_OPERATOR;
        }
    }

    /** 新建实体审计列兜底：createBy/updateBy/updateByName（updateByName 已声明 fill，这里只在为空时补） */
    public static void stampCreate(com.bory.fms.base.domain.FinanceBaseEntity entity)
    {
        String operator = currentOperator();
        if (StringUtils.isEmpty(entity.getCreateBy()))
        {
            entity.setCreateBy(operator);
        }
        if (StringUtils.isEmpty(entity.getUpdateBy()))
        {
            entity.setUpdateBy(operator);
        }
        if (StringUtils.isEmpty(entity.getUpdateByName()))
        {
            entity.setUpdateByName(currentOperatorName());
        }
    }

    /** 编辑实体审计列：updateBy/updateByName（version/update_time 由 MP 填充） */
    public static void stampUpdate(com.bory.fms.base.domain.FinanceBaseEntity entity)
    {
        entity.setUpdateBy(currentOperator());
        entity.setUpdateByName(currentOperatorName());
    }
}
