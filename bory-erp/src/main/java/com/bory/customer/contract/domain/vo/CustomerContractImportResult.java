package com.bory.customer.contract.domain.vo;

import java.util.List;

/**
 * 客户合约导入结果
 * <p>
 * 导入为整单原子语义：errors 非空时不做任何写入，success=false；
 * errors 按 Excel 行号给出，供前端生成错误行报告下载。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
public class CustomerContractImportResult
{
    private boolean success;

    private Long contractId;

    private String systemCode;

    private String contractNo;

    private int lineCount;

    private List<RowError> errors;

    public static CustomerContractImportResult ok(Long contractId, String systemCode, String contractNo, int lineCount)
    {
        CustomerContractImportResult result = new CustomerContractImportResult();
        result.success = true;
        result.contractId = contractId;
        result.systemCode = systemCode;
        result.contractNo = contractNo;
        result.lineCount = lineCount;
        result.errors = List.of();
        return result;
    }

    public static CustomerContractImportResult failed(List<RowError> errors)
    {
        CustomerContractImportResult result = new CustomerContractImportResult();
        result.success = false;
        result.errors = errors;
        return result;
    }

    /** 单行错误：Excel 行号、物料料号、失败原因 */
    public record RowError(int rowNo, String materialCode, String reason)
    {
    }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }

    public String getSystemCode() { return systemCode; }
    public void setSystemCode(String systemCode) { this.systemCode = systemCode; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public int getLineCount() { return lineCount; }
    public void setLineCount(int lineCount) { this.lineCount = lineCount; }

    public List<RowError> getErrors() { return errors; }
    public void setErrors(List<RowError> errors) { this.errors = errors; }
}
