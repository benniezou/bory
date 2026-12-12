package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmQualityHold;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 质量冻结控制记录 Mapper，对应数据库表 qm_quality_hold
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmQualityHoldMapper extends BaseMapper<QmQualityHold>
{
    @Select("SELECT * FROM qm_quality_hold WHERE id = #{id} FOR UPDATE")
    QmQualityHold selectByIdForUpdate(@Param("id") Long id);
}
