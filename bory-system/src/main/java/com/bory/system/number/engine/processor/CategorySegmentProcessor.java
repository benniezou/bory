package com.bory.system.number.engine.processor;

import java.util.Map;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.NumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.enums.NumberSegmentType;
import com.bory.common.json.BoryJson;
import tools.jackson.core.type.TypeReference;

/**
 * 分类代码片段：默认取 context.categoryCode（可用 source_field 覆盖），
 * 可选 mapping_config 做分类到编码段落的映射（如 EQUIPMENT → EQP）
 *
 * @author bory
 */
@Component
public class CategorySegmentProcessor extends AbstractFieldSegmentProcessor
{
    private static final String DEFAULT_FIELD = "categoryCode";

    @Override
    public NumberSegmentType type()
    {
        return NumberSegmentType.CATEGORY;
    }

    @Override
    public String render(NumberRuleSegment segment, NumberRenderContext context)
    {
        String value = requireValue(segment, context, DEFAULT_FIELD);
        // 预览占位符不参与映射：映射表里不可能有 [field] 这样的键
        if (isPlaceholder(value))
        {
            return value;
        }
        return applyMapping(segment, value);
    }

    /**
     * 映射缺键时直接报错：静默回退原值会生成与规则预期不符的编码
     */
    static String applyMapping(NumberRuleSegment segment, String value)
    {
        String mappingJson = StringUtils.trimToEmpty(segment.getMappingConfig());
        if (StringUtils.isEmpty(mappingJson))
        {
            return value;
        }
        Map<String, Object> mapping;
        try
        {
            mapping = BoryJson.wire().fromJson(mappingJson, new TypeReference<Map<String, Object>>() {});
        }
        catch (Exception e)
        {
            throw new ServiceException(String.format("片段【%s】的映射配置不是合法 JSON", segment.getSegmentName()));
        }
        Object mapped = mapping.get(value);
        if (mapped == null)
        {
            throw new ServiceException(String.format("片段【%s】的映射配置未覆盖值【%s】",
                    segment.getSegmentName(), value));
        }
        return StringUtils.trimToEmpty(String.valueOf(mapped));
    }
}
