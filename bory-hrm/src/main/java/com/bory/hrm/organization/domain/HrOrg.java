package com.bory.hrm.organization.domain;

import java.time.LocalDate;
import java.util.List;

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
 * HRM 组织主档，对应 hr_org（spec §4.1 / 20261214_q310_hrm_org_person.sql 冻结 DDL）。
 * <p>
 * 公司内组织树的一个节点：parent_id 为 NULL 的行是公司唯一根组织（由 hr_org_structure_lock
 * 的 root_org_id 登记）；org_code 由服务端生成（org_type + "-" + id），创建后不可变更。
 * 停用（status=INACTIVE）与删除（del_flag=2，逻辑删除）是两件事。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@TableName("hr_org")
public class HrOrg extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 组织ID，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID，组织唯一归属维度（服务端从 HrmCompanyContext 取，不信前端） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 父组织ID；NULL = 公司根组织 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    /** 组织编码（创建时可传入业务编码；未传由服务端生成 org_type + "-" + id，创建后不可变更） */
    private String orgCode;

    /** 组织名称 */
    private String orgName;

    /** 组织类型：COMPANY/FACTORY/DIVISION/DEPARTMENT/WORKSHOP/TEAM/PRODUCTION_LINE/OTHER */
    private String orgType;

    /** 组织简称，可清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String shortName;

    /** 组织别名，可清空（alias 为 MySQL 保留字） */
    @TableField(value = "`alias`", updateStrategy = FieldStrategy.ALWAYS)
    private String alias;

    /** 旧 CodeInfo 分类值，可清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String orgCategory;

    /** 是否在组织图展示：1是 0否 */
    private Integer showInOrg;

    /** 是否核算组织：1是 0否 */
    private Integer isAccountingOrg;

    /** 组织负责人用户ID（逻辑引用 sys_user，不建外键），可清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerUserId;

    /** 展示层级，可清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String displayLevel;

    /** 负责人员工ID（逻辑引用人员中心，不建外键）；ALWAYS 允许 update 清空 */
    @JsonSerialize(using = ToStringSerializer.class)
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long managerEmployeeId;

    /** 同级排序 */
    private Integer sortOrder;

    /** 生效日期（含） */
    private LocalDate effectiveStart;

    /** 失效日期（不含），NULL = 长期有效；ALWAYS 允许 update 清空 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveEnd;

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

    /** 树形返回时的子节点（查询侧组装，非表列） */
    @TableField(exist = false)
    private List<HrOrg> children;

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

    public Long getParentId()
    {
        return parentId;
    }

    public void setParentId(Long parentId)
    {
        this.parentId = parentId;
    }

    public String getOrgCode()
    {
        return orgCode;
    }

    public void setOrgCode(String orgCode)
    {
        this.orgCode = orgCode;
    }

    public String getOrgName()
    {
        return orgName;
    }

    public void setOrgName(String orgName)
    {
        this.orgName = orgName;
    }

    public String getOrgType()
    {
        return orgType;
    }

    public void setOrgType(String orgType)
    {
        this.orgType = orgType;
    }

    public String getShortName()
    {
        return shortName;
    }

    public void setShortName(String shortName)
    {
        this.shortName = shortName;
    }

    public String getAlias()
    {
        return alias;
    }

    public void setAlias(String alias)
    {
        this.alias = alias;
    }

    public String getOrgCategory()
    {
        return orgCategory;
    }

    public void setOrgCategory(String orgCategory)
    {
        this.orgCategory = orgCategory;
    }

    public Integer getShowInOrg()
    {
        return showInOrg;
    }

    public void setShowInOrg(Integer showInOrg)
    {
        this.showInOrg = showInOrg;
    }

    public Integer getIsAccountingOrg()
    {
        return isAccountingOrg;
    }

    public void setIsAccountingOrg(Integer isAccountingOrg)
    {
        this.isAccountingOrg = isAccountingOrg;
    }

    public Long getOwnerUserId()
    {
        return ownerUserId;
    }

    public void setOwnerUserId(Long ownerUserId)
    {
        this.ownerUserId = ownerUserId;
    }

    public String getDisplayLevel()
    {
        return displayLevel;
    }

    public void setDisplayLevel(String displayLevel)
    {
        this.displayLevel = displayLevel;
    }

    public Long getManagerEmployeeId()
    {
        return managerEmployeeId;
    }

    public void setManagerEmployeeId(Long managerEmployeeId)
    {
        this.managerEmployeeId = managerEmployeeId;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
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

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getDelFlag()
    {
        return delFlag;
    }

    public void setDelFlag(String delFlag)
    {
        this.delFlag = delFlag;
    }

    public List<HrOrg> getChildren()
    {
        return children;
    }

    public void setChildren(List<HrOrg> children)
    {
        this.children = children;
    }
}
