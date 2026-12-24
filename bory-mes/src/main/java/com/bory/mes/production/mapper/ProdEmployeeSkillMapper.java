package com.bory.mes.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.mes.production.domain.ProdEmployeeSkill;
import org.apache.ibatis.annotations.Mapper;

/**
 * 生产人员技能/资质明细 Mapper（Q090 / BORY-12-0169）。
 * <p>
 * 纯单表明细，全部读写走 MyBatis-Plus，无自定义 XML。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@Mapper
public interface ProdEmployeeSkillMapper extends BaseMapper<ProdEmployeeSkill>
{
}
