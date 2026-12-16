package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政物品关键资料变更留痕（表 gad_item_change_log，只追加）。
 *
 * <p>F4：名称、规格、单位、分类、品牌、库存属性变更必须留痕；参考价与备注不留痕。
 */
@TableName("gad_item_change_log")
public class ItemChangeLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code")
    private String itemCode;

    @TableField("change_field")
    private String changeField;

    @TableField("before_value")
    private String beforeValue;

    @TableField("after_value")
    private String afterValue;

    @TableField("change_reason")
    private String changeReason;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("operator_name")
    private String operatorName;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public static ItemChangeLog of(Long companyId, Long itemId, String itemCode, String field,
                                   String beforeValue, String afterValue, String reason,
                                   Long operatorId, String operatorName) {
        ItemChangeLog log = new ItemChangeLog();
        log.setCompanyId(companyId);
        log.setItemId(itemId);
        log.setItemCode(itemCode);
        log.setChangeField(field);
        log.setBeforeValue(beforeValue);
        log.setAfterValue(afterValue);
        log.setChangeReason(reason);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreatedAt(LocalDateTime.now());
        return log;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCode() { return itemCode; }
    public void setItemCode(String itemCode) { this.itemCode = itemCode; }
    public String getChangeField() { return changeField; }
    public void setChangeField(String changeField) { this.changeField = changeField; }
    public String getBeforeValue() { return beforeValue; }
    public void setBeforeValue(String beforeValue) { this.beforeValue = beforeValue; }
    public String getAfterValue() { return afterValue; }
    public void setAfterValue(String afterValue) { this.afterValue = afterValue; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
