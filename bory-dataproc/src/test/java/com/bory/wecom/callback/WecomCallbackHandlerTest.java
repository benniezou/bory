package com.bory.wecom.callback;

import static com.bory.wecom.callback.WecomCallbackTestVectors.CORP_ID;
import static com.bory.wecom.callback.WecomCallbackTestVectors.ENCODING_AES_KEY;
import static com.bory.wecom.callback.WecomCallbackTestVectors.PLAIN_XML;
import static com.bory.wecom.callback.WecomCallbackTestVectors.TOKEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.wecom.config.WecomCallbackProperties;
import com.bory.wecom.config.WecomProperties;

class WecomCallbackHandlerTest
{
    private static final CredentialResolver RESOLVER = (tenant, key) -> switch (key)
    {
        case "WECOM_CALLBACK_TOKEN" -> TOKEN;
        case "WECOM_CALLBACK_AES_KEY" -> ENCODING_AES_KEY;
        default -> null;
    };

    private static WecomProperties props()
    {
        WecomProperties props = new WecomProperties();
        props.setCorpId(CORP_ID);
        props.getCallback().setEnabled(true);
        return props;
    }

    private static String nowSeconds()
    {
        return String.valueOf(System.currentTimeMillis() / 1000L);
    }

    private static WecomCallbackCrypto crypto()
    {
        return new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID);
    }

    @Test
    void verifyUrlReturnsExactPlainEchostr()
    {
        String ts = nowSeconds();
        String nonce = "echo-nonce";
        String cipher = crypto().encrypt("ECHO_PLAIN_中文");
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        WecomCallbackHandler handler = new WecomCallbackHandler(props(), RESOLVER, List.of());

        assertEquals("ECHO_PLAIN_中文", handler.verifyUrl(
                new WecomCallbackRequest(sig, ts, nonce, cipher, null, "101.226.103.1")));
    }

    @Test
    void postDecryptsAndEncryptsPassiveReply()
    {
        String ts = nowSeconds();
        String nonce = "reply-nonce";
        String cipher = crypto().encrypt(PLAIN_XML);
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        String body = WecomCallbackEnvelope.passiveReplyXml(cipher, sig, ts, nonce);
        String replyPlain = "<xml><MsgType><![CDATA[text]]></MsgType><Content><![CDATA[收到]]></Content></xml>";
        WecomCallbackListener listener = (plain, timestamp, n) -> {
            assertEquals(PLAIN_XML, plain);
            return replyPlain;
        };
        WecomCallbackHandler handler = new WecomCallbackHandler(props(), RESOLVER, List.of(listener));

        String response = handler.handlePost(new WecomCallbackRequest(sig, ts, nonce, null, body, "101.226.103.2"));
        String replyCipher = WecomCallbackEnvelope.extractEncrypt(response);
        String replySig = WecomCallbackSignature.sign(TOKEN, ts, nonce, replyCipher);
        assertEquals(replyPlain, crypto().decrypt(replySig, ts, nonce, replyCipher));
    }

    @Test
    void postReturnsDefaultReplyWithoutListeners()
    {
        String ts = nowSeconds();
        String nonce = "default-nonce";
        String cipher = crypto().encrypt(PLAIN_XML);
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        String body = "{\"encrypt\":\"" + cipher + "\"}";
        WecomCallbackHandler handler = new WecomCallbackHandler(props(), RESOLVER, List.of());

        assertEquals("success", handler.handlePost(
                new WecomCallbackRequest(sig, ts, nonce, null, body, "101.226.103.3")));
    }

    @Test
    void rejectsBadSignatureReplayAndOversizedBody()
    {
        String ts = nowSeconds();
        String nonce = "guard-nonce";
        String cipher = crypto().encrypt(PLAIN_XML);
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        String body = "<xml><Encrypt><![CDATA[" + cipher + "]]></Encrypt></xml>";
        String badSig = (sig.charAt(0) == '0' ? "1" : "0") + sig.substring(1);
        WecomCallbackHandler handler = new WecomCallbackHandler(props(), RESOLVER, List.of());

        assertEquals("SIGNATURE_MISMATCH", assertThrows(WecomCallbackException.class,
                () -> handler.handlePost(new WecomCallbackRequest(badSig, ts, nonce, null, body, "1.2.3.4"))).code());
        assertEquals("success", handler.handlePost(new WecomCallbackRequest(sig, ts, nonce, null, body, "1.2.3.4")));
        assertEquals("REPLAY_DETECTED", assertThrows(WecomCallbackException.class,
                () -> handler.handlePost(new WecomCallbackRequest(sig, ts, nonce, null, body, "1.2.3.4"))).code());

        WecomProperties small = props();
        small.getCallback().setMaxBodyBytes(16);
        WecomCallbackHandler smallHandler = new WecomCallbackHandler(small, RESOLVER, List.of());
        assertEquals("BODY_TOO_LARGE", assertThrows(WecomCallbackException.class,
                () -> smallHandler.handlePost(new WecomCallbackRequest(sig, ts, "other", null, body, "1.2.3.4"))).code());
    }

    @Test
    void ipAllowlistAndFailClosedCredentials()
    {
        WecomProperties props = props();
        props.getCallback().setIpAllowlist(List.of("101.226.103.0/24"));
        WecomCallbackHandler ipHandler = new WecomCallbackHandler(props, RESOLVER, List.of());
        assertEquals("IP_NOT_ALLOWED", assertThrows(WecomCallbackException.class,
                () -> ipHandler.verifyUrl(new WecomCallbackRequest("sig", nowSeconds(), "n", "c", null, "203.0.113.9"))).code());

        WecomCallbackHandler noResolver = new WecomCallbackHandler(props(), (CredentialResolver) null, List.of());
        assertEquals("MISSING_CREDENTIAL_RESOLVER", assertThrows(WecomCallbackException.class,
                () -> noResolver.verifyUrl(new WecomCallbackRequest("sig", nowSeconds(), "n", "c", null, "1.2.3.4"))).code());

        WecomCallbackHandler noSecret = new WecomCallbackHandler(props(), (t, k) -> null, List.of());
        assertEquals("MISSING_CREDENTIAL", assertThrows(WecomCallbackException.class,
                () -> noSecret.verifyUrl(new WecomCallbackRequest("sig", nowSeconds(), "n", "c", null, "1.2.3.4"))).code());
    }

    @Test
    void customReceiveIdOverridesCorpId()
    {
        WecomCallbackProperties cfg = new WecomCallbackProperties();
        cfg.setReceiveId("suite-xyz");
        WecomProperties props = props();
        props.setCallback(cfg);
        String ts = nowSeconds();
        String nonce = "suite-nonce";
        WecomCallbackCrypto suiteCrypto = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, "suite-xyz");
        String cipher = suiteCrypto.encrypt("<xml><MsgType>event</MsgType></xml>");
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        WecomCallbackHandler handler = new WecomCallbackHandler(props,
                (t, k) -> "WECOM_CALLBACK_TOKEN".equals(k) ? TOKEN : ENCODING_AES_KEY,
                List.of(),
                new WecomCallbackReplayGuard(300, 10, Duration.ofSeconds(7200)),
                new WecomCallbackIpGuard(List.of()));
        assertTrue(handler.handlePost(new WecomCallbackRequest(sig, ts, nonce, null,
                "{\"encrypt\":\"" + cipher + "\"}", "1.2.3.4")).equals("success"));
    }
}
