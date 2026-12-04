package com.bory.system.number.engine;

import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.alibaba.fastjson2.JSON;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.dto.NumberCondition;
import com.bory.system.number.dto.NumberConditionConfig;

/**
 * 规则条件评估器
 * <p>
 * 第一版支持 AND/OR 组合与 EQ/NE/IN/NOT_IN/IS_NULL/NOT_NULL 六种操作符；
 * 空配置视为无条件匹配。条件字段缺失时，除 IS_NULL 外一律判定为不匹配（规则不吃到别的业务头上）。
 *
 * @author bory
 */
@Component
public class NumberConditionEvaluator
{
    private static final String OP_AND = "AND";

    private static final String OP_OR = "OR";

    private static final String C_EQ = "EQ";

    private static final String C_NE = "NE";

    private static final String C_IN = "IN";

    private static final String C_NOT_IN = "NOT_IN";

    private static final String C_IS_NULL = "IS_NULL";

    private static final String C_NOT_NULL = "NOT_NULL";

    /**
     * 判断上下文是否满足规则条件
     */
    public boolean matches(String conditionConfigJson, Map<String, Object> context)
    {
        NumberConditionConfig config = parse(conditionConfigJson);
        if (config == null || config.getConditions() == null || config.getConditions().isEmpty())
        {
            return true;
        }
        boolean orMode = OP_OR.equalsIgnoreCase(StringUtils.trimToEmpty(config.getOperator()));
        for (NumberCondition condition : config.getConditions())
        {
            boolean hit = evalCondition(condition, context);
            if (orMode && hit)
            {
                return true;
            }
            if (!orMode && !hit)
            {
                return false;
            }
        }
        // AND：全部命中返回 true；OR：全部未命中返回 false
        return !orMode;
    }

    /**
     * 发布前校验：JSON 结构与操作符必须合法（字段白名单由规则服务另行校验）
     */
    public void validate(String conditionConfigJson)
    {
        NumberConditionConfig config = parse(conditionConfigJson);
        if (config == null || config.getConditions() == null)
        {
            return;
        }
        String group = StringUtils.trimToEmpty(config.getOperator());
        if (StringUtils.isNotEmpty(group) && !OP_AND.equalsIgnoreCase(group) && !OP_OR.equalsIgnoreCase(group))
        {
            throw new ServiceException("条件组合方式仅支持 AND/OR");
        }
        for (NumberCondition condition : config.getConditions())
        {
            if (condition == null || StringUtils.isEmpty(condition.getField()))
            {
                throw new ServiceException("条件字段不能为空");
            }
            String operator = StringUtils.trimToEmpty(condition.getOperator()).toUpperCase();
            if (!C_EQ.equals(operator) && !C_NE.equals(operator) && !C_IN.equals(operator)
                    && !C_NOT_IN.equals(operator) && !C_IS_NULL.equals(operator) && !C_NOT_NULL.equals(operator))
            {
                throw new ServiceException(String.format("条件操作符【%s】不受支持", condition.getOperator()));
            }
            if ((C_EQ.equals(operator) || C_NE.equals(operator) || C_IN.equals(operator) || C_NOT_IN.equals(operator))
                    && condition.getValue() == null)
            {
                throw new ServiceException(String.format("条件【%s】缺少比较值", condition.getField()));
            }
        }
    }

    private NumberConditionConfig parse(String json)
    {
        if (StringUtils.isBlank(json))
        {
            return null;
        }
        try
        {
            return JSON.parseObject(json, NumberConditionConfig.class);
        }
        catch (Exception e)
        {
            throw new ServiceException("规则条件配置不是合法的 JSON：" + e.getMessage());
        }
    }

    private boolean evalCondition(NumberCondition condition, Map<String, Object> context)
    {
        if (condition == null)
        {
            return false;
        }
        String field = StringUtils.trimToEmpty(condition.getField());
        String operator = StringUtils.trimToEmpty(condition.getOperator()).toUpperCase();
        Object actual = context == null ? null : context.get(field);

        if (C_IS_NULL.equals(operator))
        {
            return isNullValue(actual);
        }
        if (C_NOT_NULL.equals(operator))
        {
            return !isNullValue(actual);
        }
        if (isNullValue(actual))
        {
            return false;
        }
        String actualText = String.valueOf(actual).trim();
        if (C_EQ.equals(operator))
        {
            return actualText.equalsIgnoreCase(condition.getValue() == null ? "" : String.valueOf(condition.getValue()).trim());
        }
        if (C_NE.equals(operator))
        {
            return !actualText.equalsIgnoreCase(condition.getValue() == null ? "" : String.valueOf(condition.getValue()).trim());
        }
        if (C_IN.equals(operator) || C_NOT_IN.equals(operator))
        {
            boolean contained = valueList(condition.getValue()).stream().anyMatch(actualText::equalsIgnoreCase);
            return C_IN.equals(operator) == contained;
        }
        throw new ServiceException(String.format("条件操作符【%s】不受支持", condition.getOperator()));
    }

    private boolean isNullValue(Object value)
    {
        return value == null || StringUtils.isEmpty(String.valueOf(value).trim());
    }

    private Collection<String> valueList(Object value)
    {
        if (value instanceof Collection<?> collection)
        {
            return collection.stream().filter(item -> item != null).map(item -> String.valueOf(item).trim()).toList();
        }
        return java.util.Arrays.stream(String.valueOf(value).split(","))
                .map(String::trim).filter(item -> !item.isEmpty()).toList();
    }
}
