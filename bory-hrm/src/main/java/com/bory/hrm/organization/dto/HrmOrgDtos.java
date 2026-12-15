package com.bory.hrm.organization.dto;

import java.time.LocalDate;

import com.bory.hrm.organization.domain.HrOrg;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 组织域出入参 DTO（静态内嵌类，避免每表一组文件）。
 * <p>
 * 三个 DTO 均不携带 companyId：公司归属来自 HrmCompanyContext。
 * orgCode 可选：非空时按 D2 校验并在创建后冻结；留空由服务端生成 org_type + "-" + id。
 * structureVersion 为前端从 {@code GET /hrm/organization/version} 取得的乐观版本。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
public final class HrmOrgDtos
{
    private HrmOrgDtos()
    {
    }

    /** 组织新增/修改入参 */
    public static class OrgSaveDTO
    {
        /** 组织ID（修改时必填，新增时忽略） */
        private Long id;

        /** 父组织ID（新增时必填；修改时忽略，移动走 /move） */
        private Long parentId;

        /** 组织编码（D2：创建时可选，非空须满足 [A-Za-z0-9_-]{1,64} 且公司内唯一；创建后不可变更） */
        @Size(max = 64, message = "组织编码长度不能超过64个字符")
        @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "组织编码只能包含字母、数字、下划线和中划线")
        private String orgCode;

        /** 组织名称（列宽 VARCHAR(64)） */
        @NotBlank(message = "组织名称不能为空")
        @Size(max = 64, message = "组织名称长度不能超过64个字符")
        private String orgName;

        /** 组织类型：COMPANY/FACTORY/DIVISION/DEPARTMENT/WORKSHOP/TEAM/PRODUCTION_LINE/OTHER（update 时服务端沿用库中原值） */
        @NotBlank(message = "组织类型不能为空")
        private String orgType;

        /** 组织简称 */
        @Size(max = 64, message = "组织简称长度不能超过64个字符")
        private String shortName;

        /** 组织别名 */
        @Size(max = 128, message = "组织别名长度不能超过128个字符")
        private String alias;

        /** 旧 CodeInfo 分类值 */
        @Size(max = 64, message = "组织分类长度不能超过64个字符")
        private String orgCategory;

        /** 是否在组织图展示：1是 0否 */
        private Integer showInOrg;

        /** 是否核算组织：1是 0否 */
        private Integer isAccountingOrg;

        /** 组织负责人用户ID */
        private Long ownerUserId;

        /** 展示层级 */
        @Size(max = 64, message = "展示层级长度不能超过64个字符")
        private String displayLevel;

        /** 负责人员工ID */
        private Long managerEmployeeId;

        /** 同级排序 */
        private Integer sortOrder;

        /** 生效日期（含） */
        private LocalDate effectiveStart;

        /** 失效日期（不含） */
        private LocalDate effectiveEnd;

        /** 状态：ACTIVE/INACTIVE（修改请走 /status，携带版本做启停审计） */
        private String status;

        /** 备注 */
        private String remark;

        /** 前端持有的组织结构版本（乐观锁） */
        private Long structureVersion;

        public HrOrg toEntity()
        {
            HrOrg org = new HrOrg();
            org.setId(id);
            org.setParentId(parentId);
            org.setOrgCode(orgCode);
            org.setOrgName(orgName);
            org.setOrgType(orgType);
            org.setShortName(shortName);
            org.setAlias(alias);
            org.setOrgCategory(orgCategory);
            org.setShowInOrg(showInOrg);
            org.setIsAccountingOrg(isAccountingOrg);
            org.setOwnerUserId(ownerUserId);
            org.setDisplayLevel(displayLevel);
            org.setManagerEmployeeId(managerEmployeeId);
            org.setSortOrder(sortOrder);
            org.setEffectiveStart(effectiveStart);
            org.setEffectiveEnd(effectiveEnd);
            org.setStatus(status);
            org.setRemark(remark);
            return org;
        }

        public Long getId()
        {
            return id;
        }

        public void setId(Long id)
        {
            this.id = id;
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

        public String getStatus()
        {
            return status;
        }

        public void setStatus(String status)
        {
            this.status = status;
        }

        public String getRemark()
        {
            return remark;
        }

        public void setRemark(String remark)
        {
            this.remark = remark;
        }

        public Long getStructureVersion()
        {
            return structureVersion;
        }

        public void setStructureVersion(Long structureVersion)
        {
            this.structureVersion = structureVersion;
        }
    }

    /** 组织移动入参 */
    public static class OrgMoveDTO
    {
        /** 被移动组织ID */
        private Long orgId;

        /** 目标父组织ID */
        private Long newParentId;

        /** 前端持有的组织结构版本（乐观锁） */
        private Long structureVersion;

        public Long getOrgId()
        {
            return orgId;
        }

        public void setOrgId(Long orgId)
        {
            this.orgId = orgId;
        }

        public Long getNewParentId()
        {
            return newParentId;
        }

        public void setNewParentId(Long newParentId)
        {
            this.newParentId = newParentId;
        }

        public Long getStructureVersion()
        {
            return structureVersion;
        }

        public void setStructureVersion(Long structureVersion)
        {
            this.structureVersion = structureVersion;
        }
    }

    /** 组织启停入参 */
    public static class OrgStatusDTO
    {
        /** 组织ID */
        private Long orgId;

        /** 目标状态：ACTIVE/INACTIVE */
        private String status;

        /** 前端持有的组织结构版本（乐观锁，Ruling H：启停同样校验） */
        private Long structureVersion;

        public Long getOrgId()
        {
            return orgId;
        }

        public void setOrgId(Long orgId)
        {
            this.orgId = orgId;
        }

        public String getStatus()
        {
            return status;
        }

        public void setStatus(String status)
        {
            this.status = status;
        }

        public Long getStructureVersion()
        {
            return structureVersion;
        }

        public void setStructureVersion(Long structureVersion)
        {
            this.structureVersion = structureVersion;
        }
    }
}
