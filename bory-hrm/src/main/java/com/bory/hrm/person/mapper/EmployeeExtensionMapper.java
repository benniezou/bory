package com.bory.hrm.person.mapper;

import java.util.Date;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.bory.hrm.person.domain.EmployeeExtension;

/**
 * 员工扩展信息 Mapper（独立表 hr_employee_extension）。
 * <p>
 * 全部语句在 XML 显式列（禁止 SELECT *）；员工 ID 唯一，逻辑删除 del_flag='2'。
 * </p>
 *
 * @author bory
 * @date 2026-12-21
 */
@Mapper
public interface EmployeeExtensionMapper
{
    /** 按员工ID读取未删除的扩展行。 */
    EmployeeExtension selectByEmployeeId(@Param("employeeId") Long employeeId);

    /** 新增扩展行（主键由服务端 Snowflake 预生成）。 */
    int insertExtension(EmployeeExtension extension);

    /** 全量覆写扩展列（null 支持清空），推进 update_by/update_time。 */
    int updateExtension(EmployeeExtension extension);

    /** 按员工ID逻辑删除扩展行。 */
    int logicalDeleteByEmployeeId(@Param("employeeId") Long employeeId,
                                  @Param("updateBy") String updateBy,
                                  @Param("updateTime") Date updateTime);
}
