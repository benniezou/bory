package com.bory.sales.domain.vo;

import java.util.List;

/**
 * 销售订单导入结果
 * <p>
 * 导入为整单原子语义：errors 非空时不做任何写入，success=false；
 * warnings 为 WARN 模式下「无有效合约明细但已放行」等非阻断提示。
 * errors/warnings 均带 Excel 行号，供前端生成错误行报告下载。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class SalesOrderImportResult
{
    private boolean success;

    private Long orderId;

    private String orderNo;

    private int lineCount;

    private List<RowError> errors;

    private List<RowError> warnings;

    public static SalesOrderImportResult ok(Long orderId, String orderNo, int lineCount, List<RowError> warnings)
    {
        SalesOrderImportResult result = new SalesOrderImportResult();
        result.success = true;
        result.orderId = orderId;
        result.orderNo = orderNo;
        result.lineCount = lineCount;
        result.errors = List.of();
        result.warnings = warnings == null ? List.of() : warnings;
        return result;
    }

    public static SalesOrderImportResult failed(List<RowError> errors)
    {
        SalesOrderImportResult result = new SalesOrderImportResult();
        result.success = false;
        result.errors = errors;
        result.warnings = List.of();
        return result;
    }

    /** 单行提示：Excel 行号、物料料号、原因 */
    public record RowError(int rowNo, String materialCode, String reason)
    {
    }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public int getLineCount() { return lineCount; }
    public void setLineCount(int lineCount) { this.lineCount = lineCount; }

    public List<RowError> getErrors() { return errors; }
    public void setErrors(List<RowError> errors) { this.errors = errors; }

    public List<RowError> getWarnings() { return warnings; }
    public void setWarnings(List<RowError> warnings) { this.warnings = warnings; }
}
