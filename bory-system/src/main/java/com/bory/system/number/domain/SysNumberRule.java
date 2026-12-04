package com.bory.system.number.domain;

import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 统一业务编码规则 sys_number_rule
 * <p>
 * 同一 rule_code 允许多个版本行；同一时刻只有一个 status=1（启用）版本参与取号。
 * 发布新版本 = 新增一行 version+1，旧版本置 2（停用）且不可再修改（历史单据溯源用）。
 *
 * @author bory
 */
@TableName("sys_number_rule")
public class SysNumberRule extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 id，按字符串下发防 JS 精度丢失） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 规则唯一标识 */
    private String ruleCode;

    /** 规则名称 */
    private String ruleName;

    /** 业务类型，如 PURCHASE_ORDER */
    private String businessType;

    /** 规则版本 */
    private Integer version;

    /** 匹配优先级，数字越小优先级越高 */
    private Integer priority;

    /** 业务条件配置 JSON：{"operator":"AND","conditions":[{"field":"purchaseType","operator":"EQ","value":"RAW"}]} */
    private String conditionConfig;

    /** 重置周期 NEVER/DAILY/MONTHLY/YEARLY */
    private String resetType;

    /** 流水范围 GLOBAL/COMPANY/SITE/CATEGORY/CUSTOM */
    private String sequenceScope;

    /** 自定义流水范围字段 JSON：{"fields":["companyCode","purchaseType"]} */
    private String scopeFields;

    /** 流水起始值（首个分配值） */
    private Long sequenceStart;

    /** 流水递增步长 */
    private Integer sequenceStep;

    /** 流水号最小显示长度（不足补零） */
    private Integer sequenceLength;

    /** 流水号最大值，NULL 不限 */
    private Long sequenceMax;

    /** 超长/超限处理 ERROR/EXPAND */
    private String overflowPolicy;

    /** 生效时间，NULL 立即生效 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date effectiveTime;

    /** 失效时间，NULL 长期有效 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireTime;

    /** 状态 0草稿 1启用 2停用 */
    private Integer status;

    /** 删除标记（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getConditionConfig() { return conditionConfig; }
    public void setConditionConfig(String conditionConfig) { this.conditionConfig = conditionConfig; }

    public String getResetType() { return resetType; }
    public void setResetType(String resetType) { this.resetType = resetType; }

    public String getSequenceScope() { return sequenceScope; }
    public void setSequenceScope(String sequenceScope) { this.sequenceScope = sequenceScope; }

    public String getScopeFields() { return scopeFields; }
    public void setScopeFields(String scopeFields) { this.scopeFields = scopeFields; }

    public Long getSequenceStart() { return sequenceStart; }
    public void setSequenceStart(Long sequenceStart) { this.sequenceStart = sequenceStart; }

    public Integer getSequenceStep() { return sequenceStep; }
    public void setSequenceStep(Integer sequenceStep) { this.sequenceStep = sequenceStep; }

    public Integer getSequenceLength() { return sequenceLength; }
    public void setSequenceLength(Integer sequenceLength) { this.sequenceLength = sequenceLength; }

    public Long getSequenceMax() { return sequenceMax; }
    public void setSequenceMax(Long sequenceMax) { this.sequenceMax = sequenceMax; }

    public String getOverflowPolicy() { return overflowPolicy; }
    public void setOverflowPolicy(String overflowPolicy) { this.overflowPolicy = overflowPolicy; }

    public Date getEffectiveTime() { return effectiveTime; }
    public void setEffectiveTime(Date effectiveTime) { this.effectiveTime = effectiveTime; }

    public Date getExpireTime() { return expireTime; }
    public void setExpireTime(Date expireTime) { this.expireTime = expireTime; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
