package com.bory.gad.affair.seal.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 印章域跨模块只读引用校验：员工/部门派生、币种校验、地点存在性。 */
@Mapper
public interface SealReferenceQueryMapper {

    @Select("SELECT COUNT(1) FROM hr_employee WHERE id = #{employeeId} AND del_flag = '0'")
    int countEmployee(@Param("employeeId") Long employeeId);

    @Select("SELECT a.org_id FROM hr_employee_assignment a "
            + "WHERE a.employee_id = #{employeeId} AND a.assignment_status = 'ACTIVE' AND a.del_flag = '0' "
            + "AND (a.end_date IS NULL OR a.end_date >= CURDATE()) "
            + "ORDER BY CASE WHEN a.assignment_type = 'PRIMARY' THEN 0 ELSE 1 END, a.start_date DESC, a.id DESC "
            + "LIMIT 1")
    Long selectEmployeeOrgId(@Param("employeeId") Long employeeId);

    @Select("SELECT COUNT(1) FROM md_currency WHERE currency_code = #{currencyCode} AND status = 1")
    int countEnabledCurrency(@Param("currencyCode") String currencyCode);

    @Select("SELECT COUNT(1) FROM gad_site WHERE id = #{locationId} AND del_flag = '0' AND status = 'ENABLED'")
    int countLocation(@Param("locationId") Long locationId);
}
