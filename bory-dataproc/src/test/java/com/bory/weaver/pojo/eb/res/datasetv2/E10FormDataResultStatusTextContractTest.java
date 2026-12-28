package com.bory.weaver.pojo.eb.res.datasetv2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.bory.common.exception.ServiceException;
import com.bory.common.json.BoryJson;

import tools.jackson.databind.JsonNode;

/** E10FormDataResult.getStatusText() 的缺失、显式 null、正常值与序列化契约。 */
class E10FormDataResultStatusTextContractTest
{
    private static final String REQUEST_OK = "\"message\":{\"code\":\"0\",\"msg\":\"success\"}";

    private E10FormDataResult result(String dataJsonBody)
    {
        return new E10FormDataResult(BoryJson.wire().readTree(
                "{" + REQUEST_OK + ",\"data\":{\"datajson\":" + dataJsonBody + "}}"));
    }

    @Test
    @DisplayName("status 缺失：getStatusText 返回 null，isSuccess 为 false")
    void missingStatusReturnsNull()
    {
        E10FormDataResult result = result("{}");

        assertNull(result.getStatusText());
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("status 显式 JSON null：getStatusText 返回 null，isSuccess 为 false")
    void explicitNullStatusReturnsNull()
    {
        E10FormDataResult result = result("{\"status\":null}");

        assertNull(result.getStatusText());
        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("data/datajson 缺失或为 null：getStatusText 返回 null，isSuccess 为 false")
    void missingDataJsonReturnsNull()
    {
        E10FormDataResult noData = new E10FormDataResult(
                BoryJson.wire().readTree("{" + REQUEST_OK + "}"));
        E10FormDataResult nullDataJson = new E10FormDataResult(
                BoryJson.wire().readTree("{" + REQUEST_OK + ",\"data\":{\"datajson\":null}}"));

        assertNull(noData.getStatusText());
        assertFalse(noData.isSuccess());
        assertNull(nullDataJson.getStatusText());
        assertFalse(nullDataJson.isSuccess());
    }

    @Test
    @DisplayName("正常布尔 status：getStatusText 返回 true/false 字面文本")
    void booleanStatusReturnsText()
    {
        E10FormDataResult success = result("{\"status\":true}");
        E10FormDataResult failure = result("{\"status\":false}");

        assertEquals("true", success.getStatusText());
        assertTrue(success.isSuccess());
        assertEquals("false", failure.getStatusText());
        assertFalse(failure.isSuccess());
    }

    @Test
    @DisplayName("字符串 status：getStatusText 保留原文本，isSuccess 忽略大小写匹配 true")
    void stringStatusPreservesTextAndSuccessIgnoresCase()
    {
        E10FormDataResult success = result("{\"status\":\"TrUe\"}");
        E10FormDataResult failure = result("{\"status\":\"false\"}");

        assertEquals("TrUe", success.getStatusText());
        assertTrue(success.isSuccess());
        assertEquals("false", failure.getStatusText());
        assertFalse(failure.isSuccess());
    }

    @Test
    @DisplayName("失败业务响应保持既有消费契约：statusText、错误信息和 requireSuccess 行为不变")
    void failureStatusKeepsConsumerContract()
    {
        E10FormDataResult result = result(
                "{\"status\":false,\"message\":\"删除失败,无权限删除或数据不存在\"}");

        assertEquals("false", result.getStatusText());
        assertFalse(result.isSuccess());
        assertEquals("删除失败,无权限删除或数据不存在", result.getErrorMessage());
        assertTrue(assertThrows(ServiceException.class,
                () -> result.requireSuccess("删除表单数据")).getMessage().contains("删除失败"));
    }

    @Test
    @DisplayName("JSON 序列化：null statusText 省略，正常 statusText 输出字面文本")
    void wireJsonSerializationContract()
    {
        JsonNode missingTree = BoryJson.wire().readTree(BoryJson.wire().toJson(result("{}")));
        assertFalse(missingTree.has("statusText"));
        assertFalse(missingTree.path("success").asBoolean());

        JsonNode nullTree = BoryJson.wire().readTree(
                BoryJson.wire().toJson(result("{\"status\":null}")));
        assertFalse(nullTree.has("statusText"));
        assertFalse(nullTree.path("success").asBoolean());

        JsonNode failureTree = BoryJson.wire().readTree(
                BoryJson.wire().toJson(result("{\"status\":false}")));
        assertEquals("false", failureTree.path("statusText").asString());
        assertFalse(failureTree.path("success").asBoolean());
    }
}
