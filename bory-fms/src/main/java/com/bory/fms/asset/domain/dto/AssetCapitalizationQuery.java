package com.bory.fms.asset.domain.dto;

import com.bory.common.core.domain.BaseEntity;

/**
 * 待转固池查询条件（params.beginTime/endTime 按验收日期过滤）
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetCapitalizationQuery extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 状态：字典 erp_asset_capital_status */
    private String capitalStatus;

    /** 收货单号（模糊） */
    private String receiptNo;

    /** 物料编码（模糊） */
    private String materialCode;

    /** 物料名称（模糊） */
    private String materialName;

    /** 供应商名称（模糊） */
    private String supplierName;

    /** 关键字（收货单号 / 物料名称 / 物料编码） */
    private String keyword;

    public String getCapitalStatus() { return capitalStatus; }
    public void setCapitalStatus(String capitalStatus) { this.capitalStatus = capitalStatus; }

    public String getReceiptNo() { return receiptNo; }
    public void setReceiptNo(String receiptNo) { this.receiptNo = receiptNo; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
