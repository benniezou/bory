package com.bory.gad.canteen.meal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD 员工就餐记录菜品明细（gad_canteen_meal_record_line）。
 *
 * <p>明细表无 company_id，公司隔离通过所属就餐记录校验。
 */
@TableName("gad_canteen_meal_record_line")
public class CanteenMealRecordLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("meal_record_id")
    private Long mealRecordId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("dish_id")
    private Long dishId;

    @TableField("dish_code_snapshot")
    private String dishCodeSnapshot;

    @TableField("dish_name_snapshot")
    private String dishNameSnapshot;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("gross_amount")
    private BigDecimal grossAmount;

    @TableField("subsidy_amount")
    private BigDecimal subsidyAmount;

    @TableField("payable_amount")
    private BigDecimal payableAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(Long mealRecordId) { this.mealRecordId = mealRecordId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getDishId() { return dishId; }
    public void setDishId(Long dishId) { this.dishId = dishId; }
    public String getDishCodeSnapshot() { return dishCodeSnapshot; }
    public void setDishCodeSnapshot(String dishCodeSnapshot) { this.dishCodeSnapshot = dishCodeSnapshot; }
    public String getDishNameSnapshot() { return dishNameSnapshot; }
    public void setDishNameSnapshot(String dishNameSnapshot) { this.dishNameSnapshot = dishNameSnapshot; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public BigDecimal getPayableAmount() { return payableAmount; }
    public void setPayableAmount(BigDecimal payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
