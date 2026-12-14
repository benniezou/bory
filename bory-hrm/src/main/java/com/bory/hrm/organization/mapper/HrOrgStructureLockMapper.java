package com.bory.hrm.organization.mapper;

import com.bory.hrm.organization.domain.HrOrgStructureLock;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 组织结构锁 Mapper（hr_org_structure_lock，一行一公司）。
 * <p>
 * 不继承 BaseMapper：四类操作全部是显式列 XML 语句，且公司行由 INSERT IGNORE 惰性建行。
 * 所有方法必须在事务内调用（lockByCompany 是 SELECT ... FOR UPDATE）。
 * </p>
 *
 * @author bory
 * @date 2026-12-14
 */
@Mapper
public interface HrOrgStructureLockMapper
{
    /** 锁定并读取公司结构行（SELECT ... FOR UPDATE），不含则返回 null（调用方应先 insertIgnore）。 */
    HrOrgStructureLock lockByCompany(@Param("companyId") Long companyId);

    /**
     * 普通读取公司结构行（显式列，无 FOR UPDATE）：供只读版本查询使用，不占用行锁。
     * 实体未声明 @TableId 且本 Mapper 不继承 BaseMapper，故经 XML 补 SELECT。
     */
    HrOrgStructureLock selectByCompany(@Param("companyId") Long companyId);

    /** 惰性建行：公司结构行不存在时插入（version=1，root_org_id=NULL）。 */
    int insertIgnore(@Param("companyId") Long companyId);

    /** 登记本公司唯一根组织。 */
    int registerRoot(@Param("companyId") Long companyId, @Param("rootOrgId") Long rootOrgId);

    /** 结构版本 +1（每次结构变更在同一事务内调用）。 */
    int bumpVersion(@Param("companyId") Long companyId);
}
