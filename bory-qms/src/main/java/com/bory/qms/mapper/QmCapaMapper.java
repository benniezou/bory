package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmCapa;
import org.apache.ibatis.annotations.Mapper;

/**
 * 纠正和预防措施CAPA主表 Mapper，对应数据库表 qm_capa
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmCapaMapper extends BaseMapper<QmCapa>
{
}
