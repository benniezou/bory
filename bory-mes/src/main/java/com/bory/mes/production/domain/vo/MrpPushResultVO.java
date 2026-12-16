package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 生产建议下推结果：一次提交建出的工单清单。
 *
 * @author bory
 * @date 2026-12-03
 */
public class MrpPushResultVO
{
    /** 新建工单数 */
    private int orderCount;

    /** 本次转为 CONVERTED 的建议数 */
    private int suggestionCount;

    private List<OrderItem> orders;

    public int getOrderCount() { return orderCount; }
    public void setOrderCount(int orderCount) { this.orderCount = orderCount; }

    public int getSuggestionCount() { return suggestionCount; }
    public void setSuggestionCount(int suggestionCount) { this.suggestionCount = suggestionCount; }

    public List<OrderItem> getOrders() { return orders; }
    public void setOrders(List<OrderItem> orders) { this.orders = orders; }

    /** 单张下推工单摘要 */
    public static class OrderItem
    {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long orderId;

        private String orderNo;

        private String productCode;

        private String productName;

        private BigDecimal planQty;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planStartDate;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate planEndDate;

        private Integer bomLevel;

        private String parentOrderNo;

        private String moStatus;

        private List<String> suggestionNos;

        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }

        public String getOrderNo() { return orderNo; }
        public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

        public String getProductCode() { return productCode; }
        public void setProductCode(String productCode) { this.productCode = productCode; }

        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }

        public BigDecimal getPlanQty() { return planQty; }
        public void setPlanQty(BigDecimal planQty) { this.planQty = planQty; }

        public LocalDate getPlanStartDate() { return planStartDate; }
        public void setPlanStartDate(LocalDate planStartDate) { this.planStartDate = planStartDate; }

        public LocalDate getPlanEndDate() { return planEndDate; }
        public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }

        public Integer getBomLevel() { return bomLevel; }
        public void setBomLevel(Integer bomLevel) { this.bomLevel = bomLevel; }

        public String getParentOrderNo() { return parentOrderNo; }
        public void setParentOrderNo(String parentOrderNo) { this.parentOrderNo = parentOrderNo; }

        public String getMoStatus() { return moStatus; }
        public void setMoStatus(String moStatus) { this.moStatus = moStatus; }

        public List<String> getSuggestionNos() { return suggestionNos; }
        public void setSuggestionNos(List<String> suggestionNos) { this.suggestionNos = suggestionNos; }
    }
}
