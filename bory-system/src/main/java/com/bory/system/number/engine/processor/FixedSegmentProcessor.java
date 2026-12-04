package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberSegmentProcessor;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 固定文本片段：取 segment_value 原样拼接（如 PO、MAT）
 *
 * @author bory
 */
@Component
public class FixedSegmentProcessor implements NumberSegmentProcessor
{
    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.FIXED;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        String text = StringUtils.trimToEmpty(segment.getSegmentValue());
        if (StringUtils.isEmpty(text))
        {
            throw new ServiceException(String.format("片段【%s】未配置固定文本", segment.getSegmentName()));
        }
        return text;
    }
}
