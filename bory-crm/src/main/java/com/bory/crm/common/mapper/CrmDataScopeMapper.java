package com.bory.crm.common.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * CRM 数据范围校验只读查询（复用 BORY 角色部门与组织闭包）。
 */
public interface CrmDataScopeMapper
{
    @Select("SELECT COUNT(1) FROM sys_role_dept WHERE role_id = #{roleId} AND dept_id = #{deptId}")
    int countRoleDept(@Param("roleId") Long roleId, @Param("deptId") Long deptId);

    @Select("SELECT COUNT(1) FROM hr_org_closure c "
            + "INNER JOIN hr_org o ON o.id = c.descendant_id AND o.company_id = c.company_id "
            + "WHERE c.ancestor_id = #{ancestorId} AND c.descendant_id = #{deptId} "
            + "AND c.company_id = #{companyId} AND o.del_flag = '0'")
    int countDescendantDept(@Param("ancestorId") Long ancestorId, @Param("deptId") Long deptId,
            @Param("companyId") Long companyId);
}
