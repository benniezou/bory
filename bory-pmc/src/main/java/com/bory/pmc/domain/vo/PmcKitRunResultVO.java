package com.bory.pmc.domain.vo;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 齐套检查执行结果（POST /pmc/kit/run 返回）。
 * <p>
 * 只回汇总数字，明细走 GET /pmc/kit/{id}/lines；检查不锁料，
 * 本结果不构成任何库存承诺。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcKitRunResultVO
{
    /** 齐套检查单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long checkId;

    /** 齐套检查单号 */
    private String checkNo;

    /** 检查类型：SIMULATION 模拟齐套 / RELEASE 下达复核 */
    private String checkType;

    /** 检查范围类型 */
    private String scopeType;

    /** 范围引用编码快照 */
    private String scopeRefNo;

    /** 参与检查的工单数 */
    private Integer orderCount;

    /** 可齐套工单数（全部用料行缺口为 0） */
    private Integer kittedCount;

    /** 缺料工单数（任一用料行存在缺口） */
    private Integer shortageCount;

    /** 缺料物料种类数（跨工单去重） */
    private Integer shortageMaterialCount;

    /** 明细行总数 */
    private Integer lineCount;

    public Long getCheckId() { return checkId; }
    public void setCheckId(Long checkId) { this.checkId = checkId; }

    public String getCheckNo() { return checkNo; }
    public void setCheckNo(String checkNo) { this.checkNo = checkNo; }

    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }

    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }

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

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }
}
