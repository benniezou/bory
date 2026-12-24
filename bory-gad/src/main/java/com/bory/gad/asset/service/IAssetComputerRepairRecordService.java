package com.bory.gad.asset.service;

import com.bory.gad.asset.domain.AssetComputerRepairRecord;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 电脑维修单 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetComputerRepairRecordService {
    List<AssetComputerRepairRecord> listRepairRecords(AssetComputerRepairRecord query);
    IPage<AssetComputerRepairRecord> pageRepairRecords(Page<AssetComputerRepairRecord> page, AssetComputerRepairRecord query);
    AssetComputerRepairRecord getRepairRecordById(Long id);
    Long createRepairRecord(AssetComputerRepairRecord record);
    boolean updateRepairRecord(AssetComputerRepairRecord record);
    boolean deleteRepairRecords(List<Long> ids);
}
