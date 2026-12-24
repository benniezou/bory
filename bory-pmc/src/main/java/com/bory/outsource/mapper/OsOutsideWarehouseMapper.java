package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsOutsideWarehouse;
import org.apache.ibatis.annotations.Mapper;

/**
 * 供应商外协仓映射表 Mapper，对应数据库表 os_outside_warehouse。
 * <p>仅使用 BaseMapper，无自定义 SQL。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsOutsideWarehouseMapper extends BaseMapper<OsOutsideWarehouse>
{
}
