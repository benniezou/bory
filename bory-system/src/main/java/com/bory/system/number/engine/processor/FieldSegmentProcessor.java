package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 业务字段片段：取 source_field 指向的上下文值（如 purchaseType）
 *
 * @author bory
 */
@Component
public class FieldSegmentProcessor extends AbstractFieldSegmentProcessor
{
    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.FIELD;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        return requireValue(segment, context, null);
    }
}
