package com.bory.gad.visitor.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 统一来访管理跨模块只读校验：被访部门与被访人归属。 */
@Mapper
public interface VisitorHostReferenceMapper {

    @Select("SELECT COUNT(1) FROM hr_org WHERE id = #{orgId} AND del_flag = '0'")
    int countOrg(@Param("orgId") Long orgId);

    @Select("SELECT COUNT(1) FROM hr_employee WHERE id = #{employeeId} AND del_flag = '0'")
    int countEmployee(@Param("employeeId") Long employeeId);

    @Select("SELECT COUNT(1) FROM hr_employee_assignment "
            + "WHERE employee_id = #{employeeId} AND org_id = #{orgId} "
            + "AND assignment_status = 'ACTIVE' AND del_flag = '0' "
            + "AND (end_date IS NULL OR end_date >= CURDATE())")
    int countActiveAssignment(@Param("employeeId") Long employeeId, @Param("orgId") Long orgId);
}
