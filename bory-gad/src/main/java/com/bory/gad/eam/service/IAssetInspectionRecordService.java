package com.bory.gad.eam.service;

import com.bory.gad.eam.domain.dto.AssetInspectionRecordBundleDTO;
import com.bory.gad.eam.domain.AssetInspectionRecord;
import com.bory.gad.eam.domain.AssetInspectionRecordDetail;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;

/**
 * 点检记录 Service 接口
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IAssetInspectionRecordService {
    List<AssetInspectionRecord> listRecords(AssetInspectionRecord query);
    IPage<AssetInspectionRecord> pageRecords(Page<AssetInspectionRecord> page, AssetInspectionRecord query);
    AssetInspectionRecordBundleDTO getRecordBundle(Long recordId);
    List<AssetInspectionRecordDetail> listRecordDetails(Long recordId);
    Long createRecord(AssetInspectionRecordBundleDTO dto);
    boolean updateRecord(AssetInspectionRecordBundleDTO dto);
    boolean deleteRecords(List<Long> ids);
}
