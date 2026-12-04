package com.bory.qc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qc.domain.QcCapa;
import org.apache.ibatis.annotations.Mapper;

/**
 * 纠正与预防措施 CAPA Mapper（V1 仅映射，Service 留到 V1.5）
 *
 * @author bory
 * @date 2026-12-01
 */
@Mapper
public interface QcCapaMapper extends BaseMapper<QcCapa>
{
}
