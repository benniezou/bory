package com.bory.dataproc.outbound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.dataproc.outbound.openapi.OpenApiRejectException;
import com.bory.dataproc.outbound.openapi.OutboundOpenApiErrors;

/**
 * 投递阶段异常 -> 对外错误码的翻译表。
 *
 * <p>分类轴只有一条：<b>调用方改报文能不能自救</b>。能自救的是 400，「这个目标不让去」是 403，
 * 体积是 413，额度是 429，网关自己不行是 503。轴一歪，对端 SDK 就会在「重试」和「放弃」之间选错：
 * 把 403 翻成 500 是最糟的一种——它会让人无限重试一个永远不会变的策略拒绝。
 *
 * <p>这里的断言同时锁住字符串来源：翻译靠服务层文案里的方括号策略码，改文案会静默改变状态码，
 * 所以每条用例都写成「服务层真实抛出的那句话」。
 *
 * @author bory
 */
@DisplayName("外呼对外接入层：错误码翻译")
class OutboundOpenApiErrorsTest
{
    private static final String FALLBACK = "INVALID_REQUEST";

    private static OpenApiRejectException translate(String message)
    {
        return OutboundOpenApiErrors.from(new ServiceException(message), FALLBACK, 400);
    }

    private static void assertAnswer(String message, String code, int status)
    {
        OpenApiRejectException reject = translate(message);
        assertEquals(code, reject.getCode(), message);
        assertEquals(status, reject.getHttpStatus(), message);
    }

    @Test
    @DisplayName("已经是对外拒绝的原样透出，不二次包装")
    void directRejectPassesThrough()
    {
        OpenApiRejectException origin = new OpenApiRejectException("TARGET_NOT_ALLOWED", 403, "原话");
        assertSame(origin, OutboundOpenApiErrors.from(origin, FALLBACK, 400));
    }

    @Test
    @DisplayName("调用方自己能改掉的形态问题一律 400")
    void callerFixableCodesAre400()
    {
        assertAnswer("缺少租户标识[TENANT_MISSING]，拒绝投递", OpenApiRejectException.INVALID_REQUEST, 400);
        assertAnswer("未指定方法[METHOD_MISSING]", OpenApiRejectException.INVALID_REQUEST, 400);
        assertAnswer("方法不被允许[METHOD_NOT_ALLOWED]", OpenApiRejectException.INVALID_REQUEST, 400);
        assertAnswer("目标地址不合法[URL_MALFORMED]", OpenApiRejectException.INVALID_REQUEST, 400);
    }

