package com.bory.outsource.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.outsource.domain.OsOutsideWarehouse;
import com.bory.outsource.domain.dto.OsOutsideWarehouseSaveDTO;

/**
 * 外协仓映射服务：供应商与 WAREHOUSE 用途 site 的一对一绑定配置。
 * <p>停用或更换绑定前校验该供应商下无在途订单（APPROVED/IN_PROGRESS），
 * 避免订单引用的外协仓在履约中途失效。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IOutsourceWarehouseService
{
    /**
     * 分页查询：供应商 / 外协仓地点 / 状态 / 仓库名称（模糊）。
     */
    IPage<OsOutsideWarehouse> selectWarehousePage(Page<OsOutsideWarehouse> page, OsOutsideWarehouse query);

    /**
     * 新增映射：校验供应商存在、地点存在且未停用、用途为 WAREHOUSE、供应商与地点均未被占用；默认 ENABLED。
     *
     * @return 映射 ID
     * @throws com.bory.common.exception.ServiceException 供应商不存在 / 地点不存在、停用或用途不符 / 已占用
     */
    Long saveWarehouse(OsOutsideWarehouseSaveDTO dto, String operator);

    /**
     * 修改映射：同新增校验；停用或更换供应商/地点前校验无在途订单。
     *
     * @throws com.bory.common.exception.ServiceException 映射不存在 / 校验失败 / 存在在途订单
     */
    void updateWarehouse(Long id, OsOutsideWarehouseSaveDTO dto, String operator);
}
