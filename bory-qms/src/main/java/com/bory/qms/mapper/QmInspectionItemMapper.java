package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmInspectionItem;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量检验项目主数据 Mapper，对应数据库表 qm_inspection_item
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmInspectionItemMapper extends BaseMapper<QmInspectionItem>
{
}
