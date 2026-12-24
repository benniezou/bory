package com.bory.hrm.person.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 分类工号序列，对应 hr_employee_no_sequence。
 * <p>
 * 按 (number_type, number_period) 唯一：员工类别按 yyyyMM 月度分期
 * （EMPLOYEE→无前缀、LABOR→L、CONTRACT→H、MOM→X，3 位流水）；
 * EMPLOYMENT→EM（6 位流水，不区分期间）。
 * 取号走同事务行锁（SELECT ... FOR UPDATE + current_value+1），行不存在时由
 * INSERT IGNORE 惰性建行。表无 create_by/update_by 审计列，故不继承 BaseEntity；
 * update_time 由数据库 ON UPDATE CURRENT_TIMESTAMP 维护，写入时不要回填旧值。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_employee_no_sequence")
public class EmployeeNoSequence
{
    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 工号类型：EMPLOYEE/LABOR/CONTRACT/MOM/EMPLOYMENT，建行后不可变更 */
    private String numberType;

    /** 流水期间 yyyyMM（员工类别按月重置；EMPLOYMENT 为空串不分期） */
    private String numberPeriod;

    /** 号段前缀：正式工空串、L/H/X/EM */
    private String numberPrefix;

    /** 当前已发到的数值（下一次取号为 +1 后的值） */
    private Long currentValue;

    /** 流水号补零宽度：员工类别默认 3，EMPLOYMENT 默认 6 */
    private Integer numberWidth;

    /** 状态：ACTIVE/INACTIVE */
    private String status;

    /** 最后更新时间（DB ON UPDATE 维护，应用侧不写） */
    private LocalDateTime updateTime;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getNumberType()
    {
        return numberType;
    }

    public void setNumberType(String numberType)
    {
        this.numberType = numberType;
    }

    public String getNumberPeriod()
    {
        return numberPeriod;
    }

    public void setNumberPeriod(String numberPeriod)
    {
        this.numberPeriod = numberPeriod;
    }

    public String getNumberPrefix()
    {
        return numberPrefix;
    }

    public void setNumberPrefix(String numberPrefix)
    {
        this.numberPrefix = numberPrefix;
    }

    public Long getCurrentValue()
    {
        return currentValue;
    }

    public void setCurrentValue(Long currentValue)
    {
        this.currentValue = currentValue;
    }

    public Integer getNumberWidth()
    {
        return numberWidth;
    }

    public void setNumberWidth(Integer numberWidth)
    {
        this.numberWidth = numberWidth;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public LocalDateTime getUpdateTime()
    {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime)
    {
        this.updateTime = updateTime;
    }
}
