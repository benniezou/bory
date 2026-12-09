package com.bory.pmc.domain.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 齐套检查单视图（列表/详情返回）。
 * <p>
 * 头表统计列（工单数/可齐套数/缺料数/缺料物料种类数）在模拟收尾时回写，
 * totalLineCount/shortageLineCount 为查询时按明细行现算的补充统计，不落列，
 * 避免与行数据漂移。齐套是执行层结果，与 MRP 计划层缺料（mrp_shortage）分表口径。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcKitCheckVO
{
    /** 检查单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 齐套检查单号（KIT-YYYYMM-XXXXX） */
    private String checkNo;

    /** 检查类型：SIMULATION模拟齐套/RELEASE下达复核 */
    private String checkType;

    /** 检查范围：ALL/SITE/SCHEDULE */
    private String scopeType;

    /** 范围引用ID（site.id 或 pmc_schedule_plan.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long scopeRefId;

    /** 范围引用编码快照 */
    private String scopeRefNo;

    /** 参与检查的工单数 */
    private Integer orderCount;

    /** 可齐套工单数 */
    private Integer kittedCount;

    /** 缺料工单数 */
    private Integer shortageCount;

    /** 缺料物料种类数 */
    private Integer shortageMaterialCount;

    /** 检查时点 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime checkTime;

    /** 检查状态：RUNNING/COMPLETED/FAILED */
    private String status;

    /** 失败原因（status=FAILED 时有值） */
    private String errorMessage;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime gmtCreate;

    /** 明细行总数（查询时现算） */
    private Integer totalLineCount;

    /** 缺料明细行数（查询时现算） */
    private Integer shortageLineCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCheckNo() { return checkNo; }
    public void setCheckNo(String checkNo) { this.checkNo = checkNo; }

    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

    public Long getScopeRefId() { return scopeRefId; }
    public void setScopeRefId(Long scopeRefId) { this.scopeRefId = scopeRefId; }

    public String getScopeRefNo() { return scopeRefNo; }
    public void setScopeRefNo(String scopeRefNo) { this.scopeRefNo = scopeRefNo; }

    public Integer getOrderCount() { return orderCount; }
    public void setOrderCount(Integer orderCount) { this.orderCount = orderCount; }

    public Integer getKittedCount() { return kittedCount; }
    public void setKittedCount(Integer kittedCount) { this.kittedCount = kittedCount; }

    public Integer getShortageCount() { return shortageCount; }
    public void setShortageCount(Integer shortageCount) { this.shortageCount = shortageCount; }

    public Integer getShortageMaterialCount() { return shortageMaterialCount; }
    public void setShortageMaterialCount(Integer shortageMaterialCount) { this.shortageMaterialCount = shortageMaterialCount; }

    public LocalDateTime getCheckTime() { return checkTime; }
    public void setCheckTime(LocalDateTime checkTime) { this.checkTime = checkTime; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(LocalDateTime gmtCreate) { this.gmtCreate = gmtCreate; }

    public Integer getTotalLineCount() { return totalLineCount; }
    public void setTotalLineCount(Integer totalLineCount) { this.totalLineCount = totalLineCount; }

    public Integer getShortageLineCount() { return shortageLineCount; }
    public void setShortageLineCount(Integer shortageLineCount) { this.shortageLineCount = shortageLineCount; }
}
