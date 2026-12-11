package com.bory.inventory.domain.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 入库单校验结果
 * <p>
 * errors 非空即不允许提交/过账；warnings 只提示不拦截（如需检行会进入待检库存）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public class ReceiptValidationResultVO
{
    /** 是否通过 */
    private boolean passed;

    /** 错误信息（拦截） */
    private List<String> errors = new ArrayList<>();

    /** 提示信息（不拦截） */
    private List<String> warnings = new ArrayList<>();

    public boolean isPassed() { return passed; }
    public void setPassed(boolean passed) { this.passed = passed; }

    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }

    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }
}
