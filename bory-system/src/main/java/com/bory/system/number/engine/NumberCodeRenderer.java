package com.bory.system.number.engine;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.enums.NumberSegmentType;

/**
 * 编码渲染器（§6.3 第 6 步）
 * <p>
 * 按 segment_order 拼接各片段；处理器按类型注册，新增片段类型不影响本类。
 *
 * @author bory
 */
@Component
public class NumberCodeRenderer
{
    private final Map<NumberSegmentType, NumberSegmentProcessor> processors = new EnumMap<>(NumberSegmentType.class);

    public NumberCodeRenderer(List<NumberSegmentProcessor> processorList)
    {
        for (NumberSegmentProcessor processor : processorList)
        {
            processors.put(processor.type(), processor);
        }
    }

    /**
     * 渲染完整编码
     */
    public String render(ResolvedNumberRule resolved, NumberRenderContext context)
    {
        StringBuilder code = new StringBuilder();
        for (SysNumberRuleSegment segment : resolved.getSegments())
        {
            if (segment.getEnabled() != null && segment.getEnabled().intValue() != 1)
            {
                continue;
            }
            NumberSegmentType type = NumberSegmentType.fromCode(segment.getSegmentType());
            if (type == null)
            {
                throw new ServiceException(String.format("片段【%s】的类型【%s】不受支持",
                        segment.getSegmentName(), segment.getSegmentType()));
            }
            NumberSegmentProcessor processor = processors.get(type);
            if (processor == null)
            {
                throw new ServiceException(String.format("片段类型【%s】没有可用的处理器", type));
            }
            String part = processor.render(segment, context);
            code.append(part == null ? "" : part);
        }
        if (code.length() == 0)
        {
            throw new ServiceException(String.format("编码规则【%s】渲染结果为空",
                    resolved.getRule().getRuleCode()));
        }
        return code.toString();
    }
}
