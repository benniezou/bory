package com.bory.fms.asset.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.asset.domain.AssetScrapRecord;
import com.bory.fms.asset.domain.dto.AssetScrapDTO;

/**
 * 资产报废服务
 *
 * @author bory
 * @date 2026-12-02
 */
public interface IAssetScrapService
{
    /**
     * 办理报废：写报废单并把资产置 SCRAPPED 终态
     *
     * @return 报废记录ID
     */
    Long createScrap(AssetScrapDTO dto);

    /**
     * 报废单分页
     */
    IPage<AssetScrapRecord> selectScrapPage(Page<AssetScrapRecord> page, AssetScrapRecord query);

    /**
     * 报废单详情
     */
    AssetScrapRecord selectScrapDetail(Long id);
}
