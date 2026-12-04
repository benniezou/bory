package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcNcr;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 不合格品单 NCR Mapper
 * <p>
 * 处置提交前必须 selectByIdForUpdate 锁行：同一 NCR 的处置数量
 * 与库存 HOLD 转换需串行化，避免重复处置导致超转。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcNcrMapper extends BaseMapper<QcNcr>
{
    /**
     * 按不合格品单ID锁定行，不存在返回 null。
     */
    @Select("SELECT * FROM quality_ncr WHERE id = #{id} FOR UPDATE")
    QcNcr selectByIdForUpdate(@Param("id") Long id);
}
