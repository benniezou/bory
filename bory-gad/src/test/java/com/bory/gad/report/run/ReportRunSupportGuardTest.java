package com.bory.gad.report.run;

import com.bory.common.exception.ServiceException;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.service.impl.ReportRunSupport;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** GAD-11 批次9B 公共支撑校验：公司/枚举/JSON/币种/时区/Cron/分页/原因收口。 */
class ReportRunSupportGuardTest {

    private static void assertMessage(String expected, org.junit.jupiter.api.function.Executable call) {
        ServiceException ex = assertThrows(ServiceException.class, call);
        assertTrue(ex.getMessage().contains(expected), "实际消息：" + ex.getMessage());
    }

    @Test
    void resolveCompany_requiresPositiveAndConsistentCompany() {
        assertMessage("缺少公司ID", () -> ReportRunSupport.requireCompany(null));
        assertMessage("缺少公司ID", () -> ReportRunSupport.requireCompany(0L));
        assertEquals(1L, ReportRunSupport.resolveCompany(1L, null));
        assertEquals(1L, ReportRunSupport.resolveCompany(null, 1L));
        assertEquals(1L, ReportRunSupport.resolveCompany(1L, 1L));
        assertMessage("公司ID不一致", () -> ReportRunSupport.resolveCompany(1L, 2L));
        assertMessage("缺少公司ID", () -> ReportRunSupport.resolveCompany(-1L, null));
        assertMessage("缺少公司ID", () -> ReportRunSupport.resolveCompany(null, -1L));
    }

    @Test
    void normalizeRequired_upperCasesAndValidatesAllowedSet() {
        assertEquals("ACTIVE", ReportRunSupport.normalizeRequired(" active ", Set.of("ACTIVE"), "状态"));
        assertMessage("状态不能为空", () -> ReportRunSupport.normalizeRequired(" ", Set.of("ACTIVE"), "状态"));
        assertMessage("状态不正确：BAD", () -> ReportRunSupport.normalizeRequired("bad", Set.of("ACTIVE"), "状态"));
        assertNull(ReportRunSupport.normalizeOptionalOrNull(null, Set.of("ACTIVE"), "状态"));
        assertEquals("ACTIVE", ReportRunSupport.normalizeOptionalOrNull("Active", Set.of("ACTIVE"), "状态"));
        assertMessage("状态不正确：BAD", () -> ReportRunSupport.normalizeOptionalOrNull("BAD", Set.of("ACTIVE"), "状态"));
    }

    @Test
    void checkOptionalIdFlagAndNonNegativeLong_guardBoundaries() {
        ReportRunSupport.checkOptionalId(null, "报表ID");
        ReportRunSupport.checkOptionalId(5L, "报表ID");
        assertMessage("报表ID格式不正确", () -> ReportRunSupport.checkOptionalId(0L, "报表ID"));
        assertEquals(0, ReportRunSupport.flag(null, 0, "默认标志"));
        assertEquals(1, ReportRunSupport.flag(1, 0, "默认标志"));
        assertMessage("默认标志只能为 0 或 1", () -> ReportRunSupport.flag(2, 0, "默认标志"));
        assertEquals(0L, ReportRunSupport.nonNegativeLong(null, 0L, "行数"));
        assertEquals(15L, ReportRunSupport.nonNegativeLong(15L, 0L, "行数"));
        assertMessage("行数不能为负数", () -> ReportRunSupport.nonNegativeLong(-1L, 0L, "行数"));
        assertMessage("行数不能为空", () -> ReportRunSupport.requirePositiveLong(null, "行数"));
    }

    @Test
    void pageNumAndPageSize_defaultAndCap() {
        assertEquals(1L, ReportRunSupport.pageNum(0L));
        assertEquals(3L, ReportRunSupport.pageNum(3L));
        assertEquals(10L, ReportRunSupport.pageSize(0L));
        assertEquals(200L, ReportRunSupport.pageSize(500L));
        assertEquals(50L, ReportRunSupport.pageSize(50L));
    }

    @Test
    void reasonOrDefault_trimsFallsBackAndRejectsTooLong() {
        assertEquals("默认原因", ReportRunSupport.reasonOrDefault(null, "默认原因"));
        assertEquals("默认原因", ReportRunSupport.reasonOrDefault("  ", "默认原因"));
        assertEquals("自定义", ReportRunSupport.reasonOrDefault(" 自定义 ", "默认原因"));
        String tooLong = "x".repeat(ReportRunConstants.REASON_MAX_LEN + 1);
        assertMessage("操作原因超长，最多 " + ReportRunConstants.REASON_MAX_LEN + " 字符",
                () -> ReportRunSupport.reasonOrDefault(tooLong, "默认原因"));
        assertEquals("abc", ReportRunSupport.truncate("abcdef", 3));
        assertEquals("abc", ReportRunSupport.truncate("abc", 3));
        assertNull(ReportRunSupport.truncate(null, 3));
    }

    @Test
    void normalizeJsonOrNull_acceptsOnlyValidJsonAndLengthBound() {
        assertNull(ReportRunSupport.normalizeJsonOrNull("  ", 100, "筛选配置"));
        assertEquals("{\"a\":1}", ReportRunSupport.normalizeJsonOrNull(" {\"a\":1} ", 100, "筛选配置"));
        assertEquals("[1,2]", ReportRunSupport.normalizeJsonOrNull("[1,2]", 100, "列配置"));
        assertMessage("筛选配置必须是合法的 JSON", () -> ReportRunSupport.normalizeJsonOrNull("{bad", 100, "筛选配置"));
        assertMessage("筛选配置必须是合法的 JSON", () -> ReportRunSupport.normalizeJsonOrNull("null", 100, "筛选配置"));
        assertMessage("筛选配置超长，最多 5 字符",
                () -> ReportRunSupport.normalizeJsonOrNull("{\"abcdef\":1}", 5, "筛选配置"));
        assertMessage("字段快照不能为空", () -> ReportRunSupport.normalizeJsonRequired(null, 100, "字段快照"));
    }

