package com.bory.fms.asset.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.core.domain.entity.User;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;

/**
 * 稀疏 update 的审计列取值工具。
 * <p>
 * 与 {@code BoryMetaObjectHandler} 同源：账号维度取 {@code SecurityUtils.getUsername()}，
 * 展示维度优先 {@code User.cnName}、回落登录名；无登录态（定时任务、单测）回落 {@code system}，
 * 不抛异常——稀疏 {@code update(null, wrapper)} 不携带实体，MP 的 updateFill 不会触发，
 * 只能由调用方显式 set 这三列。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public final class AssetAuditSupport
{
    private static final Logger log = LoggerFactory.getLogger(AssetAuditSupport.class);
    /** 无登录态时的操作人（与 BoryMetaObjectHandler.SYSTEM_OPERATOR 保持一致） */
    private static final String SYSTEM_OPERATOR = "system";

    private AssetAuditSupport()
    {
    }

    /** 账号维度的操作人（update_by） */
    public static String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("AssetAuditSupport.currentOperator 获取当前登录用户名失败，按无登录态处理", e);
            return SYSTEM_OPERATOR;
        }
    }

    /** 当前登录用户ID；无登录态（定时任务、单测）返回 null，由调用方决定是否容忍 */
    public static Long currentUserId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            log.warn("AssetAuditSupport.currentUserId 获取当前登录用户ID失败，按无登录态返回 null", e);
            return null;
        }
    }

    /** 展示维度的操作人姓名（update_by_name）：cnName → 登录名 → system */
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
            log.warn("AssetAuditSupport.currentOperatorName 获取当前展示操作人失败，回落系统操作人", e);
            return SYSTEM_OPERATOR;
        }
    }
}
