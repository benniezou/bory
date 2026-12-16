package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.util.List;

import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 工单下达（锁料）结果：齐套结论 + 本次生成的缺口建议
 * <p>
 * kitted=true 表示全部用料行按需求足量预占；否则 shortageLineCount 行存在缺口，
 * 缺口已按物料落 mrp_purchase_suggestion（status=OPEN），suggestions 返回本次新增的建议单。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
public class MoReleaseResultVO
{
    /** 工单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long moId;

    /** 工单号 */
    private String moNo;

    /** 下达后的工单状态 */
    private String moStatus;

    /** 下达后的齐套状态：字典 erp_mo_reserve_status */
    private String materialReserveStatus;

    /** 需求总量 */
    private BigDecimal totalRequiredQty;

    /** 实际预占总量 */
    private BigDecimal totalReservedQty;

    /** 是否全部齐套 */
    private boolean kitted;

    /** 存在缺口的用料行数 */
    private int shortageLineCount;

    /** 本次新增的采购建议（可空，无缺口时为空列表） */
    private List<MrpPurchaseSuggestion> suggestions;

    public Long getMoId() { return moId; }
    public void setMoId(Long moId) { this.moId = moId; }

    public String getMoNo() { return moNo; }
    public void setMoNo(String moNo) { this.moNo = moNo; }

    public String getMoStatus() { return moStatus; }
    public void setMoStatus(String moStatus) { this.moStatus = moStatus; }

    public String getMaterialReserveStatus() { return materialReserveStatus; }
    public void setMaterialReserveStatus(String materialReserveStatus) { this.materialReserveStatus = materialReserveStatus; }

    public BigDecimal getTotalRequiredQty() { return totalRequiredQty; }
    public void setTotalRequiredQty(BigDecimal totalRequiredQty) { this.totalRequiredQty = totalRequiredQty; }

    public BigDecimal getTotalReservedQty() { return totalReservedQty; }
    public void setTotalReservedQty(BigDecimal totalReservedQty) { this.totalReservedQty = totalReservedQty; }

    public boolean isKitted() { return kitted; }
    public void setKitted(boolean kitted) { this.kitted = kitted; }

    public int getShortageLineCount() { return shortageLineCount; }
    public void setShortageLineCount(int shortageLineCount) { this.shortageLineCount = shortageLineCount; }

    public List<MrpPurchaseSuggestion> getSuggestions() { return suggestions; }
    public void setSuggestions(List<MrpPurchaseSuggestion> suggestions) { this.suggestions = suggestions; }
}
