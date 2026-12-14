package com.bory.hrm.position.domain;

import java.time.LocalDate;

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
 * HRM 组织岗位编制，对应 hr_org_position（20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 语义是「某组织在 [effective_start, effective_end) 区间内为某岗位批准的编制人数」；
 * 唯一键 uk_org_position(org_id, position_id, effective_start) 决定三者创建后冻结
 * （服务 update 路径不读入参、强制沿用库中原值）；编制唯一性依赖数据库唯一键，
 * 服务层不做 selectCount 预检（Ruling T），冲突翻译为业务异常。
 * 该表<b>无 remark 列</b>：重写父类 remark 字段并声明 exist=false，避免 MP 生成
 * 不存在的列（MyBatis-Plus 按字段名排除父类重载属性）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_org_position")
public class HrOrgPosition extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 组织ID（逻辑引用 hr_org；创建后不可变更） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;

    /** 岗位ID（逻辑引用 hr_position；创建后不可变更） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long positionId;

    /** 批准编制人数（不允许为负；null 视为 0） */
    private Integer approvedHeadcount;

    /** 警戒编制人数（可清空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer warningHeadcount;

    /** 生效日期（含；创建后不可变更） */
    private LocalDate effectiveStart;

    /** 失效日期（不含），NULL = 长期有效；ALWAYS 允许 update 清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveEnd;

    /** 状态：ACTIVE/INACTIVE，停用≠删除 */
    private String status;

    /** 该表无 remark 列：屏蔽父类字段，避免 MP 映射到不存在的列 */
    @TableField(exist = false)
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

    public Long getOrgId()
    {
        return orgId;
    }

    public void setOrgId(Long orgId)
    {
        this.orgId = orgId;
    }

    public Long getPositionId()
    {
        return positionId;
    }

    public void setPositionId(Long positionId)
    {
        this.positionId = positionId;
    }

    public Integer getApprovedHeadcount()
    {
        return approvedHeadcount;
    }

    public void setApprovedHeadcount(Integer approvedHeadcount)
    {
        this.approvedHeadcount = approvedHeadcount;
    }

    public Integer getWarningHeadcount()
    {
        return warningHeadcount;
    }

    public void setWarningHeadcount(Integer warningHeadcount)
    {
        this.warningHeadcount = warningHeadcount;
    }

    public LocalDate getEffectiveStart()
    {
        return effectiveStart;
    }

    public void setEffectiveStart(LocalDate effectiveStart)
    {
        this.effectiveStart = effectiveStart;
    }

    public LocalDate getEffectiveEnd()
    {
        return effectiveEnd;
    }

    public void setEffectiveEnd(LocalDate effectiveEnd)
    {
        this.effectiveEnd = effectiveEnd;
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
