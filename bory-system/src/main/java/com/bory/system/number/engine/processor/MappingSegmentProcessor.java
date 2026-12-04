package com.bory.system.number.engine.processor;

import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 自定义映射片段：取 source_field，再按 mapping_config 一对一转换
 *
 * @author bory
 */
@Component
public class MappingSegmentProcessor extends AbstractFieldSegmentProcessor
{
    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.MAPPING;
    }

    @Override
    public String render(SysNumberRuleSegment segment, NumberRenderContext context)
    {
        String value = requireValue(segment, context, null);
        // 预览占位符不参与映射：映射表里不可能有 [field] 这样的键
        if (isPlaceholder(value))
        {
            return value;
        }
        if (StringUtils.isEmpty(StringUtils.trimToEmpty(segment.getMappingConfig())))
        {
            throw new ServiceException(String.format("片段【%s】未配置映射关系", segment.getSegmentName()));
        }
        return CategorySegmentProcessor.applyMapping(segment, value);
    }
}
