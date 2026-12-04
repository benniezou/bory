package com.bory.asset.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 点检记录，对应数据库表 asset_inspection_record
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_inspection_record")
public class AssetInspectionRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 点检记录号（编码中心 ASSET_INSPECTION 发号） */
    private String recordNo;

    /** 资产ID（asset_info.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long assetId;

    /** 资产编号快照 */
    private String assetCode;

    /** 资产名称快照 */
    private String assetName;

    /** 模板ID（asset_inspection_template.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long templateId;

    /** 点检人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long inspectorId;

    /** 点检人姓名快照 */
    private String inspectorName;

    /** 点检时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime inspectTime;

    /** 总体结论：字典 erp_asset_inspection_result */
    private String overallResult;

    /** 自动生成的维修工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long triggeredRepairId;

    /** 更新人姓名快照 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateByName;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }

    public Long getAssetId() { return assetId; }
    public void setAssetId(Long assetId) { this.assetId = assetId; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }

    public Long getTemplateId() { return templateId; }
    public void setTemplateId(Long templateId) { this.templateId = templateId; }

    public Long getInspectorId() { return inspectorId; }
    public void setInspectorId(Long inspectorId) { this.inspectorId = inspectorId; }

    public String getInspectorName() { return inspectorName; }
    public void setInspectorName(String inspectorName) { this.inspectorName = inspectorName; }

    public LocalDateTime getInspectTime() { return inspectTime; }
    public void setInspectTime(LocalDateTime inspectTime) { this.inspectTime = inspectTime; }

    public String getOverallResult() { return overallResult; }
    public void setOverallResult(String overallResult) { this.overallResult = overallResult; }

    public Long getTriggeredRepairId() { return triggeredRepairId; }
    public void setTriggeredRepairId(Long triggeredRepairId) { this.triggeredRepairId = triggeredRepairId; }

    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
}
