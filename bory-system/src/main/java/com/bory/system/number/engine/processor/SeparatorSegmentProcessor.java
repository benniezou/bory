package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberSegmentProcessor;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 分隔符片段：取 segment_value，缺省 "-"
 *
 * @author bory
 */
@Component
public class SeparatorSegmentProcessor implements NumberSegmentProcessor
{
    private static final String DEFAULT_SEPARATOR = "-";

    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.SEPARATOR;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        String separator = StringUtils.trimToEmpty(segment.getSegmentValue());
        return StringUtils.isEmpty(separator) ? DEFAULT_SEPARATOR : separator;
    }
}
