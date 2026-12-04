package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcInspLot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 检验批 Mapper
 * <p>
 * 判定与取消必须先 selectByIdForUpdate 锁行：MP 未启用乐观锁拦截器，
 * 并发判定靠行锁串行化，防止同一检验批被重复放行。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcInspLotMapper extends BaseMapper<QcInspLot>
{
    /**
     * 按检验批ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM quality_insp_lot WHERE id = #{id} FOR UPDATE")
    QcInspLot selectByIdForUpdate(@Param("id") Long id);
}
