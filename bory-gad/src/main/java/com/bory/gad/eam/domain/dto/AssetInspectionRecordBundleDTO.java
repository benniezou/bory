package com.bory.gad.eam.domain.dto;

import com.bory.gad.eam.domain.AssetInspectionRecord;
import com.bory.gad.eam.domain.AssetInspectionRecordDetail;
import java.io.Serializable;
import java.util.List;

public class AssetInspectionRecordBundleDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 设备ID（EAM 页面入参；传此值时服务端回填 businessId/assetId） */
    private Long equipId;

    private AssetInspectionRecord record;
    private List<AssetInspectionRecordDetail> details;

    public Long getEquipId() { return equipId; }
    public void setEquipId(Long equipId) { this.equipId = equipId; }

    public AssetInspectionRecord getRecord() { return record; }
    public void setRecord(AssetInspectionRecord record) { this.record = record; }
    public List<AssetInspectionRecordDetail> getDetails() { return details; }
    public void setDetails(List<AssetInspectionRecordDetail> details) { this.details = details; }
}
