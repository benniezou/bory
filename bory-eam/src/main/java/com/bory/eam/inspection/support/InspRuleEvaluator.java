package com.bory.eam.inspection.support;

import com.bory.common.exception.ServiceException;
import com.bory.eam.inspection.constants.InspConstants;
import com.bory.eam.inspection.dto.InspRuleInput;
import com.bory.eam.inspection.dto.InspRuleOutcome;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 规则解释器：只解释白名单规则结构（OPTION/NUMBER/EXPRESSION），不执行任意脚本或 SQL。
 *
 * <p>规则快照示例：
 * <pre>
 * [{"ruleCode":"R1","ruleType":"NUMBER","resultLevel":"HIGH",
 *   "ruleExpression":{"min":0,"max":100,"minInclusive":true,"maxInclusive":true}}]
 * </pre>
 */
@Component
public class InspRuleEvaluator {

    private final InspSupport support;

    public InspRuleEvaluator(InspSupport support) {
        this.support = support;
    }

    public InspRuleOutcome evaluate(String ruleSnapshotJson, InspRuleInput input) {
        if (!StringUtils.hasText(ruleSnapshotJson)) {
            return new InspRuleOutcome(false, null, null);
        }
        JsonNode root = support.readJson(ruleSnapshotJson, "规则快照");
        if (root == null || root.isNull()) {
            return new InspRuleOutcome(false, null, null);
        }
        JsonNode rules = root.isArray() ? root : root.get("rules");
        if (rules == null || !rules.isArray() || rules.isEmpty()) {
            return new InspRuleOutcome(false, null, null);
        }
        boolean abnormal = false;
        String highest = null;
        List<String> reasons = new ArrayList<>();
        for (JsonNode rule : rules) {
            if (rule == null || !rule.isObject()) {
                continue;
            }
            if (rule.has("enabled") && !rule.get("enabled").asBoolean(true)) {
                continue;
            }
            String ruleType = rule.path("ruleType").asText("").trim().toUpperCase(Locale.ROOT);
            JsonNode expr = expression(rule.get("ruleExpression"));
            if (expr == null) {
                continue;
            }
            String level = rule.path("resultLevel").asText(InspConstants.LEVEL_MEDIUM).toUpperCase(Locale.ROOT);
            if (!InspConstants.LEVELS.contains(level)) {
                level = InspConstants.LEVEL_MEDIUM;
            }
            String reason = judge(ruleType, expr, input);
            if (reason != null) {
                abnormal = true;
                highest = higher(highest, level);
                reasons.add(rule.path("ruleName").asText(reason));
            }
        }
        if (!abnormal) {
            return new InspRuleOutcome(false, null, null);
        }
        return new InspRuleOutcome(true, highest == null ? InspConstants.LEVEL_MEDIUM : highest,
                String.join("；", reasons));
    }

