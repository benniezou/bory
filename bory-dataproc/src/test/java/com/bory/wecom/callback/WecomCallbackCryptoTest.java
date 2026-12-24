package com.bory.wecom.callback;

import static com.bory.wecom.callback.WecomCallbackTestVectors.CORP_ID;
import static com.bory.wecom.callback.WecomCallbackTestVectors.ENCODING_AES_KEY;
import static com.bory.wecom.callback.WecomCallbackTestVectors.ENCRYPT;
import static com.bory.wecom.callback.WecomCallbackTestVectors.NONCE;
import static com.bory.wecom.callback.WecomCallbackTestVectors.PLAIN_XML;
import static com.bory.wecom.callback.WecomCallbackTestVectors.SIGNATURE;
import static com.bory.wecom.callback.WecomCallbackTestVectors.TIMESTAMP;
import static com.bory.wecom.callback.WecomCallbackTestVectors.TOKEN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

class WecomCallbackCryptoTest
{
    @Test
    void officialVectorSignatureAndDecryptionMatch()
    {
        assertEquals(SIGNATURE, WecomCallbackSignature.sign(TOKEN, TIMESTAMP, NONCE, ENCRYPT));
        assertTrue(WecomCallbackSignature.verify(SIGNATURE, TOKEN, TIMESTAMP, NONCE, ENCRYPT));

        WecomCallbackCrypto crypto = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID);
        assertEquals(32, WecomCallbackCrypto.decodeAesKey(ENCODING_AES_KEY).length);
        assertEquals(PLAIN_XML, crypto.decrypt(SIGNATURE, TIMESTAMP, NONCE, ENCRYPT));
    }

    @Test
    void roundTripEncryptDecryptAndPassiveReply()
    {
        WecomCallbackCrypto crypto = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID);
        String plain = "<xml><MsgType><![CDATA[text]]></MsgType><Content><![CDATA[中文测试 & <ok>]]></Content></xml>";
        String cipher = crypto.encrypt(plain);
        String signature = WecomCallbackSignature.sign(TOKEN, TIMESTAMP, NONCE, cipher);
        assertEquals(plain, crypto.decrypt(signature, TIMESTAMP, NONCE, cipher));

        String replyXml = crypto.encryptReply(plain, TIMESTAMP, NONCE);
        String replyEncrypt = WecomCallbackEnvelope.extractEncrypt(replyXml);
        String replySignature = WecomCallbackSignature.sign(TOKEN, TIMESTAMP, NONCE, replyEncrypt);
        assertTrue(replyXml.contains("<MsgSignature><![CDATA[" + replySignature + "]]></MsgSignature>"));
        assertEquals(plain, crypto.decrypt(replySignature, TIMESTAMP, NONCE, replyEncrypt));
    }

    @Test
    void signatureOrCiphertextTamperingIsRejected()
    {
        WecomCallbackCrypto crypto = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID);
        assertEquals("SIGNATURE_MISMATCH", assertThrows(WecomCallbackException.class,
                () -> crypto.decrypt("0" + SIGNATURE.substring(1), TIMESTAMP, NONCE, ENCRYPT)).code());

        char[] tampered = ENCRYPT.toCharArray();
        tampered[10] = tampered[10] == 'A' ? 'B' : 'A';
        String badEncrypt = new String(tampered);
        // AES-CBC 本身不认证密文，防篡改依赖 msg_signature；用原签名解密篡改密文必须拒绝
        assertEquals("SIGNATURE_MISMATCH", assertThrows(WecomCallbackException.class,
                () -> crypto.decrypt(SIGNATURE, TIMESTAMP, NONCE, badEncrypt)).code());
        assertEquals("BAD_CIPHERTEXT", assertThrows(WecomCallbackException.class,
                () -> crypto.decryptEnvelope("not-base64!")).code());
    }

    @Test
    void receiveIdMismatchIsRejected()
    {
        WecomCallbackCrypto other = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, "wwothercorpid");
        assertEquals("RECEIVE_ID_MISMATCH", assertThrows(WecomCallbackException.class,
                () -> other.decrypt(SIGNATURE, TIMESTAMP, NONCE, ENCRYPT)).code());
    }

    @Test
    void invalidAesKeyIsRejected()
    {
        assertEquals("INVALID_AES_KEY", assertThrows(WecomCallbackException.class,
                () -> new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY.substring(0, 42), CORP_ID)).code());
        assertEquals("INVALID_AES_KEY", assertThrows(WecomCallbackException.class,
                () -> new WecomCallbackCrypto(TOKEN, "_" + ENCODING_AES_KEY.substring(1), CORP_ID)).code());
        assertEquals("INVALID_TOKEN", assertThrows(WecomCallbackException.class,
                () -> new WecomCallbackCrypto("t".repeat(33), ENCODING_AES_KEY, CORP_ID)).code());
    }

    @Test
    void oversizedMsgLengthIsRejected() throws Exception
    {
        WecomCallbackCrypto crypto = new WecomCallbackCrypto(TOKEN, ENCODING_AES_KEY, CORP_ID);
        byte[] plain = new byte[20 + CORP_ID.getBytes(StandardCharsets.UTF_8).length];
        plain[16] = 0x7F;
        plain[17] = (byte) 0xFF;
        plain[18] = (byte) 0xFF;
        plain[19] = (byte) 0xFF;
        System.arraycopy(CORP_ID.getBytes(StandardCharsets.UTF_8), 0, plain, 20,
                CORP_ID.getBytes(StandardCharsets.UTF_8).length);
        byte[] key = WecomCallbackCrypto.decodeAesKey(ENCODING_AES_KEY);
        int pad = 32 - (plain.length % 32);
        byte[] padded = java.util.Arrays.copyOf(plain, plain.length + pad);
        java.util.Arrays.fill(padded, plain.length, padded.length, (byte) pad);
        Cipher enc = Cipher.getInstance("AES/CBC/NoPadding");
        enc.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(key, 0, 16));
        String badCipher = Base64.getEncoder().encodeToString(enc.doFinal(padded));
        String sig = WecomCallbackSignature.sign(TOKEN, TIMESTAMP, NONCE, badCipher);
        assertEquals("BAD_PLAINTEXT", assertThrows(WecomCallbackException.class,
                () -> crypto.decrypt(sig, TIMESTAMP, NONCE, badCipher)).code());
    }
}
