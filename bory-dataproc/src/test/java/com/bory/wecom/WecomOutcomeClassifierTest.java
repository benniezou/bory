package com.bory.wecom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.domain.OutboundOutcome;
import com.bory.dataproc.outbound.domain.OutboundResult;
import com.bory.dataproc.outbound.exec.CanonicalJson;
import com.bory.wecom.auth.WecomAccessTokenAuthStrategy;
import com.bory.wecom.config.WecomProperties;
import com.bory.wecom.service.WecomOutcomeClassifier;

/** 覆盖企业微信 errcode → OutboundOutcome 全矩阵与重试语义。 */
class WecomOutcomeClassifierTest
{
    private static final String URL = "https://qyapi.weixin.qq.com/cgi-bin/message/send";

    private final WecomOutcomeClassifier classifier =
            new WecomOutcomeClassifier(new CanonicalJson(), new WecomProperties());

    @Test
    void successDoesNotAlterResult()
    {
        OutboundResult raw = raw("{\"errcode\":0,\"errmsg\":\"ok\",\"msgid\":\"m1\"}");
        assertNull(classifier.classify(raw, WecomAccessTokenAuthStrategy.TYPE, URL));
        assertTrue(raw.success());
    }

    @Test
    void tokenInvalidIsRetryableAndCarriesStableCode()
    {
        for (int code : new int[] { 40014, 42001 })
        {
            OutboundResult r = classifier.classify(raw("{\"errcode\":" + code + ",\"errmsg\":\"x\"}"),
                    WecomAccessTokenAuthStrategy.TYPE, URL);
            assertEquals(OutboundOutcome.WECOM_TOKEN_INVALID, r.outcome());
            assertEquals("WECOM_" + code, r.errorCode());
            assertTrue(r.retryable());
            assertFalse(r.success());
        }
    }

    @Test
    void rateLimitAndBusyAreRetryable()
    {
        OutboundResult limited = classifier.classify(raw("{\"errcode\":45009,\"errmsg\":\"api freq out of limit\"}"),
                WecomAccessTokenAuthStrategy.TYPE, URL);
        assertEquals(OutboundOutcome.WECOM_RATE_LIMITED, limited.outcome());
        assertTrue(limited.retryable());

        OutboundResult busy = classifier.classify(raw("{\"errcode\":-1,\"errmsg\":\"system busy\"}"),
                WecomAccessTokenAuthStrategy.TYPE, URL);
        assertEquals(OutboundOutcome.WECOM_BUSY, busy.outcome());
        assertTrue(busy.retryable());
    }

    @Test
    void configAndBusinessErrorsArePermanent()
    {
        for (int code : new int[] { 40001, 40013, 40056, 60020, 81013, 40058 })
        {
            OutboundResult r = classifier.classify(raw("{\"errcode\":" + code + ",\"errmsg\":\"hint: internal\"}"),
                    WecomAccessTokenAuthStrategy.TYPE, URL);
            assertEquals(OutboundOutcome.HTTP_ERROR, r.outcome());
            assertEquals("WECOM_" + code, r.errorCode());
            assertFalse(r.retryable(), "errcode=" + code + " 不应重试");
            assertFalse(r.errorMessage().contains("internal"), "errmsg 不应原样回传");
        }
    }

    @Test
    void ignoresNonWecomTargetAndMalformedBody()
    {
        OutboundResult raw = raw("{\"errcode\":40014}");
        assertNull(classifier.classify(raw, "HMAC_SHA256", "https://partner.example.com/hook"));
        assertNull(classifier.classify(raw("not-json"), WecomAccessTokenAuthStrategy.TYPE, URL));
        assertNull(classifier.classify(raw("{}"), WecomAccessTokenAuthStrategy.TYPE, URL));
    }

    private static OutboundResult raw(String body)
    {
        return OutboundResult.ok(200, Map.of(), body, body.length(), false, 1L);
    }
}
