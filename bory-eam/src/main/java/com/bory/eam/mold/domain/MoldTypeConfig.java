package com.bory.eam.mold.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 模具类型配置，对应数据库表 mold_type_config
 * <p>
 * 五类固定类型（INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE）各自维护默认寿命方式与
 * 70/85/95 三级预警阈值。allowed_life_methods 在库中以逗号串存储（不用 JSON 列），
 * 由本模块拆分后以数组形式对外输出。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@TableName("mold_type_config")
public class MoldTypeConfig extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 类型编码：INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE */
    private String typeCode;

    /** 类型名称 */
    private String typeName;

    /** 默认寿命方式：COUNTER/OUTPUT_QTY */
    private String lifeMethod;

    /** 允许的寿命方式，逗号串，如 COUNTER,OUTPUT_QTY */
    private String allowedLifeMethods;

    /** 默认寿命单位（次/件等） */
    private String lifeUnit;

    /** 提醒比例(%) */
    private BigDecimal warningRate;

    /** 预警比例(%) */
    private BigDecimal alarmRate;

    /** 高风险比例(%) */
    private BigDecimal criticalRate;

    /** 是否启用：1启用 0停用 */
    private Integer enabled;

    /** 排序号 */
    private Integer sortNo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTypeCode() { return typeCode; }
    public void setTypeCode(String typeCode) { this.typeCode = typeCode; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public String getLifeMethod() { return lifeMethod; }
    public void setLifeMethod(String lifeMethod) { this.lifeMethod = lifeMethod; }

    public String getAllowedLifeMethods() { return allowedLifeMethods; }
    public void setAllowedLifeMethods(String allowedLifeMethods) { this.allowedLifeMethods = allowedLifeMethods; }

    public String getLifeUnit() { return lifeUnit; }
    public void setLifeUnit(String lifeUnit) { this.lifeUnit = lifeUnit; }

    public BigDecimal getWarningRate() { return warningRate; }
    public void setWarningRate(BigDecimal warningRate) { this.warningRate = warningRate; }

    public BigDecimal getAlarmRate() { return alarmRate; }
    public void setAlarmRate(BigDecimal alarmRate) { this.alarmRate = alarmRate; }

    public BigDecimal getCriticalRate() { return criticalRate; }
    public void setCriticalRate(BigDecimal criticalRate) { this.criticalRate = criticalRate; }

    public Integer getEnabled() { return enabled; }
    public void setEnabled(Integer enabled) { this.enabled = enabled; }

    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
