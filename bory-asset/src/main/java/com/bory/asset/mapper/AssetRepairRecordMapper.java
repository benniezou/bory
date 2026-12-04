package com.bory.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.asset.domain.AssetRepairRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 维修工单 Mapper
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface AssetRepairRecordMapper extends BaseMapper<AssetRepairRecord>
{
    /**
     * 工单状态迁移前锁行，防止并发重复完结/重复开始。
     * <p>审计列另起别名回填：SELECT * 下 create_time/update_time 不会被自动映射到 BaseEntity 的 gmtCreate/gmtModified。</p>
     */
    @Select("SELECT *, create_time AS gmt_create, update_time AS gmt_modified FROM asset_repair_record WHERE id = #{id} FOR UPDATE")
    AssetRepairRecord selectByIdForUpdate(@Param("id") Long id);
}
