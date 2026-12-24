package com.bory.system.number.engine;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.system.number.dto.NumberCondition;
import com.bory.system.number.dto.NumberConditionConfig;
import com.bory.common.json.BoryJson;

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

    /** 无歧义的数字写法：不接受前导零编号（007）与科学计数，这两类按原文比 */
    private static final Pattern PLAIN_NUMBER = Pattern.compile("^[+-]?(?:0|[1-9]\\d*)(?:\\.\\d+)?$");

    /**
     * 条件值的规范文本（N-218）：发布期判「两套条件是否等价」与运行时判「上下文是否命中」
     * 必须同源，否则 1000 与 1000.00 会在发布期判不重叠、在运行时命中同一批单据。
     * <p>
     * 数字与无歧义的数字写法按数值归一（去尾零、展开科学计数）；带前导零的编号（"007"）与
     * 其它文本按 trim + 大写比，与 {@code valuesEqual} 的文本分支同口径。
     */
    public static String canonicalValue(Object value)
    {
        if (value == null)
        {
            return StringUtils.EMPTY;
        }
        if (value instanceof Number number)
        {
            return new BigDecimal(number.toString()).stripTrailingZeros().toPlainString();
        }
        String text = String.valueOf(value).trim();
        if (PLAIN_NUMBER.matcher(text).matches())
        {
            return new BigDecimal(text).stripTrailingZeros().toPlainString();
        }
        return StringUtils.upperCase(text);
    }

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
        boolean orMode = resolveOrMode(config.getOperator());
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
        resolveOrMode(config.getOperator());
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
            return BoryJson.codec().fromJson(json, NumberConditionConfig.class);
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
        if (C_EQ.equals(operator))
        {
            return valuesEqual(actual, condition.getValue());
        }
        if (C_NE.equals(operator))
        {
            return !valuesEqual(actual, condition.getValue());
        }
        if (C_IN.equals(operator) || C_NOT_IN.equals(operator))
        {
            boolean contained = valueList(condition.getValue()).stream().anyMatch(item -> valuesEqual(actual, item));
            return C_IN.equals(operator) == contained;
        }
        throw new ServiceException(String.format("条件操作符【%s】不受支持", condition.getOperator()));
    }

    /**
     * 组操作符白名单：空值按 AND，未知值直接报错。
     * <p>
     * 早先 matches 里只判 "OR"，其余一律按 AND，写错组合方式时规则会静默变严
     * （少发一段编码或整体不命中），而 validate 是拒绝的——两边口径必须同一处出口。
     */
    private boolean resolveOrMode(String operator)
    {
        String group = StringUtils.trimToEmpty(operator);
        if (StringUtils.isEmpty(group) || OP_AND.equalsIgnoreCase(group))
        {
            return false;
        }
        if (OP_OR.equalsIgnoreCase(group))
        {
            return true;
        }
        throw new ServiceException("条件组合方式仅支持 AND/OR");
    }

    /**
     * 条件值比较：任一侧是数字时按数值比，否则按文本比。
     * <p>
     * 规则 JSON 里的 1000 被 fastjson2 解成 Integer，而上下文放的是实体的
     * BigDecimal("1000.00")，纯文本比较会判不等、让规则静默落空；
     * 两侧都是字符串时仍按文本比，保住 "007" 与 "7" 这类带前导零的编号不被判等。
     */
    private boolean valuesEqual(Object actual, Object expected)
    {
        if (actual instanceof Number || expected instanceof Number)
        {
            BigDecimal left = toDecimal(actual);
            BigDecimal right = toDecimal(expected);
            if (left != null && right != null)
            {
                return left.compareTo(right) == 0;
            }
        }
        return String.valueOf(actual).trim().equalsIgnoreCase(String.valueOf(expected).trim());
    }

    private BigDecimal toDecimal(Object value)
    {
        if (value instanceof BigDecimal decimal)
        {
            return decimal;
        }
        if (value instanceof Number number)
        {
            return new BigDecimal(number.toString());
        }
        try
        {
            return new BigDecimal(String.valueOf(value).trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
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
