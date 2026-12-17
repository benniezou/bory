package com.bory.gad.report.governance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.governance.domain.ReportPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReportPermissionMapper extends BaseMapper<ReportPermission> {

    /** 行锁读取报表授权配置，用于启用/停用 CAS 前校验。 */
    @Select("SELECT * FROM gad_report_permission WHERE id = #{id} FOR UPDATE")
    ReportPermission lockById(@Param("id") Long id);
}
