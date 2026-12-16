package com.bory.qms.capa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.capa.domain.CapaAction;
import org.apache.ibatis.annotations.Mapper;

/**
 * CAPA纠正预防措施明细 Mapper，对应数据库表 qm_capa_action
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface CapaActionMapper extends BaseMapper<CapaAction>
{
}
