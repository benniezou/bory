package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客离厂核对明细（表 gad_visitor_checkout_check，追加式明细，无 version/del_flag）。
 */
@TableName("gad_visitor_checkout_check")
public class VisitorCheckoutCheck implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String RESULT_MATCHED = "MATCHED";

    public static final String RESULT_MISSING = "MISSING";

    public static final String RESULT_DIFFERENT = "DIFFERENT";

    public static final String RESULT_EXEMPTED = "EXEMPTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("checkout_id")
    private Long checkoutId;

    @TableField("check_item_type")
    private String checkItemType;

    @TableField("source_record_id")
    private Long sourceRecordId;

    @TableField("check_result")
    private String checkResult;

    @TableField("check_description")
    private String checkDescription;

    @TableField("checked_by")
    private Long checkedBy;

    @TableField("checked_at")
    private LocalDateTime checkedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckoutId() { return checkoutId; }
    public void setCheckoutId(Long checkoutId) { this.checkoutId = checkoutId; }
    public String getCheckItemType() { return checkItemType; }
    public void setCheckItemType(String checkItemType) { this.checkItemType = checkItemType; }
    public Long getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(Long sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public String getCheckDescription() { return checkDescription; }
    public void setCheckDescription(String checkDescription) { this.checkDescription = checkDescription; }
    public Long getCheckedBy() { return checkedBy; }
    public void setCheckedBy(Long checkedBy) { this.checkedBy = checkedBy; }
    public LocalDateTime getCheckedAt() { return checkedAt; }
    public void setCheckedAt(LocalDateTime checkedAt) { this.checkedAt = checkedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
