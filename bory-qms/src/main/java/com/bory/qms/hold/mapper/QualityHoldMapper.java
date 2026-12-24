package com.bory.qms.hold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.hold.domain.QualityHold;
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
public interface QualityHoldMapper extends BaseMapper<QualityHold>
{
    /**
     * 释放/取消前锁定冻结行：串行化同一冻结单的并发写，防「裸读 + 盲写」丢失更新。
     * 与 InspectionTaskMapper 同一纪律；调用方必须处于事务内（@Transactional）。
     */
    @Select("select * from qm_quality_hold where id = #{id} for update")
    QualityHold selectByIdForUpdate(@Param("id") Long id);
}
