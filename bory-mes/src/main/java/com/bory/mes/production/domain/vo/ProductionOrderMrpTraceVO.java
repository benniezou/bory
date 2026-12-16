package com.bory.mes.production.domain.vo;

import java.util.List;

import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMrpRel;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 生产工单 MRP 溯源聚合
 * <p>
 * 详情页「来源」标签页一次拿全：并入本工单的全部生产建议（合单时不止一条）、
 * 父工单链（近→远）与直接子工单，避免前端多次往返。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public class ProductionOrderMrpTraceVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    private String orderNo;

    /** 来源 MRP 批次号（非 MRP 下推工单为空） */
    private String mrpBatchNo;

    /** 主建议ID（mrp_suggestion_id，合单时只记首条） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mrpSuggestionId;

    /** BOM 层级（手工工单为空） */
    private Integer bomLevel;

    private Long parentOrderId;

    private String parentOrderNo;

    /** 并入本工单的生产建议（来源明细） */
    private List<ProductionOrderMrpRel> suggestions;

    /** 父工单链（由近及远，不含自身） */
    private List<ProductionOrder> ancestors;

    /** 直接子工单（按 BOM 层级升序） */
    private List<ProductionOrder> children;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public String getMrpBatchNo() { return mrpBatchNo; }
    public void setMrpBatchNo(String mrpBatchNo) { this.mrpBatchNo = mrpBatchNo; }

    public Long getMrpSuggestionId() { return mrpSuggestionId; }
    public void setMrpSuggestionId(Long mrpSuggestionId) { this.mrpSuggestionId = mrpSuggestionId; }

    public Integer getBomLevel() { return bomLevel; }
    public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }

    public Long getParentOrderId() { return parentOrderId; }
    public void setParentOrderId(Long parentOrderId) { this.parentOrderId = parentOrderId; }

    public String getParentOrderNo() { return parentOrderNo; }
    public void setParentOrderNo(String parentOrderNo) { this.parentOrderNo = parentOrderNo; }

    public List<ProductionOrderMrpRel> getSuggestions() { return suggestions; }
    public void setSuggestions(List<ProductionOrderMrpRel> suggestions) { this.suggestions = suggestions; }

    public List<ProductionOrder> getAncestors() { return ancestors; }
    public void setAncestors(List<ProductionOrder> ancestors) { this.ancestors = ancestors; }

    public List<ProductionOrder> getChildren() { return children; }
    public void setChildren(List<ProductionOrder> children) { this.children = children; }
}
