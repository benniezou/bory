package com.bory.fms.asset.domain.vo;

import java.math.BigDecimal;

import com.bory.common.annotation.Excel;

/**
 * 资产台账 Excel 导入对象
 * <p>
 * 一行为一台资产，导入复用建档/编辑的服务端校验（分类末级、折旧口径兜底、
 * 地点用途白名单等）。资产编号是匹配键：留空自动发号，填写时按编号匹配
 * 已有资产，配合「是否更新已存在的数据」决定新增还是覆盖更新。
 * 分类用分类编码匹配，部门/保管人/地点用名称或编码匹配，避免导出内部 ID。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class AssetInfoExcelVO
{
    /** 资产编号：留空自动生成；填写时唯一，更新时作为匹配键 */
    @Excel(name = "资产编号", sort = 1, width = 20, prompt = "可选，留空按编码规则自动生成；填写时唯一，用于匹配已有资产")
    private String assetCode;

    /** 资产名称 */
    @Excel(name = "资产名称", sort = 2, width = 26, prompt = "必填")
    private String assetName;

    /** 资产大类：EQUIPMENT/COMPUTER/SERVER/CAMERA/GENERAL，兼容中文名称 */
    @Excel(name = "资产大类", sort = 3, width = 14, prompt = "必填：生产设备/电脑设备/服务器/监控设备/通用资产，或对应业务码")
    private String assetCategory;

    /** 资产分类编码：按 asset_category.category_code 匹配启用末级分类 */
    @Excel(name = "资产分类编码", sort = 4, width = 18, prompt = "必填，按分类编码匹配启用末级分类，如 A0101")
    private String categoryCode;

    /** 规格型号 */
    @Excel(name = "规格型号", sort = 5, width = 20)
    private String specModel;

    /** 序列号 */
    @Excel(name = "序列号", sort = 6, width = 18)
    private String serialNo;

    /** 品牌 */
    @Excel(name = "品牌", sort = 7, width = 14)
    private String brand;

    /** 计量单位：留空默认「台」 */
    @Excel(name = "计量单位", sort = 8, width = 10)
    private String unit;

    /** 购置日期：yyyy-MM-dd，可选 */
    @Excel(name = "购置日期", sort = 9, width = 14, prompt = "yyyy-MM-dd，可选")
    private String purchaseDate;

    /** 启用日期：yyyy-MM-dd，可选 */
    @Excel(name = "启用日期", sort = 10, width = 14, prompt = "yyyy-MM-dd，可选")
    private String enableDate;

    /** 取得方式：内购/外购/投入，兼容业务码；留空时新增按内购、更新沿用库内值 */
    @Excel(name = "取得方式", sort = 11, width = 12, prompt = "可选：内购/外购/投入，或 DOMESTIC/OVERSEAS/CONTRIBUTED；留空按内购")
    private String acquisitionType;

    /** 原值：更新已有资产时必填，必须与库内其余财务字段一起通过财务锁校验 */
    @Excel(name = "原值", sort = 12, width = 14, prompt = "必填，非负数字")
    private BigDecimal originalValue;

    /** 预计净残值率(%)：留空按分类折旧口径兜底 */
    @Excel(name = "预计净残值率(%)", sort = 13, width = 16, prompt = "可选，留空按分类折旧口径")
    private BigDecimal residualRate;

    /** 预计使用年限(月)：留空按分类折旧口径兜底 */
    @Excel(name = "预计使用年限(月)", sort = 14, width = 16, prompt = "可选，留空按分类折旧口径")
    private Integer usefulLifeMonths;

    /** 折旧方法：STRAIGHT_LINE/NONE，兼容中文「直线法/不计提」 */
    @Excel(name = "折旧方法", sort = 15, width = 12, prompt = "可选：直线法/不计提，或 STRAIGHT_LINE/NONE")
    private String depreciationMethod;

    /** 折旧起算规则：NEXT_MONTH/CURRENT_MONTH/MANUAL，兼容中文名称 */
    @Excel(name = "折旧起算规则", sort = 16, width = 16, prompt = "可选：次月起算/当月起算/人工指定，或 NEXT_MONTH/CURRENT_MONTH/MANUAL")
    private String depreciationStartRule;

    /** 使用部门：按部门名称匹配 */
    @Excel(name = "使用部门", sort = 17, width = 20, prompt = "可选，按部门名称匹配")
    private String deptName;

    /** 保管人：按姓名或工号匹配，同名时需填工号 */
    @Excel(name = "保管人", sort = 18, width = 14, prompt = "可选，按姓名或工号匹配")
    private String custodianName;

    /** 存放地点编码：按 site.site_code 匹配启用地点 */
    @Excel(name = "存放地点编码", sort = 19, width = 16, prompt = "可选，按地点编码匹配启用地点")
    private String siteCode;

    /** 备注 */
    @Excel(name = "备注", sort = 20, width = 26)
    private String remark;

    /** 折旧开始日期：人工指定起算规则时必填，yyyy-MM-dd */
    @Excel(name = "折旧开始日期", sort = 21, width = 14, prompt = "可选：折旧起算规则为人工指定时必填，yyyy-MM-dd")
    private String depreciationStartDate;

    /** 累计折旧：历史数据迁移专用，留空从 0 起算 */
    @Excel(name = "累计折旧", sort = 22, width = 14, prompt = "可选：历史数据迁移专用，留空从 0 起算")
    private BigDecimal accumulatedDepreciation;

    /** 净值：历史数据迁移专用，留空按原值 */
    @Excel(name = "净值", sort = 23, width = 14, prompt = "可选：历史数据迁移专用，留空按原值")
    private BigDecimal netValue;

    /** 资产状态：在用/闲置/维修中/已报废，兼容业务码；留空按保管人有无推断 */
    @Excel(name = "资产状态", sort = 24, width = 12, prompt = "可选：在用/闲置/维修中/已报废，或 IN_USE/IDLE/REPAIRING/SCRAPPED；留空按保管人推断")
    private String assetStatus;

    public String getAssetCode()
    {
        return assetCode;
    }

    public void setAssetCode(String assetCode)
    {
        this.assetCode = assetCode;
    }

    public String getAssetName()
    {
        return assetName;
    }

    public void setAssetName(String assetName)
    {
        this.assetName = assetName;
    }

    public String getAssetCategory()
    {
        return assetCategory;
    }

    public void setAssetCategory(String assetCategory)
    {
        this.assetCategory = assetCategory;
    }

    public String getCategoryCode()
    {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode)
    {
        this.categoryCode = categoryCode;
    }

    public String getSpecModel()
    {
        return specModel;
    }

    public void setSpecModel(String specModel)
    {
        this.specModel = specModel;
    }

    public String getSerialNo()
    {
        return serialNo;
    }

    public void setSerialNo(String serialNo)
    {
        this.serialNo = serialNo;
    }

    public String getBrand()
    {
        return brand;
    }

    public void setBrand(String brand)
    {
        this.brand = brand;
    }

    public String getUnit()
    {
        return unit;
    }

    public void setUnit(String unit)
    {
        this.unit = unit;
    }

    public String getPurchaseDate()
    {
        return purchaseDate;
    }

    public void setPurchaseDate(String purchaseDate)
    {
        this.purchaseDate = purchaseDate;
    }

    public String getEnableDate()
    {
        return enableDate;
    }

    public void setEnableDate(String enableDate)
    {
        this.enableDate = enableDate;
    }

    public String getAcquisitionType()
    {
        return acquisitionType;
    }

    public void setAcquisitionType(String acquisitionType)
    {
        this.acquisitionType = acquisitionType;
    }

    public BigDecimal getOriginalValue()
    {
        return originalValue;
    }

    public void setOriginalValue(BigDecimal originalValue)
    {
        this.originalValue = originalValue;
    }

    public BigDecimal getResidualRate()
    {
        return residualRate;
    }

    public void setResidualRate(BigDecimal residualRate)
    {
        this.residualRate = residualRate;
    }

    public Integer getUsefulLifeMonths()
    {
        return usefulLifeMonths;
    }

    public void setUsefulLifeMonths(Integer usefulLifeMonths)
    {
        this.usefulLifeMonths = usefulLifeMonths;
    }

    public String getDepreciationMethod()
    {
        return depreciationMethod;
    }

    public void setDepreciationMethod(String depreciationMethod)
    {
        this.depreciationMethod = depreciationMethod;
    }

    public String getDepreciationStartRule()
    {
        return depreciationStartRule;
    }

    public void setDepreciationStartRule(String depreciationStartRule)
    {
        this.depreciationStartRule = depreciationStartRule;
    }

    public String getDeptName()
    {
        return deptName;
    }

    public void setDeptName(String deptName)
    {
        this.deptName = deptName;
    }

    public String getCustodianName()
    {
        return custodianName;
    }

    public void setCustodianName(String custodianName)
    {
        this.custodianName = custodianName;
    }

    public String getSiteCode()
    {
        return siteCode;
    }

    public void setSiteCode(String siteCode)
    {
        this.siteCode = siteCode;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public String getDepreciationStartDate()
    {
        return depreciationStartDate;
    }

    public void setDepreciationStartDate(String depreciationStartDate)
    {
        this.depreciationStartDate = depreciationStartDate;
    }

    public BigDecimal getAccumulatedDepreciation()
    {
        return accumulatedDepreciation;
    }

    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation)
    {
        this.accumulatedDepreciation = accumulatedDepreciation;
    }

    public BigDecimal getNetValue()
    {
        return netValue;
    }

    public void setNetValue(BigDecimal netValue)
    {
        this.netValue = netValue;
    }

    public String getAssetStatus()
    {
        return assetStatus;
    }

    public void setAssetStatus(String assetStatus)
    {
        this.assetStatus = assetStatus;
    }
}
