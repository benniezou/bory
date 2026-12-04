package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberSegmentProcessor;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 流水号片段：输出已格式化的流水串（补零工作由流水分配器完成）
 *
 * @author bory
 */
@Component
public class SequenceSegmentProcessor implements NumberSegmentProcessor
{
    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.SEQUENCE;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        String formatted = StringUtils.trimToEmpty(context.getFormattedSequence());
        if (StringUtils.isEmpty(formatted))
        {
            throw new ServiceException("流水号片段渲染前必须完成流水分配");
        }
        return formatted;
    }
}