    @Test
    void normalizeJsonObjectOrArrayRequired_rejectsScalarAndEmpty() {
        assertEquals("{\"a\":1}", ReportRunSupport.normalizeJsonObjectOrArrayRequired("{\"a\":1}", 100, "快照"));
        assertEquals("[1]", ReportRunSupport.normalizeJsonObjectOrArrayRequired("[1]", 100, "快照"));
        assertMessage("快照不能为空", () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired(" ", 100, "快照"));
        assertMessage("快照必须是 JSON 对象或数组",
                () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired("\"text\"", 100, "快照"));
        assertMessage("快照必须是 JSON 对象或数组",
                () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired("123", 100, "快照"));
        assertMessage("快照不能为空", () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired("{}", 100, "快照"));
        assertMessage("快照不能为空", () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired("[]", 100, "快照"));
        assertMessage("快照必须是合法的 JSON", () -> ReportRunSupport.normalizeJsonObjectOrArrayRequired("[1,", 100, "快照"));
    }

    @Test
    void requireCurrencyCode_enforcesThreeUpperLetters() {
        assertEquals("CNY", ReportRunSupport.requireCurrencyCode(" cny "));
        assertEquals("USD", ReportRunSupport.requireCurrencyCode("USD"));
        assertMessage("基础币种不能为空", () -> ReportRunSupport.requireCurrencyCode(null));
        assertMessage("基础币种必须为 3 位大写字母代码：US", () -> ReportRunSupport.requireCurrencyCode("US"));
        assertMessage("基础币种必须为 3 位大写字母代码：US1", () -> ReportRunSupport.requireCurrencyCode("us1"));
    }

    @Test
    void normalizeTimezone_defaultsAndValidatesIanaZone() {
        assertEquals(ReportRunConstants.DEFAULT_TIMEZONE, ReportRunSupport.normalizeTimezone(null));
        assertEquals(ReportRunConstants.DEFAULT_TIMEZONE, ReportRunSupport.normalizeTimezone("  "));
        assertEquals("Asia/Shanghai", ReportRunSupport.normalizeTimezone(" Asia/Shanghai "));
        assertEquals("UTC", ReportRunSupport.normalizeTimezone("UTC"));
        assertMessage("时区编码不正确：Bad/Zone", () -> ReportRunSupport.normalizeTimezone("Bad/Zone"));
        assertMessage("时区编码超长，最多 " + ReportRunConstants.TIMEZONE_MAX_LEN + " 字符",
                () -> ReportRunSupport.normalizeTimezone("A".repeat(ReportRunConstants.TIMEZONE_MAX_LEN + 1)));
    }

    @Test
    void validateCronExpression_requiresFiveToSevenSafeFields() {
        assertEquals("0 0 2 * * ?", ReportRunSupport.validateCronExpression(" 0 0 2 * * ? "));
        assertEquals("0 */5 * * * *", ReportRunSupport.validateCronExpression("0 */5 * * * *"));
        assertMessage("Cron 表达式不能为空", () -> ReportRunSupport.validateCronExpression(" "));
        assertMessage("Cron 表达式必须为 5 至 7 段（秒 分 时 日 月 周 年）",
                () -> ReportRunSupport.validateCronExpression("0 0 2 *"));
        assertMessage("Cron 表达式必须为 5 至 7 段（秒 分 时 日 月 周 年）",
                () -> ReportRunSupport.validateCronExpression("0 0 2 * * ? * 2026"));
        assertMessage("Cron 表达式包含非法字符：@daily", () -> ReportRunSupport.validateCronExpression("0 0 2 * * @daily"));
        assertMessage("Cron 表达式超长，最多 " + ReportRunConstants.EXPRESSION_MAX_LEN + " 字符",
                () -> ReportRunSupport.validateCronExpression("0 ".repeat(ReportRunConstants.EXPRESSION_MAX_LEN + 1) + "* * *"));
    }

    @Test
    void normalizeExpression_delegatesForCronAndTrimsForOthers() {
        assertEquals("0 0 3 * * ?", ReportRunSupport.normalizeExpression(" 0 0 3 * * ? ", true));
        assertNull(ReportRunSupport.normalizeExpression("   ", false));
        assertEquals("MONTHLY:1,15", ReportRunSupport.normalizeExpression(" MONTHLY:1,15 ", false));
        assertMessage("Cron 表达式不能为空", () -> ReportRunSupport.normalizeExpression(null, true));
        assertMessage("调度表达式超长，最多 " + ReportRunConstants.EXPRESSION_MAX_LEN + " 字符",
                () -> ReportRunSupport.normalizeExpression("z".repeat(ReportRunConstants.EXPRESSION_MAX_LEN + 1), false));
    }

    @Test
    void stringHelpers_trimUpperAndFallback() {
        assertNull(ReportRunSupport.trimToNull(" "));
        assertEquals("x", ReportRunSupport.trimToNull(" x "));
        assertNull(ReportRunSupport.upperOrNull(null));
        assertEquals("AB", ReportRunSupport.upperOrNull(" ab "));
        assertEquals("1", ReportRunSupport.str(1L));
        assertNull(ReportRunSupport.str(null));
        assertEquals("a", ReportRunSupport.firstNonBlank("a", "b"));
        assertEquals("b", ReportRunSupport.firstNonBlank(" ", "b"));
        assertNull(ReportRunSupport.firstNonBlank(null, " "));
    }
}
