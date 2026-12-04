package com.bory.system.number.engine.processor;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.domain.SysNumberRuleSegment;
import com.bory.system.number.engine.NumberRenderContext;
import com.bory.system.number.engine.NumberSegmentProcessor;

/**
 * 业务字段类片段的公共基类
 * <p>
 * 统一「取值 → 非空校验 → 去噪」流程：编码里不允许出现空白字符，
 * 空值直接报错而不是生成残缺编码。
 *
 * @author bory
 */
public abstract class AbstractFieldSegmentProcessor implements NumberSegmentProcessor
{
    /** 片段配置的取值字段，缺省时用 defaultField */
    protected String resolveField(SysNumberRuleSegment segment, String defaultField)
    {
        String field = StringUtils.trimToEmpty(segment.getSourceField());
        return StringUtils.isEmpty(field) ? defaultField : field;
    }

    /**
     * 从上下文取字段值并清洗；缺失直接抛，避免生成缺段编码。
     * 预览模式下缺失值返回 [field] 占位符，便于管理员在条件未填全时查看编码骨架。
     */
    protected String requireValue(SysNumberRuleSegment segment, NumberRenderContext context, String defaultField)
    {
        String field = resolveField(segment, defaultField);
        if (StringUtils.isEmpty(field))
        {
            throw new ServiceException(String.format("片段【%s】未配置来源字段", segment.getSegmentName()));
        }
        Object raw = context.getContext() == null ? null : context.getContext().get(field);
        String value = raw == null ? null : String.valueOf(raw).trim();
        if (StringUtils.isEmpty(value))
        {
            if (context.isPreviewMode())
            {
                return "[" + field + "]";
            }
            throw new ServiceException(String.format("编码上下文缺少字段【%s】的值（片段【%s】）",
                    field, segment.getSegmentName()));
        }
        return sanitize(value, field);
    }

    /**
     * 是否为预览占位符（[field] 形式），占位符不参与映射转换
     */
    protected boolean isPlaceholder(String value)
    {
        return value != null && value.length() > 2 && value.charAt(0) == '['
                && value.charAt(value.length() - 1) == ']';
    }

    /**
     * 去噪：去掉全部空白字符并限制长度，防止编码断段
     */
    protected String sanitize(String value, String field)
    {
        String cleaned = value.replaceAll("\\s+", "");
        if (cleaned.length() > 50)
        {
            throw new ServiceException(String.format("字段【%s】的值超过 50 字符，不适合放入业务编码", field));
        }
        return cleaned;
    }
}
