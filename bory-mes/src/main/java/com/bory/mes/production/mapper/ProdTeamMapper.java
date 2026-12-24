package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdTeam;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 班组主档 Mapper（Q090 / BORY-12-0169）。
 * <p>
 * 单表读写走 MyBatis-Plus；编码流水对齐写在 ProdTeamMapper.xml。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface ProdTeamMapper extends BaseMapper<ProdTeam>
{
    /**
     * 当前编码前缀下已使用的最大流水（含历史逻辑删除行），取号前抬升序列下界
     * （口径同 Q089 work_center，BORY-12-0119）。
     */
    Long selectMaxTeamSerial(@Param("prefix") String prefix);
}
