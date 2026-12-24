package com.bory.gad.resource.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD办公资源形态转换明细（gad_resource_conversion_line）。
 */
@TableName("gad_resource_conversion_line")
public class ResourceConversionLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("conversion_id")
    private Long conversionId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("source_resource_id")
    private Long sourceResourceId;

    @TableField("target_resource_id")
    private Long targetResourceId;

    @TableField("converted_qty")
    private BigDecimal convertedQty;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getConversionId() { return conversionId; }
    public void setConversionId(Long conversionId) { this.conversionId = conversionId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getSourceResourceId() { return sourceResourceId; }
    public void setSourceResourceId(Long sourceResourceId) { this.sourceResourceId = sourceResourceId; }
    public Long getTargetResourceId() { return targetResourceId; }
    public void setTargetResourceId(Long targetResourceId) { this.targetResourceId = targetResourceId; }
    public BigDecimal getConvertedQty() { return convertedQty; }
    public void setConvertedQty(BigDecimal convertedQty) { this.convertedQty = convertedQty; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
