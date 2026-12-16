package com.bory.gad.purchase.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.gad.purchase.domain.MonthCloseSnapshot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 月结快照（表 gad_month_close_snapshot，只追加，结账后不改不删）。 */
@Mapper
public interface MonthCloseSnapshotMapper extends BaseMapper<MonthCloseSnapshot> {

    @Select("SELECT * FROM gad_month_close_snapshot WHERE company_id = #{companyId} AND close_id = #{closeId}"
            + " AND (#{snapshotType,jdbcType=VARCHAR} IS NULL OR snapshot_type = #{snapshotType,jdbcType=VARCHAR})"
            + " ORDER BY snapshot_type, id")
    List<MonthCloseSnapshot> selectByClose(@Param("companyId") Long companyId,
                                           @Param("closeId") Long closeId,
                                           @Param("snapshotType") String snapshotType);

    /** 重跑保护：同批次同类型已有快照就不允许再写一遍（快照是账，不重复落）。 */
    @Select("SELECT COUNT(1) FROM gad_month_close_snapshot WHERE close_id = #{closeId}"
            + " AND snapshot_type = #{snapshotType}")
    long countByCloseAndType(@Param("closeId") Long closeId, @Param("snapshotType") String snapshotType);
}
