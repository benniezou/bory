package com.bory.gad.asset.domain;

import java.math.BigDecimal;
import java.util.Date;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 折旧批次，对应数据库表 asset_depreciation
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("asset_depreciation")
public class AssetDepreciation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 公司ID（V1固定1） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long companyId;

    /** 计提期间（yyyy-MM） */
    private String periodMonth;

    /** 批次号（编码中心 ASSET_DEPRECIATION 发号） */
    private String batchNo;

    /** 计提资产数 */
    private Integer assetCount;

    /** 本期折旧合计 */
    private BigDecimal totalDepreciationAmount;

    /** 批次状态：字典 erp_asset_depreciation_status */
    private String batchStatus;

    /** 批次类型：NORMAL 正常计提 / REVERSAL 冲销（字典 erp_asset_depreciation_batch_type） */
    private String batchType;

    /** 触发来源：MANUAL / SCHEDULED */
    private String triggerSource;

    /** 触发它的 sys_job.job_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long jobId;

    /** 本批应处理资产数（快照） */
    private Integer assetTotal;

    /** 已处理数（分批进度） */
    private Integer processedCount;

    /** 处理进度游标（本页最后一个资产ID） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long lastAssetId;

    /** 执行开始时间 */
    private Date startTime;

    /** 执行结束时间 */
    private Date finishTime;

    /** 耗时（毫秒） */
    private Long costMillis;

    /** 失败原因 */
    private String errorMessage;

    /** 冲销批次指向被冲销批次 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reversalOfId;

    /** 被冲销批次回指冲销批次 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reversedById;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }

    public String getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(String periodMonth) { this.periodMonth = periodMonth; }

    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }

    public Integer getAssetCount() { return assetCount; }
    public void setAssetCount(Integer assetCount) { this.assetCount = assetCount; }

    public BigDecimal getTotalDepreciationAmount() { return totalDepreciationAmount; }
    public void setTotalDepreciationAmount(BigDecimal totalDepreciationAmount) { this.totalDepreciationAmount = totalDepreciationAmount; }

    public String getBatchStatus() { return batchStatus; }
    public void setBatchStatus(String batchStatus) { this.batchStatus = batchStatus; }

    public String getBatchType() { return batchType; }
    public void setBatchType(String batchType) { this.batchType = batchType; }

    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }

    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }

    public Integer getAssetTotal() { return assetTotal; }
    public void setAssetTotal(Integer assetTotal) { this.assetTotal = assetTotal; }

    public Integer getProcessedCount() { return processedCount; }
    public void setProcessedCount(Integer processedCount) { this.processedCount = processedCount; }

    public Long getLastAssetId() { return lastAssetId; }
    public void setLastAssetId(Long lastAssetId) { this.lastAssetId = lastAssetId; }

    public Date getStartTime() { return startTime; }
    public void setStartTime(Date startTime) { this.startTime = startTime; }

    public Date getFinishTime() { return finishTime; }
    public void setFinishTime(Date finishTime) { this.finishTime = finishTime; }

    public Long getCostMillis() { return costMillis; }
    public void setCostMillis(Long costMillis) { this.costMillis = costMillis; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public Long getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(Long reversalOfId) { this.reversalOfId = reversalOfId; }

    public Long getReversedById() { return reversedById; }
    public void setReversedById(Long reversedById) { this.reversedById = reversedById; }
}
