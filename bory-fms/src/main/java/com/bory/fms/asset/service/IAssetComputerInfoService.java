package com.bory.fms.asset.service;

import com.bory.fms.asset.domain.dto.AssetComputerSaveDTO;
import com.bory.fms.asset.domain.AssetComputerConfigHistory;
import com.bory.fms.asset.domain.AssetComputerInfo;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 电脑台账 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetComputerInfoService {
    List<AssetComputerInfo> listComputers(AssetComputerInfo query);
    IPage<AssetComputerInfo> pageComputers(Page<AssetComputerInfo> page, AssetComputerInfo query);
    AssetComputerInfo getComputerById(Long id);
    Long createComputer(AssetComputerSaveDTO dto);
    boolean updateComputer(AssetComputerSaveDTO dto);
    boolean deleteComputers(List<Long> ids);
    List<AssetComputerConfigHistory> listConfigHistory(Long computerId);
}
