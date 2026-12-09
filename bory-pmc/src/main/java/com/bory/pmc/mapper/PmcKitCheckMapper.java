package com.bory.pmc.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pmc.domain.PmcKitCheck;
import org.apache.ibatis.annotations.Mapper;

/**
 * PMC 齐套检查单 Mapper：单表读写全部走 MyBatis-Plus，
 * 列表过滤（单号/状态/时间）用 LambdaQueryWrapper，无 join 需求故不建 XML。
 *
 * @author bory
 * @date 2026-12-09
 */
@Mapper
public interface PmcKitCheckMapper extends BaseMapper<PmcKitCheck>
{
}
