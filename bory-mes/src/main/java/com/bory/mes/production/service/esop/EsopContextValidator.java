package com.bory.mes.production.service.esop;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * §8.1 步骤3 上下文完整性校验（SopContextValidator 的 ESOP 落位）。
 * <p>
 * 必需维度仅：productId + operationSeq/operationName + contextTime + contextSource。
 * 路线/BOM/工位缺失不判 INCOMPLETE_CONTEXT（§8.2/C25：否则一期每一张工单都会不完整=上线即废）；
 * 缺失必需维度时的落库态为 INCOMPLETE_CONTEXT，不得解释成 ANY。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
@Component
public class EsopContextValidator
{
    /** 返回缺失项清单（空=完整）；错误码口径见 {@link #errorCode()} */
    public List<String> validate(EsopMatchContext context)
    {
        List<String> missing = new ArrayList<>();
        if (context == null)
        {
            missing.add("context");
            return missing;
        }
        if (context.getProductId() == null)
        {
            missing.add("productId");
        }
        if (context.getOperationSeq() == null && isBlank(context.getOperationName()))
        {
            missing.add("operation");
        }
        if (context.getContextTime() == null)
        {
            missing.add("contextTime");
        }
        if (isBlank(context.getContextSource()))
        {
            missing.add("contextSource");
        }
        return missing;
    }

    public String errorCode()
    {
        return "CONTEXT_REQUIRED_MISSING";
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.trim().isEmpty();
    }
}
