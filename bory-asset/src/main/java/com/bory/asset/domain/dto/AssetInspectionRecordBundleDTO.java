package com.bory.asset.domain.dto;

import com.bory.asset.domain.AssetInspectionRecord;
import com.bory.asset.domain.AssetInspectionRecordDetail;
import java.io.Serializable;
import java.util.List;

public class AssetInspectionRecordBundleDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private AssetInspectionRecord record;
    private List<AssetInspectionRecordDetail> details;

    public AssetInspectionRecord getRecord() { return record; }
    public void setRecord(AssetInspectionRecord record) { this.record = record; }
    public List<AssetInspectionRecordDetail> getDetails() { return details; }
    public void setDetails(List<AssetInspectionRecordDetail> details) { this.details = details; }
}
