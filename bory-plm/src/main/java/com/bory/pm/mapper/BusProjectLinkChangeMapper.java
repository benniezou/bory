package com.bory.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.pm.domain.BusProjectLinkChange;

/**
 * 项目关联变更留痕 Mapper（bus_project_link_change）。
 * <p>
 * 只追加表：本接口按纪律只使用 insert 与查询；不提供、不新增任何
 * update/delete 语义的业务方法（update 通道禁建，见 pm-spec §4.2）。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface BusProjectLinkChangeMapper extends BaseMapper<BusProjectLinkChange>
{
}
