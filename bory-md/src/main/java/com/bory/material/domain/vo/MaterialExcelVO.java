package com.bory.material.domain.vo;

import com.bory.common.annotation.Excel;

/**
 * 物料主档 Excel 导入对象（导入模板列定义）
 * <p>
 * 与地点档案导入同一套 Excel 组件（ExcelUtil + importTemplateExcel）。列口径说明：
 * - 物料编码为业务匹配键：留空表示新增（编码由编码中心发号，不接受自定义编码）；
 *   填写库内已存在编码表示覆盖更新（需勾选 updateSupport）；填写不存在的编码判为失败行。
 * - 物料分类 / 基本计量单位兼容字典（erp_material_category / erp_material_unit）
 *   的中文名称与 dict_code，留空时新增落默认值、更新保持原值。
 * - 物料属性 / 状态 / 批次管理 / 序列号管理兼容业务码与中文名称。
 * </p>
 *
 * @author bory
 * @date 2026-12-08
 */
public class MaterialExcelVO
{
    /** 物料编码（导入时的匹配键，不可用于自定义新码） */
    @Excel(name = "物料编码", sort = 1, width = 22)
    private String materialCode;

    /** 物料名称：新增必填，更新留空保持原值 */
    @Excel(name = "物料名称", sort = 2, width = 24)
    private String materialName;

    /** 规格型号 */
    @Excel(name = "规格型号", sort = 3, width = 28)
    private String specModel;

    /** 物料分类：字典 erp_material_category 的名称或 dict_code，留空新增落未分类 */
    @Excel(name = "物料分类", sort = 4, width = 18)
    private String category;

    /** 物料属性：原材料/半成品/产成品/辅料 或 1/2/3/4 */
    @Excel(name = "物料属性", sort = 5, width = 14)
    private String materialType;

    /** 基本计量单位：字典 erp_material_unit 的名称或 dict_code，新增必填 */
    @Excel(name = "基本计量单位", sort = 6, width = 16)
    private String unit;

    /** 批次管理：是/否 或 1/0 */
    @Excel(name = "批次管理", sort = 7, width = 12)
    private String isBatch;

    /** 序列号管理：是/否 或 1/0 */
    @Excel(name = "序列号管理", sort = 8, width = 12)
    private String isSerial;

    /** 物料状态：正常/停用/淘汰 或 0/1/2，留空时新增默认正常、更新保持原值 */
    @Excel(name = "物料状态", sort = 9, width = 12)
    private String status;

    /** 备注 */
    @Excel(name = "备注", sort = 10, width = 32)
    private String remark;

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public String getSpecModel()
    {
        return specModel;
    }

    public void setSpecModel(String specModel)
    {
        this.specModel = specModel;
    }

    public String getCategory()
    {
        return category;
    }

    public void setCategory(String category)
    {
        this.category = category;
    }

    public String getMaterialType()
    {
        return materialType;
    }

    public void setMaterialType(String materialType)
    {
        this.materialType = materialType;
    }

    public String getUnit()
    {
        return unit;
    }

    public void setUnit(String unit)
    {
        this.unit = unit;
    }

    public String getIsBatch()
    {
        return isBatch;
    }

    public void setIsBatch(String isBatch)
    {
        this.isBatch = isBatch;
    }

    public String getIsSerial()
    {
        return isSerial;
    }

    public void setIsSerial(String isSerial)
    {
        this.isSerial = isSerial;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
