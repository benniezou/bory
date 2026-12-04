package com.bory.system.number.engine.processor;

import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberSegmentProcessor;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 日期片段：按 format_pattern（yyyyMMdd/yyyyMM/yyMM…）格式化业务日
 *
 * @author bory
 */
@Component
public class DateSegmentProcessor implements NumberSegmentProcessor
{
    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.DATE;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        String pattern = StringUtils.trimToEmpty(segment.getFormatPattern());
        if (StringUtils.isEmpty(pattern))
        {
            pattern = StringUtils.trimToEmpty(segment.getSegmentValue());
        }
        if (StringUtils.isEmpty(pattern))
        {
            throw new ServiceException(String.format("片段【%s】未配置日期格式", segment.getSegmentName()));
        }
        try
        {
            return context.getBusinessDate().format(DateTimeFormatter.ofPattern(pattern));
        }
        catch (IllegalArgumentException | java.time.DateTimeException e)
        {
            throw new ServiceException(String.format("片段【%s】的日期格式【%s】无法解析",
                    segment.getSegmentName(), pattern));
        }
    }
}
