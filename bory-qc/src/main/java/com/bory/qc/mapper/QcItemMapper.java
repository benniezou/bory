package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验标准项目明细 Mapper
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcItemMapper extends BaseMapper<QcItem>
{
}
