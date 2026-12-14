package com.bory.hrm.position.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * HRM 岗位，对应 hr_position（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * position_code 公司内唯一且创建后不可变更（服务 update 路径强制沿用库中原值）；
 * job_level_id 为岗位默认职级（逻辑引用 hr_job_level，不建外键），parent_position_id
 * 支撑岗位层级。可空列声明 ALWAYS 以支持编辑清空（BORY 全表单 PUT 惯例）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_position")
public class HrPosition extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 岗位编码（公司内唯一，创建后不可变更） */
    private String positionCode;

    /** 岗位名称 */
    private String positionName;

    /** 岗位类别（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String positionCategory;

    /** 默认职级ID（逻辑引用 hr_job_level；非空时须存在且 ACTIVE；可清空） */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long jobLevelId;

    /** 上级岗位ID（逻辑引用本表；非空时不得为自身；可清空） */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long parentPositionId;

    /** 岗位描述（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /** 是否需要资质（0否 1是） */
    private Integer qualificationRequired;

    /** 状态：ACTIVE/INACTIVE，停用≠删除 */
    private String status;

    /**
     * 备注：重写父类 BaseEntity 的同名字段（MyBatis-Plus 按字段名排除父类重载属性），
     * 以便单独声明 updateStrategy=ALWAYS 支持清空；读写得走下方重写的 getter/setter。
     */
    @TableField(value = "remark", updateStrategy = FieldStrategy.ALWAYS)
    private String remark;

    /** 删除标志（0正常 2已删除，BORY 逻辑删除值） */
    @TableLogic(value = "0", delval = "2")
    private String delFlag;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getCompanyId()
    {
        return companyId;
    }

    public void setCompanyId(Long companyId)
    {
        this.companyId = companyId;
    }

    public String getPositionCode()
    {
        return positionCode;
    }

    public void setPositionCode(String positionCode)
    {
        this.positionCode = positionCode;
    }

    public String getPositionName()
    {
        return positionName;
    }

    public void setPositionName(String positionName)
    {
        this.positionName = positionName;
    }

    public String getPositionCategory()
    {
        return positionCategory;
    }

    public void setPositionCategory(String positionCategory)
    {
        this.positionCategory = positionCategory;
    }

    public Long getJobLevelId()
    {
        return jobLevelId;
    }

    public void setJobLevelId(Long jobLevelId)
    {
        this.jobLevelId = jobLevelId;
    }

    public Long getParentPositionId()
    {
        return parentPositionId;
    }

    public void setParentPositionId(Long parentPositionId)
    {
        this.parentPositionId = parentPositionId;
    }

    public String getDescription()
    {
        return description;
    }

    public void setDescription(String description)
    {
        this.description = description;
    }

    public Integer getQualificationRequired()
    {
        return qualificationRequired;
    }

    public void setQualificationRequired(Integer qualificationRequired)
    {
        this.qualificationRequired = qualificationRequired;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    @Override
    public String getRemark()
    {
        return remark;
    }

    @Override
    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }
}
