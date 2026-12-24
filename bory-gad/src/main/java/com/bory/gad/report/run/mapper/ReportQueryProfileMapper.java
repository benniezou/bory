package com.bory.gad.report.run.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.report.run.domain.ReportQueryProfile;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** GAD报表用户查询方案 Mapper：状态流转/默认方案切换以 lockById 行锁串行化，再配合 CAS 条件更新。 */
@Mapper
public interface ReportQueryProfileMapper extends BaseMapper<ReportQueryProfile> {

    @Select("SELECT * FROM gad_report_query_profile WHERE id = #{id} FOR UPDATE")
    ReportQueryProfile lockById(@Param("id") Long id);
}
