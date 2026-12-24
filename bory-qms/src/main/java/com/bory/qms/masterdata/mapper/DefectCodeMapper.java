package com.bory.qms.masterdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.qms.masterdata.domain.DefectCode;
import org.apache.ibatis.annotations.Mapper;

/**
 * 质量缺陷代码 Mapper，对应数据库表 qm_defect_code
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface DefectCodeMapper extends BaseMapper<DefectCode>
{
}
