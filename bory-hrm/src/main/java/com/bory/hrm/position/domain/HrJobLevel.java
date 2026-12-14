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
 * HRM 职级，对应 hr_job_level（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 公司内职级字典：level_code 创建后不可变更（服务 update 路径强制沿用库中原值），
 * level_rank 为职级高低排序值（越大越高，列表按其排序）。停用（INACTIVE）与删除
 * （del_flag=2，逻辑删除）是两件事。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_job_level")
public class HrJobLevel extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 职级编码（公司内唯一，创建后不可变更） */
    private String levelCode;

    /** 职级名称 */
    private String levelName;

    /** 职级排序值（越大越高） */
    private Integer levelRank;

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

    public String getLevelCode()
    {
        return levelCode;
    }

    public void setLevelCode(String levelCode)
    {
        this.levelCode = levelCode;
    }

    public String getLevelName()
    {
        return levelName;
    }

    public void setLevelName(String levelName)
    {
        this.levelName = levelName;
    }

    public Integer getLevelRank()
    {
        return levelRank;
    }

    public void setLevelRank(Integer levelRank)
    {
        this.levelRank = levelRank;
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
