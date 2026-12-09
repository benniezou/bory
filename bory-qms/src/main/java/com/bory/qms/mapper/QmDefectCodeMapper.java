package com.bory.qms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.domain.QmDefectCode;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量缺陷代码 Mapper，对应数据库表 qm_defect_code
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface QmDefectCodeMapper extends BaseMapper<QmDefectCode>
{
}
