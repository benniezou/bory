package com.bory.asset.domain.vo;

import java.util.List;

import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionRecordDetail;

/**
 * 点检记录详情（主记录 + 逐项结论）
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInspectionDetailVO
{
    /** 点检记录主表 */
    private AssetInspectionRecord record;

    /** 逐项点检结论（按主键升序，即录入顺序） */
    private List<AssetInspectionRecordDetail> details;

    public AssetInspectionRecord getRecord() { return record; }
    public void setRecord(AssetInspectionRecord record) { this.record = record; }

    public List<AssetInspectionRecordDetail> getDetails() { return details; }
    public void setDetails(List<AssetInspectionRecordDetail> details) { this.details = details; }
}
