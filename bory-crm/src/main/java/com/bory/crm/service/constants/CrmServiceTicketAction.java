package com.bory.crm.service.constants;

import java.util.Set;
import com.bory.common.exception.ServiceException;

/**
 * CRM-07 客户服务单显式状态机：每个动作声明允许的来源状态与目标状态。
 *
 * <p>状态流转：
 * <ul>
 *   <li>受理：PENDING -&gt; ACCEPTED</li>
 *   <li>分派：ACCEPTED/ASSIGNED/PROCESSING/WAITING_CUSTOMER/WAITING_INTERNAL -&gt; ASSIGNED</li>
 *   <li>处理记录：ACCEPTED/ASSIGNED/PROCESSING/WAITING_CUSTOMER/WAITING_INTERNAL -&gt; PROCESSING</li>
 *   <li>解决：ACCEPTED/ASSIGNED/PROCESSING/WAITING_CUSTOMER/WAITING_INTERNAL -&gt; RESOLVED</li>
 *   <li>关闭：RESOLVED/WAITING_CUSTOMER -&gt; CLOSED</li>
 *   <li>重新打开：RESOLVED/CLOSED -&gt; PROCESSING</li>
 *   <li>客户反馈：RESOLVED/WAITING_CUSTOMER/CLOSED -&gt; 由确认结果决定（已关闭保持 CLOSED，确认解决回 RESOLVED，未确认转 WAITING_CUSTOMER）</li>
 * </ul>
 */
public enum CrmServiceTicketAction
{
    ACCEPT("受理", "ACCEPTED", Set.of("PENDING")),
    ASSIGN("分派", "ASSIGNED", Set.of("ACCEPTED", "ASSIGNED", "PROCESSING", "WAITING_CUSTOMER", "WAITING_INTERNAL")),
    PROCESS("新增处理记录", "PROCESSING", Set.of("ACCEPTED", "ASSIGNED", "PROCESSING", "WAITING_CUSTOMER",
            "WAITING_INTERNAL")),
    RESOLVE("提交处理结果", "RESOLVED", Set.of("ACCEPTED", "ASSIGNED", "PROCESSING", "WAITING_CUSTOMER",
            "WAITING_INTERNAL")),
    CLOSE("关闭", "CLOSED", Set.of("RESOLVED", "WAITING_CUSTOMER")),
    REOPEN("重新打开", "PROCESSING", Set.of("RESOLVED", "CLOSED")),
    FEEDBACK("记录客户反馈", null, Set.of("RESOLVED", "WAITING_CUSTOMER", "CLOSED"));

    private final String label;
    private final String targetStatus;
    private final Set<String> allowedFrom;

    CrmServiceTicketAction(String label, String targetStatus, Set<String> allowedFrom)
    {
        this.label = label;
        this.targetStatus = targetStatus;
        this.allowedFrom = allowedFrom;
    }

    public String getLabel()
    {
        return label;
    }

    public String getTargetStatus()
    {
        return targetStatus;
    }

    public Set<String> getAllowedFrom()
    {
        return allowedFrom;
    }

    public boolean allows(String currentStatus)
    {
        return currentStatus != null && allowedFrom.contains(currentStatus);
    }

    /**
     * 校验来源状态并返回固定目标状态；客户反馈的目标状态由业务确认结果决定，需单独处理。
     */
    public String requireNextStatus(String currentStatus)
    {
        if (!allows(currentStatus))
        {
            throw new ServiceException("当前服务单状态不允许" + label);
        }
        if (targetStatus == null)
        {
            throw new ServiceException("当前动作目标状态需由业务结果确定");
        }
        return targetStatus;
    }

    /**
     * 仅校验来源状态（用于目标状态动态计算的动作，如客户反馈）。
     */
    public void requireSourceStatus(String currentStatus)
    {
        if (!allows(currentStatus))
        {
            throw new ServiceException("当前服务单状态不允许" + label);
        }
    }
}
