package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 公司代码片段：默认取 context.companyCode，可用 source_field 覆盖
 *
 * @author bory
 */
@Component
public class CompanySegmentProcessor extends AbstractFieldSegmentProcessor
{
    private static final String DEFAULT_FIELD = "companyCode";

    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.COMPANY;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        return requireValue(segment, context, DEFAULT_FIELD);
    }
}
