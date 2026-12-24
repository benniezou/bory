package com.bory.wecom.callback;

import static com.bory.wecom.callback.WecomCallbackTestVectors.CORP_ID;
import static com.bory.wecom.callback.WecomCallbackTestVectors.ENCODING_AES_KEY;
import static com.bory.wecom.callback.WecomCallbackTestVectors.PLAIN_XML;
import static com.bory.wecom.callback.WecomCallbackTestVectors.TOKEN;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import com.bory.dataproc.outbound.auth.CredentialResolver;
import com.bory.wecom.config.WecomProperties;

class WecomCallbackControllerTest
{
    private static final CredentialResolver RESOLVER = (tenant, key) -> switch (key)
    {
        case "WECOM_CALLBACK_TOKEN" -> TOKEN;
        case "WECOM_CALLBACK_AES_KEY" -> ENCODING_AES_KEY;
        default -> null;
    };

    private static WecomControllerFixture fixture()
    {
        WecomProperties props = new WecomProperties();
        props.setCorpId(CORP_ID);
        props.getCallback().setEnabled(true);
        WecomCallbackHandler handler = new WecomCallbackHandler(props, RESOLVER, List.of());
        return new WecomControllerFixture(new WecomCallbackController(handler, props), props);
    }

    private record WecomControllerFixture(WecomCallbackController controller, WecomProperties props)
    {
    }

    @Test
    void getVerifyUrlReturnsPlainEchostrWithinTextPlain()
    {
        var f = fixture();
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        String nonce = "get-nonce";
        String cipher = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID).encrypt("ECHO_OK");
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", f.props().getCallback().getPath());
        request.addParameter("msg_signature", sig);
        request.addParameter("timestamp", ts);
        request.addParameter("nonce", nonce);
        request.addParameter("echostr", cipher);

        ResponseEntity<String> response = f.controller().verifyUrl(request);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("text/plain;charset=UTF-8", response.getHeaders().getContentType().toString());
        assertEquals("ECHO_OK", response.getBody());

        request.setParameter("echostr", cipher.substring(0, cipher.length() - 2) + "xx");
        assertEquals(403, f.controller().verifyUrl(request).getStatusCode().value());
    }

    @Test
    void postDecryptsBodyAndReturnsDefaultReply()
    {
        var f = fixture();
        String ts = String.valueOf(System.currentTimeMillis() / 1000L);
        String nonce = "post-nonce";
        String cipher = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID).encrypt(PLAIN_XML);
        String sig = WecomCallbackSignature.sign(TOKEN, ts, nonce, cipher);
        String body = "<xml><Encrypt><![CDATA[" + cipher + "]]></Encrypt></xml>";

        MockHttpServletRequest request = new MockHttpServletRequest("POST", f.props().getCallback().getPath());
        request.addParameter("msg_signature", sig);
        request.addParameter("timestamp", ts);
        request.addParameter("nonce", nonce);
        request.setContent(body.getBytes(StandardCharsets.UTF_8));

        ResponseEntity<String> response = f.controller().receive(request);
        assertEquals(200, response.getStatusCode().value());
        assertEquals("success", response.getBody());

        request.setContent(("<xml><Encrypt><![CDATA[" + cipher.substring(0, 20) + "]]></Encrypt></xml>")
                .getBytes(StandardCharsets.UTF_8));
        assertEquals(403, f.controller().receive(request).getStatusCode().value());
    }

    @Test
    void oversizedBodyIsRejected()
    {
        var f = fixture();
        f.props().getCallback().setMaxBodyBytes(8);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", f.props().getCallback().getPath());
        request.setContent("0123456789".getBytes(StandardCharsets.UTF_8));
        assertEquals(403, f.controller().receive(request).getStatusCode().value());
    }
}
