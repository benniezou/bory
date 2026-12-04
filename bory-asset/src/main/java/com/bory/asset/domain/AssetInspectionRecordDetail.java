package com.bory.asset.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 点检记录明细，对应数据库表 asset_inspection_record_detail
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_inspection_record_detail")
public class AssetInspectionRecordDetail extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 点检记录ID（asset_inspection_record.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /** 模板明细项ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateItemId;

    /** 点检项名称快照 */
    private String itemName;

    /** 实测值（NUMERIC 用） */
    private BigDecimal measuredVal;

    /** 单项结论：字典 erp_asset_inspection_result */
    private String checkResult;

    /** 异常描述 */
    private String abnormalDesc;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }

    public Long getTemplateItemId() { return templateItemId; }
    public void setTemplateItemId(Long templateItemId) { this.templateItemId = templateItemId; }

    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }

    public BigDecimal getMeasuredVal() { return measuredVal; }
    public void setMeasuredVal(BigDecimal measuredVal) { this.measuredVal = measuredVal; }

    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }

    public String getAbnormalDesc() { return abnormalDesc; }
    public void setAbnormalDesc(String abnormalDesc) { this.abnormalDesc = abnormalDesc; }
}