    @Test
    @DisplayName("白名单与租户未配置是 403：改报文没用，要么换地址要么找运维登记")
    void policyRejectionsAre403()
    {
        assertAnswer("目标地址被策略拒绝[HOST_NOT_ALLOWED]，拒绝投递", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("租户未配置白名单[TENANT_NOT_CONFIGURED]，拒绝投递", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
    }

    @Test
    @DisplayName("地址安全校验的 TARGET_* 一律 403，不因层数不同给出两种状态码")
    void urlValidatorCodesAre403()
    {
        assertAnswer("目标地址被安全校验拒绝[TARGET_ADDRESS_BLOCKED]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("目标地址被安全校验拒绝[TARGET_DNS_UNRESOLDED]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("目标地址被安全校验拒绝[TARGET_PORT_NOT_ALLOWED]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("目标地址被安全校验拒绝[TARGET_SCHEME_NOT_ALLOWED]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("目标地址被安全校验拒绝[TARGET_USERINFO_NOT_ALLOWED]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
        assertAnswer("目标地址被安全校验拒绝[TARGET_HOST_MISSING]", OpenApiRejectException.TARGET_NOT_ALLOWED, 403);
    }

    @Test
    @DisplayName("同一个 URL 问题在策略层与地址层给出同一个状态码")
    void sameUrlProblemHasSameAnswer()
    {
        // 未剥前缀时这里会落 403（HOST 类）而策略层落 400，两条路径口径相反
        assertAnswer("目标地址被安全校验拒绝[TARGET_URL_MALFORMED]", OpenApiRejectException.INVALID_REQUEST, 400);
        assertAnswer("目标地址被安全校验拒绝[TARGET_URL_TOO_LONG]", OpenApiRejectException.INVALID_REQUEST, 400);
        assertAnswer("目标地址不合法[URL_TOO_LONG]", OpenApiRejectException.INVALID_REQUEST, 400);
    }

    @Test
    @DisplayName("体积、额度、时钟三类闸门分别给 413/429/503")
    void gatewaysOwnLimits()
    {
        assertAnswer("请求体超过上限 65536 字节，实际 100000", OpenApiRejectException.PAYLOAD_TOO_LARGE, 413);
        assertAnswer("该租户未完成外呼任务已达上限 2000，请稍后重试", OpenApiRejectException.QUOTA_EXCEEDED, 429);
        assertAnswer("该租户同步外呼并发已达上限 4，请稍后重试", OpenApiRejectException.QUOTA_EXCEEDED, 429);
        assertAnswer("数据库时钟不可用，拒绝投递外呼任务", OutboundOpenApiErrors.GATEWAY_UNAVAILABLE, 503);
    }

    @Test
    @DisplayName("凭据类请求头由调用方自己塞是 400 HEADER_NOT_ALLOWED")
    void credentialHeadersAre400()
    {
        assertAnswer("请求头含换行符: Authorization", OpenApiRejectException.HEADER_NOT_ALLOWED, 400);
        assertAnswer("请求头值过长: X-Api-Key", OpenApiRejectException.HEADER_NOT_ALLOWED, 400);
    }

    @Test
    @DisplayName("翻译不到的一律落 fallback，不给 500（500 会让对端以为是网关故障而无限重试）")
    void unknownMessagesFallBack()
    {
        OpenApiRejectException fallback = OutboundOpenApiErrors.from(
                new ServiceException("某个没登记的新文案"), "TARGET_NOT_ALLOWED", 403);
        assertEquals("TARGET_NOT_ALLOWED", fallback.getCode());
        assertEquals(403, fallback.getHttpStatus());

        // 非业务异常（不带可读文案）也走 fallback，而不是把内部堆栈形态透出去
        OpenApiRejectException opaque = OutboundOpenApiErrors.from(
                new IllegalStateException("NPE at ..."), FALLBACK, 400);
        assertEquals(FALLBACK, opaque.getCode());
        assertEquals(400, opaque.getHttpStatus());
        assertEquals("请求未能受理", opaque.getMessage());
    }

    @Test
    @DisplayName("新增策略码不会漂成 500：未知方括号码走 fallback")
    void unregisteredBracketCodeFallsBack()
    {
        assertAnswer("未来某天加的策略码[FUTURE_CODE]", FALLBACK, 400);
    }

    @Test
    @DisplayName("对外码集合是固定的，避免出现对端无法枚举的码")
    void machineCodesAreStableStrings()
    {
        assertEquals("UNAUTHORIZED", OpenApiRejectException.UNAUTHORIZED);
        assertEquals("TARGET_NOT_ALLOWED", OpenApiRejectException.TARGET_NOT_ALLOWED);
        assertEquals("QUOTA_EXCEEDED", OpenApiRejectException.QUOTA_EXCEEDED);
        assertEquals("PAYLOAD_TOO_LARGE", OpenApiRejectException.PAYLOAD_TOO_LARGE);
        assertEquals("HEADER_NOT_ALLOWED", OpenApiRejectException.HEADER_NOT_ALLOWED);
        assertEquals("INVALID_REQUEST", OpenApiRejectException.INVALID_REQUEST);
        assertEquals("TASK_NOT_FOUND", OpenApiRejectException.TASK_NOT_FOUND);
        assertEquals("GATEWAY_DISABLED", OutboundOpenApiErrors.GATEWAY_DISABLED);
        assertEquals("GATEWAY_UNAVAILABLE", OutboundOpenApiErrors.GATEWAY_UNAVAILABLE);
    }
}
