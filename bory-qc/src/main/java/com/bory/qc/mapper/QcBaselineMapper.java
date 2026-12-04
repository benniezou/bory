package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcBaseline;
import org.apache.ibatis.annotations.Mapper;

/**
 * 检验标准基线 Mapper
 * <p>
 * 匹配候选由 Service 一次 selectList 拉取后在内存排序，无需自定义 SQL。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcBaselineMapper extends BaseMapper<QcBaseline>
{
}
