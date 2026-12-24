package com.bory.web.core.audit;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.enums.BusinessStatus;
import com.bory.common.enums.BusinessType;
import com.bory.common.enums.OperatorType;
import com.bory.common.json.BoryJsonMasker;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.ServletUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.ip.IpUtils;
import com.bory.framework.aspectj.LogAspect;
import com.bory.framework.manager.AsyncManager;
import com.bory.framework.manager.factory.AsyncFactory;
import com.bory.system.domain.OperLog;

/**
 * 敏感明文访问审计
 * <p>
 * 明文开关类接口（客户/供应商联系人手机号、邮箱）放行时必须留可追溯的读审计：
 * 操作人、对象 id、字段集合、来源 IP、时间，统一落 sys_oper_log，
 * 供后续敏感读清单（BORY-12-0364）聚合。审计写入失败只记本地错误日志，
 * 不影响业务响应，与 LogAspect 的失败语义保持一致。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Component
public class SensitiveDataAudit
{
    private static final Logger log = LoggerFactory.getLogger(SensitiveDataAudit.class);

    /** 操作日志参数截断长度，与 LogAspect.PARAM_MAX_LENGTH 一致 */
    private static final int PARAM_MAX_LENGTH = 2000;

    /**
     * 记录一次敏感明文查看。
     *
     * @param title  操作标题（如「客户联系人明文查看」）
     * @param method 来源方法（类名.方法名()，与 @Log 的 method 列同格式）
     * @param params 审计参数（对象 id 与字段集合，禁止携带明文值）
     */
    public void recordPlaintextView(String title, String method, Map<String, Object> params)
    {
        try
        {
            OperLog operLog = new OperLog();
            operLog.setStatus(BusinessStatus.SUCCESS.ordinal());
            operLog.setOperIp(IpUtils.getIpAddr());
            operLog.setOperUrl(StringUtils.substring(ServletUtils.getRequest().getRequestURI(), 0, 255));
            LoginUser loginUser = SecurityUtils.getLoginUser();
            if (loginUser != null)
            {
                operLog.setOperName(loginUser.getUsername());
                User currentUser = loginUser.getUser();
                if (StringUtils.isNotNull(currentUser) && StringUtils.isNotNull(currentUser.getDept()))
                {
                    operLog.setDeptName(currentUser.getDept().getDeptName());
                }
            }
            operLog.setMethod(method);
            operLog.setRequestMethod(ServletUtils.getRequest().getMethod());
            operLog.setBusinessType(BusinessType.OTHER.ordinal());
            operLog.setOperatorType(OperatorType.MANAGE.ordinal());
            operLog.setTitle(title);
            // 与 LogAspect 同一张全局排除清单（fastjson2迁移 B2）：审计参数虽约定「禁止携带明文值」，
            // 仍按敏感命名兜底剔除，防止调用方误传明文字段
            operLog.setOperParam(StringUtils.substring(
                    BoryJsonMasker.toJsonMasked(params, LogAspect.EXCLUDE_PROPERTIES), 0, PARAM_MAX_LENGTH));
            operLog.setCostTime(0L);
            AsyncManager.me().execute(AsyncFactory.recordOper(operLog));
        }
        catch (Exception e)
        {
            log.error("敏感明文访问审计写入异常，title={}", title, e);
        }
    }
}
