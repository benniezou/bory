package com.bory.gad.asset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.gad.asset.domain.AssetChangeRecord;
import com.bory.gad.asset.domain.dto.AssetChangeDTO;

/**
 * 资产变更调拨服务
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetChangeService
{
    /**
     * 登记变更（design §4.3）：锁资产 → 按类型校验并改写归属/状态 → 写变更台账，同一事务。
     *
     * @return 变更记录ID
     */
    Long createChange(AssetChangeDTO dto);

    /**
     * 变更台账分页：单号/资产/类型/日期（params.beginTime/endTime）。
     */
    IPage<AssetChangeRecord> selectChangePage(Page<AssetChangeRecord> page, AssetChangeRecord query);

    /**
     * 变更记录详情（追加型台账，无修改/删除接口）。
     */
    AssetChangeRecord selectChangeDetail(Long id);
}
