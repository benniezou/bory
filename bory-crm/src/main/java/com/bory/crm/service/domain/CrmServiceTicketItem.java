package com.bory.crm.service.domain;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 客户服务问题明细（crm_service_ticket_item），无 version，随主单快照保存。
 */
@TableName("crm_service_ticket_item")
public class CrmServiceTicketItem extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("ticket_id")
    private Long ticketId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField(value = "problem_category", updateStrategy = FieldStrategy.ALWAYS)
    private String problemCategory;

    @TableField(value = "product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long productId;

    @TableField(value = "product_code", updateStrategy = FieldStrategy.ALWAYS)
    private String productCode;

    @TableField(value = "product_name", updateStrategy = FieldStrategy.ALWAYS)
    private String productName;

    @TableField(value = "specification", updateStrategy = FieldStrategy.ALWAYS)
    private String specification;

    @TableField(value = "batch_code", updateStrategy = FieldStrategy.ALWAYS)
    private String batchCode;

    @TableField(value = "affected_quantity", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal affectedQuantity;

    @TableField(value = "affected_unit", updateStrategy = FieldStrategy.ALWAYS)
    private String affectedUnit;

    @TableField(value = "problem_description", updateStrategy = FieldStrategy.ALWAYS)
    private String problemDescription;

    @TableField(value = "customer_requirement", updateStrategy = FieldStrategy.ALWAYS)
    private String customerRequirement;

    public Long getTicketId() { return ticketId; }
    public void setTicketId(Long ticketId) { this.ticketId = ticketId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public String getProblemCategory() { return problemCategory; }
    public void setProblemCategory(String problemCategory) { this.problemCategory = problemCategory; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getBatchCode() { return batchCode; }
    public void setBatchCode(String batchCode) { this.batchCode = batchCode; }
    public BigDecimal getAffectedQuantity() { return affectedQuantity; }
    public void setAffectedQuantity(BigDecimal affectedQuantity) { this.affectedQuantity = affectedQuantity; }
    public String getAffectedUnit() { return affectedUnit; }
    public void setAffectedUnit(String affectedUnit) { this.affectedUnit = affectedUnit; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public String getCustomerRequirement() { return customerRequirement; }
    public void setCustomerRequirement(String customerRequirement) { this.customerRequirement = customerRequirement; }
}
