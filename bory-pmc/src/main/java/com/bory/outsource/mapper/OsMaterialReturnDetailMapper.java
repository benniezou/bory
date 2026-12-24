package com.bory.outsource.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.outsource.domain.OsMaterialReturnDetail;
import org.apache.ibatis.annotations.Mapper;

/**
 * 委外退料/补料单明细表 Mapper，对应数据库表 os_material_return_detail。
 * <p>仅使用 BaseMapper，无自定义 SQL。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface OsMaterialReturnDetailMapper extends BaseMapper<OsMaterialReturnDetail>
{
}
