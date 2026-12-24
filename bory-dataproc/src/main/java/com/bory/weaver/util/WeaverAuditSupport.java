package com.bory.weaver.util;

import com.bory.common.utils.DateUtils;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import com.bory.weaver.domain.WeaverBaseEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Date;

/**
 * 审计列赋值。
 *
 * <p>全仓没有 MetaObjectHandler 实现，create_by / create_time / update_by / update_time
 * 一律由服务层显式赋值。取不到登录用户（定时任务、内部调用）时写 null，不伪造操作人。</p>
 *
 * @author bory
 */
public final class WeaverAuditSupport
{
    private static final Logger log = LoggerFactory.getLogger(WeaverAuditSupport.class);

    private WeaverAuditSupport() { }

    /** 新建：创建列与更新列同时落值 */
    public static void onCreate(WeaverBaseEntity entity)
    {
        Long operatorId = currentOperatorId();
        String operatorName = currentOperatorName();
        Date now = DateUtils.getNowDate();
        entity.setCreateBy(operatorId);
        entity.setCreateName(operatorName);
        entity.setGmtCreate(now);
        entity.setUpdateBy(operatorId);
        entity.setUpdateName(operatorName);
        entity.setGmtModified(now);
    }

    /** 修改：只动更新列 */
    public static void onUpdate(WeaverBaseEntity entity)
    {
        entity.setUpdateBy(currentOperatorId());
        entity.setUpdateName(currentOperatorName());
        entity.setGmtModified(DateUtils.getNowDate());
    }

    public static Long currentOperatorId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception ignore)
        {
            log.warn("获取当前登录用户ID失败，按无登录态处理", ignore);
            return null;
        }
    }

    public static String currentOperatorName()
    {
        try
        {
            String username = SecurityUtils.getUsername();
            return StringUtils.isNotEmpty(username) ? username : null;
        }
        catch (Exception ignore)
        {
            log.warn("获取当前登录用户名失败，按无操作人处理", ignore);
            return null;
        }
    }
}
