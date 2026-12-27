package com.bory.common.esop.port;

import java.io.Serializable;

/**
 * SOP 主档摘要（ESOP 匹配/展示所需的最小只读投影，字段口径对齐 sop_master）。
 *
 * @author bory
 * @date 2026-12-28
 */
public class SopMasterSummary implements Serializable
{
    private static final long serialVersionUID = 1L;

    private Long sopId;
    private String sopCode;
    private String sopName;
    /** ACTIVE/DISABLED/ARCHIVED（只表达文件停用，与版本状态不得互推） */
    private String status;
    private String riskLevel;
    /** 安全类指导标记（1=安全必需，常驻高亮） */
    private Integer safetyFlag;
    /** 责任部门（mes_esop_issue 处理人默认来源链） */
    private Long ownerUserId;
    /** 当前有效版本指针（展示口径；权威以版本状态+区间为准） */
    private Long currentEffectiveVersionId;

    public Long getSopId() { return sopId; }
    public void setSopId(Long sopId) { this.sopId = sopId; }

    public String getSopCode() { return sopCode; }
    public void setSopCode(String sopCode) { this.sopCode = sopCode; }

    public String getSopName() { return sopName; }
    public void setSopName(String sopName) { this.sopName = sopName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public Integer getSafetyFlag() { return safetyFlag; }
    public void setSafetyFlag(Integer safetyFlag) { this.safetyFlag = safetyFlag; }

    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }

    public Long getCurrentEffectiveVersionId() { return currentEffectiveVersionId; }
    public void setCurrentEffectiveVersionId(Long currentEffectiveVersionId) { this.currentEffectiveVersionId = currentEffectiveVersionId; }
}
