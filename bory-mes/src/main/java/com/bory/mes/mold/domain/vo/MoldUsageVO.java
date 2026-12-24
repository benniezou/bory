package com.bory.mes.mold.domain.vo;

import com.bory.mes.mold.domain.MoldUsage;

/**
 * 使用记录列表行（design §7.2）：在实体上补充模具编号/名称、产出物料与工单号快照，
 * 列表页无需逐行回查主档、也不直接渲染雪花 ID。
 *
 * @author bory
 * @date 2026-12-05
 */
public class MoldUsageVO extends MoldUsage
{
    private static final long serialVersionUID = 1L;

    /** 模具编号（列表渲染用，非 mold_usage 列） */
    private String moldCode;

    /** 模具名称（列表渲染用，非 mold_usage 列） */
    private String moldName;

    /** 产出物料编码（列表渲染用，非 mold_usage 列；TRIAL/DEBUG 可空） */
    private String materialCode;

    /** 产出物料名称（列表渲染用，非 mold_usage 列；TRIAL/DEBUG 可空） */
    private String materialName;

    /** 生产工单号（列表渲染用，非 mold_usage 列；TRIAL/DEBUG 无工单时为空） */
    private String productionOrderNo;

    public String getMoldCode() { return moldCode; }
    public void setMoldCode(String moldCode) { this.moldCode = moldCode; }

    public String getMoldName() { return moldName; }
    public void setMoldName(String moldName) { this.moldName = moldName; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getProductionOrderNo() { return productionOrderNo; }
    public void setProductionOrderNo(String productionOrderNo) { this.productionOrderNo = productionOrderNo; }
}