    private JsonNode expression(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isTextual()) {
            try {
                return support.mapper().readTree(node.asText());
            } catch (Exception ex) {
                throw new ServiceException("规则表达式不是合法 JSON");
            }
        }
        return node;
    }

    private String judge(String ruleType, JsonNode expr, InspRuleInput input) {
        return switch (ruleType) {
            case InspConstants.RULE_OPTION -> judgeOption(expr, input);
            case InspConstants.RULE_NUMBER -> judgeNumber(expr, input);
            case InspConstants.RULE_EXPRESSION -> judgeExpression(expr, input);
            default -> null;
        };
    }

    private String judgeOption(JsonNode expr, InspRuleInput input) {
        List<String> actual = actualValues(input);
        List<String> abnormalValues = textArray(expr, "abnormalValues");
        String singleAbnormal = expr.path("abnormalValue").asText(null);
        if (StringUtils.hasText(singleAbnormal)) {
            abnormalValues.add(singleAbnormal);
        }
        if (!abnormalValues.isEmpty()) {
            for (String actualValue : actual) {
                if (abnormalValues.stream().anyMatch(v -> v.equalsIgnoreCase(actualValue))) {
                    return "命中异常选项：" + actualValue;
                }
            }
        }
        List<String> normalValues = textArray(expr, "normalValues");
        if (!normalValues.isEmpty()) {
            if (actual.isEmpty()) {
                return "未提供选项值";
            }
            for (String actualValue : actual) {
                if (normalValues.stream().noneMatch(v -> v.equalsIgnoreCase(actualValue))) {
                    return "不在正常选项范围：" + actualValue;
                }
            }
        }
        return null;
    }

    private String judgeNumber(JsonNode expr, InspRuleInput input) {
        BigDecimal actual = numeric(input);
        if (actual == null) {
            throw new ServiceException("数值型规则缺少有效数值结果");
        }
        BigDecimal min = decimal(expr.get("min"));
        BigDecimal max = decimal(expr.get("max"));
        boolean minInclusive = !expr.has("minInclusive") || expr.path("minInclusive").asBoolean(true);
        boolean maxInclusive = !expr.has("maxInclusive") || expr.path("maxInclusive").asBoolean(true);
        if (min != null) {
            int cmp = actual.compareTo(min);
            if (cmp < 0 || (!minInclusive && cmp == 0)) {
                return "数值小于允许下限 " + min.toPlainString();
            }
        }
        if (max != null) {
            int cmp = actual.compareTo(max);
            if (cmp > 0 || (!maxInclusive && cmp == 0)) {
                return "数值大于允许上限 " + max.toPlainString();
            }
        }
        return null;
    }

    private String judgeExpression(JsonNode expr, InspRuleInput input) {
        String operator = expr.path("operator").asText("").trim().toUpperCase(Locale.ROOT);
        if (!StringUtils.hasText(operator)) {
            throw new ServiceException("EXPRESSION 规则必须提供 operator");
        }
        BigDecimal actual = numeric(input);
        BigDecimal expected = optionalDecimal(expr.get("value"));
        BigDecimal upper = optionalDecimal(expr.get("value2"));
        if (actual != null && expected != null) {
            int cmp = actual.compareTo(expected);
            boolean hit = switch (operator) {
                case "GT" -> cmp > 0;
                case "GTE" -> cmp >= 0;
                case "LT" -> cmp < 0;
                case "LTE" -> cmp <= 0;
                case "EQ" -> cmp == 0;
                case "NE" -> cmp != 0;
                case "BETWEEN" -> upper != null && cmp >= 0 && actual.compareTo(upper) <= 0;
                case "NOT_BETWEEN" -> upper != null && (cmp < 0 || actual.compareTo(upper) > 0);
                default -> throw new ServiceException("不支持的规则操作符：" + operator);
            };
            return hit ? "命中规则条件 " + operator : null;
        }
        String actualText = firstText(input);
        String expectedText = expr.path("value").asText(null);
        if (actualText == null || expectedText == null) {
            throw new ServiceException("EXPRESSION 规则缺少可比较的值");
        }
        boolean equal = actualText.equalsIgnoreCase(expectedText);
        boolean hit = switch (operator) {
            case "EQ" -> equal;
            case "NE" -> !equal;
            default -> throw new ServiceException("字符串仅支持 EQ/NE 操作符");
        };
        return hit ? "命中规则条件 " + operator : null;
    }

    private List<String> actualValues(InspRuleInput input) {
        List<String> values = new ArrayList<>();
        if (input == null) {
            return values;
        }
        if (StringUtils.hasText(input.getValueJson())) {
            try {
                JsonNode node = support.mapper().readTree(input.getValueJson());
                if (node != null && node.isArray()) {
                    for (JsonNode item : node) {
                        if (item != null && !item.isNull()) {
                            values.add(item.asText());
                        }
                    }
                } else if (node != null && !node.isNull()) {
                    values.add(node.asText());
                }
            } catch (Exception ignored) {
                values.add(input.getValueJson().trim());
            }
        }
        if (values.isEmpty() && StringUtils.hasText(input.getValueText())) {
            values.add(input.getValueText().trim());
        }
        return values;
    }

    private String firstText(InspRuleInput input) {
        if (input == null) {
            return null;
        }
        List<String> values = actualValues(input);
        return values.isEmpty() ? null : values.get(0);
    }

    private BigDecimal numeric(InspRuleInput input) {
        if (input == null) {
            return null;
        }
        if (input.getNumericValue() != null) {
            return input.getNumericValue();
        }
        String text = firstText(input);
        if (!StringUtils.hasText(text)) {
            return null;
        }
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** EXPRESSION 规则允许字符串比较，非数值参数不视为非法配置。 */
    private BigDecimal optionalDecimal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode() || !StringUtils.hasText(node.asText())) {
            return null;
        }
        try {
            return new BigDecimal(node.asText().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private BigDecimal decimal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode() || !StringUtils.hasText(node.asText())) {
            return null;
        }
        try {
            return new BigDecimal(node.asText().trim());
        } catch (NumberFormatException ex) {
            throw new ServiceException("规则数值参数不合法：" + node.asText());
        }
    }

    private List<String> textArray(JsonNode expr, String field) {
        JsonNode node = expr.get(field);
        List<String> list = new ArrayList<>();
        if (node == null || node.isNull()) {
            return list;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (item != null && !item.isNull()) {
                    list.add(item.asText());
                }
            }
        } else if (node.isTextual()) {
            list.add(node.asText());
        }
        return list;
    }

    private String higher(String current, String candidate) {
        return rank(candidate) > rank(current) ? candidate : current;
    }

    private int rank(String level) {
        if (InspConstants.LEVEL_HIGH.equals(level)) return 3;
        if (InspConstants.LEVEL_MEDIUM.equals(level)) return 2;
        if (InspConstants.LEVEL_LOW.equals(level)) return 1;
        return 0;
    }
}
