package com.bory.eam.mold.domain.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 模具类型下拉选项。
 * <p>
 * 前端只需感知 allowedLifeMethods 为数组；库中逗号串的存储细节不外泄。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldTypeOptionVO
{
    /** 类型编码 */
    private String typeCode;

    /** 类型名称 */
    private String typeName;

    /** 默认寿命方式 */
    private String defaultLifeMethod;

    /** 允许的寿命方式（已拆分） */
    private List<String> allowedLifeMethods;

    /** 默认寿命单位 */
    private String lifeUnit;

    /** 提醒比例(%) */
    private BigDecimal warningRate;

    /** 预警比例(%) */
    private BigDecimal alarmRate;

    /** 高风险比例(%) */
    private BigDecimal criticalRate;

    /** 排序号 */
    private Integer sortNo;

    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public String getDefaultLifeMethod() { return defaultLifeMethod; }
    public void setDefaultLifeMethod(String defaultLifeMethod) { this.defaultLifeMethod = defaultLifeMethod; }

    public List<String> getAllowedLifeMethods() { return allowedLifeMethods; }
    public void setAllowedLifeMethods(List<String> allowedLifeMethods) { this.allowedLifeMethods = allowedLifeMethods; }

    public String getLifeUnit() { return lifeUnit; }
    public void setLifeUnit(String lifeUnit) { this.lifeUnit = lifeUnit; }

    public BigDecimal getWarningRate() { return warningRate; }
    public void setWarningRate(BigDecimal warningRate) { this.warningRate = warningRate; }

    public BigDecimal getAlarmRate() { return alarmRate; }
    public void setAlarmRate(BigDecimal alarmRate) { this.alarmRate = alarmRate; }

    public BigDecimal getCriticalRate() { return criticalRate; }
    public void setCriticalRate(BigDecimal criticalRate) { this.criticalRate = criticalRate; }

    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
