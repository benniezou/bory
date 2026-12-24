package com.bory.gad.asset.domain.vo;

import java.util.List;

import com.bory.gad.asset.domain.AssetDepreciation;
import com.bory.gad.asset.domain.AssetDepreciationDetail;

/**
 * 折旧批次详情（批次 + 逐资产明细）
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetDepreciationDetailVO
{
    /** 折旧批次 */
    private AssetDepreciation batch;

    /** 逐资产折旧明细（按资产编号升序） */
    private List<AssetDepreciationDetail> details;

    public AssetDepreciation getBatch() { return batch; }
    public void setBatch(AssetDepreciation batch) { this.batch = batch; }

    public List<AssetDepreciationDetail> getDetails() { return details; }
    public void setDetails(List<AssetDepreciationDetail> details) { this.details = details; }
}
