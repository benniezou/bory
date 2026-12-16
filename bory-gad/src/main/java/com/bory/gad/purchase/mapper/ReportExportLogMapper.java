package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.ReportExportLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 报表导出留痕（表 gad_report_export_log，只追加）。 */
@Mapper
public interface ReportExportLogMapper extends BaseMapper<ReportExportLog> {

    @Select("SELECT * FROM gad_report_export_log WHERE company_id = #{companyId}"
            + " AND (#{reportCode,jdbcType=VARCHAR} IS NULL OR report_code = #{reportCode,jdbcType=VARCHAR})"
            + " ORDER BY export_time DESC, id DESC LIMIT #{limit}")
    List<ReportExportLog> selectRecent(@Param("companyId") Long companyId,
                                       @Param("reportCode") String reportCode,
                                       @Param("limit") int limit);

    /** 同一报表同一筛选条件的近期导出次数（审计口径提示，不做限流）。 */
    @Select("SELECT COUNT(1) FROM gad_report_export_log WHERE company_id = #{companyId}"
            + " AND report_code = #{reportCode} AND exporter_id = #{exporterId}")
    long countByExporter(@Param("companyId") Long companyId, @Param("reportCode") String reportCode,
                         @Param("exporterId") Long exporterId);
}
