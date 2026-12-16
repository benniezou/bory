package com.bory.fms.gl.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import com.bory.common.exception.ServiceException;
import com.bory.fms.constant.FinanceConstants;

import com.bory.fms.support.AmountUtils;
/**
 * 模板取数表达式求值器（自研递归下降，禁止脚本引擎/新依赖）。
 * <p>
 * 语法：
 * <pre>
 * expression := term (('+'|'-') term)*
 * term       := unary (('*'|'/') unary)*
 * unary      := '-' unary | primary
 * primary    := 十进制数字字面量 | 变量名 | '(' expression ')'
 * </pre>
 * 变量名 {@code [A-Za-z_][A-Za-z0-9_]*}，取值来自 {@code variables}。未知变量、除零、
 * 非法字符、括号不匹配、尾随垃圾一律抛 {@link ServiceException}，不做静默兜底；
 * 结果按 {@link AmountUtils} 口径 {@code scale(6)}（HALF_UP）。除法无法除尽时先按
 * {@code AMOUNT_SCALE + 6} 位中间精度计算再收敛到 6 位，避免 ArithmeticException。
 */
public final class SafeAmountExpression
{
    private static final int DIVISION_SCALE = FinanceConstants.AMOUNT_SCALE + 6;

    private SafeAmountExpression()
    {
    }

    /**
     * 计算表达式金额。
     *
     * @param expression 取数表达式，如 {@code "amount + tax - discount"}、{@code "(amount - tax) * 0.13"}
     * @param variables  变量取值，可空（可空时任何变量引用都视为未知变量）
     * @return 6 位小数金额（HALF_UP）
     */
    public static BigDecimal evaluate(String expression, Map<String, BigDecimal> variables)
    {
        if (expression == null || expression.trim().isEmpty())
        {
            throw new ServiceException("取数表达式不能为空");
        }
        return new Parser(expression, variables == null ? Map.of() : variables).parse();
    }

    private static final class Parser
    {
        private final String expression;
        private final Map<String, BigDecimal> variables;
        private int pos;

        private Parser(String expression, Map<String, BigDecimal> variables)
        {
            this.expression = expression;
            this.variables = variables;
        }

        private BigDecimal parse()
        {
            BigDecimal value = parseExpression();
            skipSpaces();
            if (pos < expression.length())
            {
                throw new ServiceException(String.format("取数表达式【%s】第 %d 个字符起存在无法识别的内容【%s】",
                        expression, pos + 1, expression.substring(pos)));
            }
            return AmountUtils.scale(value);
        }

        private BigDecimal parseExpression()
        {
            BigDecimal value = parseTerm();
            while (true)
            {
                skipSpaces();
                char operator = peek();
                if (operator == '+')
                {
                    pos++;
                    value = value.add(parseTerm());
                }
                else if (operator == '-')
                {
                    pos++;
                    value = value.subtract(parseTerm());
                }
                else
                {
                    return value;
                }
            }
        }

        private BigDecimal parseTerm()
        {
            BigDecimal value = parseUnary();
            while (true)
            {
                skipSpaces();
                char operator = peek();
                if (operator == '*')
                {
                    pos++;
                    value = value.multiply(parseUnary());
                }
                else if (operator == '/')
                {
                    pos++;
                    BigDecimal divisor = parseUnary();
                    if (divisor.signum() == 0)
                    {
                        throw new ServiceException(String.format("取数表达式【%s】不能除以零", expression));
                    }
                    value = value.divide(divisor, DIVISION_SCALE, RoundingMode.HALF_UP);
                }
                else
                {
                    return value;
                }
            }
        }

        private BigDecimal parseUnary()
        {
            skipSpaces();
            if (peek() == '-')
            {
                pos++;
                return parseUnary().negate();
            }
            return parsePrimary();
        }

        private BigDecimal parsePrimary()
        {
            skipSpaces();
            if (pos >= expression.length())
            {
                throw new ServiceException(String.format("取数表达式【%s】不完整：缺少操作数", expression));
            }
            char current = peek();
            if (current == '(')
            {
                pos++;
                BigDecimal value = parseExpression();
                skipSpaces();
                if (peek() != ')')
                {
                    throw new ServiceException(String.format("取数表达式【%s】括号不匹配", expression));
                }
                pos++;
                return value;
            }
            if (Character.isDigit(current))
            {
                return parseNumber();
            }
            if (isIdentifierStart(current))
            {
                return parseVariable();
            }
            throw new ServiceException(String.format("取数表达式【%s】第 %d 个字符【%s】非法",
                    expression, pos + 1, current));
        }

        private BigDecimal parseNumber()
        {
            int start = pos;
            while (pos < expression.length() && Character.isDigit(peek()))
            {
                pos++;
            }
            if (pos < expression.length() && peek() == '.')
            {
                pos++;
                while (pos < expression.length() && Character.isDigit(peek()))
                {
                    pos++;
                }
            }
            String text = expression.substring(start, pos);
            try
            {
                return new BigDecimal(text);
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException(String.format("取数表达式【%s】中的数字【%s】不合法", expression, text));
            }
        }

        private BigDecimal parseVariable()
        {
            int start = pos;
            while (pos < expression.length() && isIdentifierPart(peek()))
            {
                pos++;
            }
            String name = expression.substring(start, pos);
            BigDecimal value = variables.get(name);
            if (value == null)
            {
                throw new ServiceException(String.format("取数表达式【%s】引用了未知变量【%s】", expression, name));
            }
            return value;
        }

        private void skipSpaces()
        {
            while (pos < expression.length() && Character.isWhitespace(peek()))
            {
                pos++;
            }
        }

        private char peek()
        {
            return pos < expression.length() ? expression.charAt(pos) : '\0';
        }

        private static boolean isIdentifierStart(char value)
        {
            return (value >= 'A' && value <= 'Z') || (value >= 'a' && value <= 'z') || value == '_';
        }

        private static boolean isIdentifierPart(char value)
        {
            return isIdentifierStart(value) || (value >= '0' && value <= '9');
        }
    }
}
