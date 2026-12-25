package com.bory.weaver.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;
import com.bory.weaver.pojo.eb.params.datasetv2.E10ConditionDataJson;
import com.bory.weaver.pojo.eb.params.datasetv2.E10ConditionOperation;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDataJson;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDatasetRequest;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDatas;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormHeader;
import com.bory.weaver.pojo.eb.params.datasetv2.E10PageInfo;
import com.bory.weaver.pojo.eb.params.datasetv2.E10SaveOperation;
import com.bory.weaver.pojo.eb.params.datasetv2.E10UpdateOperation;
import com.bory.weaver.pojo.eb.res.datasetv2.E10FieldValue;
import com.bory.weaver.pojo.eb.res.datasetv2.E10FormDataResult;
import com.sun.net.httpserver.HttpServer;

/** E10 ebuilder 表单数据集 v2（E1–E6）协议契约：路径、方法、请求体与返回判定。 */
class E10FormDatasetServiceTest
{
    private static final String OBJ_ID = "899353039264980992";
    private static final String USER_ID = "51128494848280496591";
    private static final String TOKEN = "TK-ACCESS-1";

    private final E10FormDatasetService service = new E10FormDatasetService();
    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> method = new AtomicReference<>();
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private final AtomicReference<String> overrideResponse = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String response = overrideResponse.get() != null
                    ? overrideResponse.get() : responseFor(exchange.getRequestURI().getPath());
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream out = exchange.getResponseBody())
            {
                out.write(bytes);
            }
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer()
    {
        server.stop(0);
    }

    private String responseFor(String requestPath)
    {
        if (requestPath.endsWith("getAllDataCount"))
        {
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"datas\":12,\"status\":true}}}";
        }
        if (requestPath.endsWith("deleteData"))
        {
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"dataIds\":\"903090872022286341,903090872022286342\",\"status\":true}}}";
        }
        if (requestPath.endsWith("saveFormData"))
        {
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"dataIds\":[\"938283417605275641\"],\"status\":true}}}";
        }
        if (requestPath.endsWith("updateFormData"))
        {
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"dataIds\":[\"938283417605275649\"],\"status\":true}}}";
        }
        if (requestPath.endsWith("getDataById"))
        {
            // 取自 E10 文档《获取数据详情》返回示例（保留 mainTable 动态字段与 detail1 两行）
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"status\":true,\"datas\":[{"
                    + "\"mainTable\":{"
                    + "\"sz\":{\"fieldId\":899353095309271041,\"fieldType\":\"NumberComponent\",\"fieldValue\":\"8888\"},"
                    + "\"dxwb\":{\"fieldId\":899353095309271040,\"fieldType\":\"Text\",\"fieldValue\":\"123123\"},"
                    + "\"ryxz\":[{\"fieldId\":899353146808803328,\"fieldType\":\"Employee\","
                    + "\"fieldOptionId\":\"51128494848280496591\",\"fieldOptionName\":\"\"}],"
                    + "\"id\":{\"fieldId\":5,\"fieldType\":\"String\",\"fieldValue\":\"170057635207927806\","
                    + "\"dataIndex\":2,\"subFormId\":899353146808803329}"
                    + "},\"detail1\":["
                    + "{\"dxwbdt1\":{\"fieldId\":899353146808803330,\"fieldType\":\"Text\","
                    + "\"fieldValue\":\"前台保存数据\",\"dataIndex\":1,\"subFormId\":899353146808803329}},"
                    + "{\"dxwbdt1\":{\"fieldId\":899353146808803330,\"fieldType\":\"Text\","
                    + "\"fieldValue\":\"后台更新id数据\",\"dataIndex\":2,\"subFormId\":899353146808803329}}"
                    + "]}]}}}";
        }
        if (requestPath.endsWith("getAllData"))
        {
            // 取自 E10 文档《获取分页数据》返回示例（3 条数据，含 Department 字段与空 fieldType 的 id）
            return "{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                    + "\"data\":{\"datajson\":{\"status\":true,\"datas\":["
                    + "{\"mainTable\":{"
                    + "\"dxwb\":{\"fieldId\":899353095309271040,\"fieldType\":\"Text\",\"fieldValue\":\"123123\"},"
                    + "\"id\":{\"fieldId\":5,\"fieldType\":\"String\",\"fieldValue\":\"938283417605275652\","
                    + "\"dataIndex\":2,\"subFormId\":899353146808803329}},\"detail1\":["
                    + "{\"dxwbdt1\":{\"fieldId\":899353146808803330,\"fieldType\":\"Text\","
                    + "\"fieldValue\":\"111\",\"dataIndex\":1,\"subFormId\":899353146808803329}}]},"
                    + "{\"mainTable\":{"
                    + "\"dxwb\":{\"fieldId\":899353095309271040,\"fieldType\":\"Text\",\"fieldValue\":\"密级保存测试数据\"},"
                    + "\"id\":{\"fieldId\":5,\"fieldType\":\"\",\"fieldValue\":\"936481790348107777\"}}},"
                    + "{\"mainTable\":{"
                    + "\"dxwb\":{\"fieldId\":899353095309271040,\"fieldType\":\"Text\",\"fieldValue\":\"123123\"},"
                    + "\"id\":{\"fieldId\":5,\"fieldType\":\"String\",\"fieldValue\":\"936772920417370115\"},"
                    + "\"bmxz_r2iz\":[{\"fieldId\":936844182648963072,\"fieldType\":\"Department\","
                    + "\"fieldOptionId\":\"5113514270941068043\","
                    + "\"fieldOptionName\":\"40qGv6TQYq6yF3bhjTE7j28SMTKiyVJJfpDZqxx1QYE\"}]}}"
                    + "]}}}";
        }
        return "{}";
    }

    private E10FormDatasetRequest conditionRequest()
    {
        E10ConditionDataJson dataJson = new E10ConditionDataJson(
                new E10FormHeader(OBJ_ID),
                E10FormDatas.kvs("sz", "1231211", "id", 903090872022286341L),
                new E10ConditionOperation("false"));
        return E10FormDatasetRequest.condition(TOKEN, USER_ID, dataJson);
    }

    private E10FormDatasetRequest formDataRequest(Object operationinfo)
    {
        Map<String, Object> item = E10FormDatas.item(E10FormDatas.kvs(
                "dxwb", "123123", "sz", "111", "rq", "2023-11-03"));
        E10FormDatas.withDetail(item, 1, List.of(
                E10FormDatas.kvs("dxwbdt1", "111"), E10FormDatas.kvs("dxwbdt1", "222")));
        E10FormDatas.withClassification(item, 4, "10年");
        E10FormDataJson dataJson = new E10FormDataJson(
                new E10FormHeader(OBJ_ID), List.of(item), operationinfo);
        return E10FormDatasetRequest.formData(TOKEN, USER_ID, dataJson);
    }

    @Test
    @DisplayName("E1 POST JSON 到 v2 getAllDataCount，请求体为 access_token/userid/datajson 结构")
    void e1PostsGetAllDataCountContract()
    {
        E10FormDataResult result = service.getAllDataCount(conditionRequest(), baseUrl, null);

        assertEquals("POST", method.get());
        assertEquals(E10FormDatasetService.GET_ALL_DATA_COUNT_PATH, path.get());
        assertTrue(contentType.get().startsWith("application/json"));
        JSONObject sent = JSONObject.parseObject(body.get());
        assertEquals(TOKEN, sent.getString("access_token"));
        assertEquals(USER_ID, sent.getString("userid"));
        JSONObject dataJson = sent.getJSONObject("datajson");
        assertEquals(OBJ_ID, dataJson.getJSONObject("header").getString("objId"));
        assertEquals("1231211", dataJson.getJSONObject("mainTable").getString("sz"));
        assertEquals("903090872022286341", dataJson.getJSONObject("mainTable").getString("id"));
        assertEquals("false", dataJson.getJSONObject("operationinfo").getString("fieldNoFindIgnore"));
        assertFalse(dataJson.getJSONObject("operationinfo").containsKey("isReturnDetail"),
                "E1 不应附带 E5 专属的 isReturnDetail");
        assertFalse(dataJson.containsKey("datas"), "条件型请求不应携带 datas");

        assertEquals("0", result.getRequestCode());
        assertEquals("success", result.getRequestMsg());
        assertTrue(result.isSuccess());
        assertEquals(12, result.getCount());
    }

    @Test
    @DisplayName("E4 POST 到 v2 deleteData，dataIds 逗号串统一解析为 id 列表")
    void e4PostsDeleteDataContract()
    {
        E10FormDataResult result = service.deleteData(conditionRequest(), baseUrl, null);

        assertEquals("POST", method.get());
        assertEquals(E10FormDatasetService.DELETE_DATA_PATH, path.get());
        JSONObject sent = JSONObject.parseObject(body.get());
        assertEquals(TOKEN, sent.getString("access_token"));
        assertTrue(sent.getJSONObject("datajson").containsKey("mainTable"));
        assertTrue(result.isSuccess());
        assertEquals(List.of("903090872022286341", "903090872022286342"), result.getDataIdList());
    }

    @Test
    @DisplayName("E4 失败实例：message.code 仍为 0 但 status=false，业务判定必须看 status")
    void e4FailureIsDetectedByStatus()
    {
        overrideResponse.set("{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                + "\"data\":{\"datajson\":{\"message\":\"删除失败,无权限删除或数据不存在\",\"status\":false}}}");

        E10FormDataResult result = service.deleteData(conditionRequest(), baseUrl, null);

        assertEquals("0", result.getRequestCode(), "请求级 code 仍为 0");
        assertFalse(result.isSuccess());
        assertEquals("false", result.getStatusText());
        assertEquals("删除失败,无权限删除或数据不存在", result.getErrorMessage());
        assertTrue(assertThrows(ServiceException.class,
                () -> result.requireSuccess("删除表单数据")).getMessage().contains("删除失败"));
    }

    @Test
    @DisplayName("E2 POST 到 v2 saveFormData，datas 含主表/detail1/密级，operationinfo 为 doAction")
    void e2PostsSaveFormDataContract()
    {
        E10FormDataResult result = service.saveFormData(
                formDataRequest(new E10SaveOperation("false")), baseUrl, null);

        assertEquals(E10FormDatasetService.SAVE_FORM_DATA_PATH, path.get());
        JSONObject dataJson = JSONObject.parseObject(body.get()).getJSONObject("datajson");
        assertEquals(OBJ_ID, dataJson.getJSONObject("header").getString("objId"));
        assertEquals("false", dataJson.getJSONObject("operationinfo").getString("doAction"));
        JSONObject item = dataJson.getJSONArray("datas").getJSONObject(0);
        assertEquals("123123", item.getJSONObject("mainTable").getString("dxwb"));
        assertEquals(4, item.getIntValue("classification"));
        assertEquals("10年", item.getString("classificationExpire"));
        assertEquals("222", item.getJSONArray("detail1").getJSONObject(1).getString("dxwbdt1"));
        assertFalse(dataJson.containsKey("mainTable"), "数据型请求顶层不应携带 mainTable 条件");

        assertTrue(result.isSuccess());
        assertEquals(List.of("938283417605275641"), result.getDataIdList());
    }

    @Test
    @DisplayName("E3 POST 到 v2 updateFormData，operationinfo 五字段齐全")
    void e3PostsUpdateFormDataContract()
    {
        E10UpdateOperation operation = new E10UpdateOperation();
        operation.setDoAction("false");
        operation.setNeedAdd("true");
        operation.setUpdateType("ids/updatePolicy");
        operation.setUpdateField(Map.of("mainTable", List.of("sz"), "detail1", List.of("dxwbdt1")));
        operation.setOperateType(Map.of("detail1", "cover"));

        E10FormDataResult result = service.updateFormData(formDataRequest(operation), baseUrl, null);

        assertEquals(E10FormDatasetService.UPDATE_FORM_DATA_PATH, path.get());
        JSONObject info = JSONObject.parseObject(body.get()).getJSONObject("datajson")
                .getJSONObject("operationinfo");
        assertEquals("false", info.getString("doAction"));
        assertEquals("true", info.getString("needAdd"));
        assertEquals("ids/updatePolicy", info.getString("updateType"));
        assertEquals("sz", info.getJSONObject("updateField").getJSONArray("mainTable").getString(0));
        assertEquals("dxwbdt1", info.getJSONObject("updateField").getJSONArray("detail1").getString(0));
        assertEquals("cover", info.getJSONObject("operateType").getString("detail1"));

        assertTrue(result.isSuccess());
        assertEquals(List.of("938283417605275649"), result.getDataIdList());
    }

    @Test
    @DisplayName("必填项缺失直接拒绝，不发起 HTTP 请求")
    void rejectsMissingRequiredFields()
    {
        assertThrows(ServiceException.class, () -> service.getAllDataCount(null, baseUrl, null));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllDataCount(new E10FormDatasetRequest(" ", USER_ID,
                        new E10ConditionDataJson(new E10FormHeader(OBJ_ID), Map.of(), null)), baseUrl, null))
                .getMessage().contains("access_token"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllDataCount(E10FormDatasetRequest.condition(TOKEN, " ",
                        new E10ConditionDataJson(new E10FormHeader(OBJ_ID), Map.of(), null)), baseUrl, null))
                .getMessage().contains("userid"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllDataCount(new E10FormDatasetRequest(TOKEN, USER_ID, null), baseUrl, null))
                .getMessage().contains("datajson"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllDataCount(E10FormDatasetRequest.condition(TOKEN, USER_ID,
                        new E10ConditionDataJson(new E10FormHeader(" "), Map.of(), null)), baseUrl, null))
                .getMessage().contains("objId"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.saveFormData(conditionRequest(), baseUrl, null))
                .getMessage().contains("E10FormDataJson"));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.saveFormData(E10FormDatasetRequest.formData(TOKEN, USER_ID,
                        new E10FormDataJson(new E10FormHeader(OBJ_ID), List.of(), null)), baseUrl, null))
                .getMessage().contains("datas"));
        assertEquals(null, body.get(), "校验失败不应发起 HTTP 请求");
    }

    @Test
    @DisplayName("E4 空删除条件被拒绝，防止无条件删除")
    void rejectsDeleteWithoutCondition()
    {
        E10FormDatasetRequest request = E10FormDatasetRequest.condition(TOKEN, USER_ID,
                new E10ConditionDataJson(new E10FormHeader(OBJ_ID), Map.of(), null));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.deleteData(request, baseUrl, null)).getMessage().contains("mainTable"));
        assertEquals(null, body.get());
    }

    @Test
    @DisplayName("E5 POST 到 v2 getDataById，operationinfo 带 isReturnDetail，返回 datas 数组与明细表")
    void e5PostsGetDataByIdContract()
    {
        E10ConditionDataJson dataJson = new E10ConditionDataJson(
                new E10FormHeader(OBJ_ID),
                E10FormDatas.kvs("sz", "1231211", "id", 903090872022286341L),
                new E10ConditionOperation("false", "y"));

        E10FormDataResult result = service.getDataById(
                E10FormDatasetRequest.condition(TOKEN, USER_ID, dataJson), baseUrl, null);

        assertEquals("POST", method.get());
        assertEquals(E10FormDatasetService.GET_DATA_BY_ID_PATH, path.get());
        assertTrue(contentType.get().startsWith("application/json"));
        JSONObject sent = JSONObject.parseObject(body.get());
        assertEquals(TOKEN, sent.getString("access_token"));
        assertEquals(USER_ID, sent.getString("userid"));
        JSONObject sentDataJson = sent.getJSONObject("datajson");
        assertEquals(OBJ_ID, sentDataJson.getJSONObject("header").getString("objId"));
        assertEquals("1231211", sentDataJson.getJSONObject("mainTable").getString("sz"));
        assertEquals("y", sentDataJson.getJSONObject("operationinfo").getString("isReturnDetail"));
        assertEquals("false", sentDataJson.getJSONObject("operationinfo").getString("fieldNoFindIgnore"));

        assertTrue(result.isSuccess());
        assertEquals(1, result.getDataList().size());
        assertEquals(null, result.getCount(), "E5 的 datas 是数组，不能按 E1 总数解析");
        JSONObject main = result.getDataList().get(0).getJSONObject("mainTable");
        assertEquals("NumberComponent", result.getFieldValues(main, "sz").get(0).getFieldType());
        assertEquals("8888", result.getFieldValues(main, "sz").get(0).getFieldValue());
        assertEquals("123123", result.getFieldValues(main, "dxwb").get(0).getFieldValue());
        List<E10FieldValue> ryxz = result.getFieldValues(main, "ryxz");
        assertEquals(1, ryxz.size(), "浏览框字段值为数组");
        assertEquals("Employee", ryxz.get(0).getFieldType());
        assertEquals("51128494848280496591", ryxz.get(0).getFieldOptionId());
        assertEquals("899353146808803329", result.getFieldValues(main, "id").get(0).getSubFormId());
        assertEquals(2L, result.getFieldValues(main, "id").get(0).getDataIndex());

        List<JSONObject> detail1 = result.getDetailList(result.getDataList().get(0), 1);
        assertEquals(2, detail1.size());
        assertEquals("前台保存数据", result.getFieldValues(detail1.get(0), "dxwbdt1").get(0).getFieldValue());
        assertEquals("后台更新id数据", result.getFieldValues(detail1.get(1), "dxwbdt1").get(0).getFieldValue());
        assertEquals(2L, result.getFieldValues(detail1.get(1), "dxwbdt1").get(0).getDataIndex());
    }

    @Test
    @DisplayName("E6 POST 到 v2 getAllData，pageInfo 分页参数与 E5 同构返回")
    void e6PostsGetAllDataContract()
    {
        E10ConditionDataJson dataJson = new E10ConditionDataJson(
                new E10FormHeader(OBJ_ID), null,
                new E10ConditionOperation("false"), E10PageInfo.of(1, 10));

        E10FormDataResult result = service.getAllData(
                E10FormDatasetRequest.condition(TOKEN, USER_ID, dataJson), baseUrl, null);

        assertEquals("POST", method.get());
        assertEquals(E10FormDatasetService.GET_ALL_DATA_PATH, path.get());
        assertTrue(contentType.get().startsWith("application/json"));
        JSONObject sentDataJson = JSONObject.parseObject(body.get()).getJSONObject("datajson");
        assertEquals(OBJ_ID, sentDataJson.getJSONObject("header").getString("objId"));
        assertEquals(1, sentDataJson.getJSONObject("pageInfo").getIntValue("pageNo"));
        assertEquals(10, sentDataJson.getJSONObject("pageInfo").getIntValue("pageSize"));
        assertEquals("false", sentDataJson.getJSONObject("operationinfo").getString("fieldNoFindIgnore"));
        assertFalse(sentDataJson.containsKey("mainTable"), "示例注释掉 mainTable，未传不应出现");

        assertTrue(result.isSuccess());
        assertEquals(3, result.getDataList().size());
        assertEquals(null, result.getCount(), "分页接口的 datas 是数组");
        assertEquals("密级保存测试数据", result.getFieldValues(
                result.getDataList().get(1).getJSONObject("mainTable"), "dxwb").get(0).getFieldValue());
        assertEquals("", result.getFieldValues(
                result.getDataList().get(1).getJSONObject("mainTable"), "id").get(0).getFieldType());
        List<E10FieldValue> dept = result.getFieldValues(
                result.getDataList().get(2).getJSONObject("mainTable"), "bmxz_r2iz");
        assertEquals("Department", dept.get(0).getFieldType());
        assertEquals("40qGv6TQYq6yF3bhjTE7j28SMTKiyVJJfpDZqxx1QYE", dept.get(0).getFieldOptionName());
        assertEquals(1, result.getDetailList(result.getDataList().get(0), 1).size());
    }

    @Test
    @DisplayName("E6 pageInfo 可选；传入时校验 pageNo 与 pageSize 上限 1000")
    void e6ValidatesPageInfo()
    {
        E10FormDataResult noPage = service.getAllData(conditionRequest(), baseUrl, null);
        assertTrue(noPage.isSuccess());
        assertFalse(JSONObject.parseObject(body.get()).getJSONObject("datajson").containsKey("pageInfo"),
                "未传 pageInfo 时 E6 请求体不应出现该键");

        E10ConditionDataJson tooLarge = new E10ConditionDataJson(new E10FormHeader(OBJ_ID), null,
                new E10ConditionOperation("false"), E10PageInfo.of(1, 1001));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllData(E10FormDatasetRequest.condition(TOKEN, USER_ID, tooLarge),
                        baseUrl, null)).getMessage().contains("pageSize"));

        E10ConditionDataJson badPageNo = new E10ConditionDataJson(new E10FormHeader(OBJ_ID), null,
                new E10ConditionOperation("false"), E10PageInfo.of(0, 10));
        assertTrue(assertThrows(ServiceException.class,
                () -> service.getAllData(E10FormDatasetRequest.condition(TOKEN, USER_ID, badPageNo),
                        baseUrl, null)).getMessage().contains("pageNo"));
    }

    @Test
    @DisplayName("EbFormService.getAllDataCount 已替换 v1，委托到 v2 路径")
    void ebFormServiceDelegatesToV2()
    {
        E10FormDataResult result = new EbFormService().getAllDataCount(conditionRequest(), baseUrl, null);

        assertEquals(E10FormDatasetService.GET_ALL_DATA_COUNT_PATH, path.get());
        assertTrue(result.isSuccess());
        assertEquals(12, result.getCount());
        assertFalse(body.get().contains("objId\":null") || body.get().contains("/v1/"));
    }

    @Test
    @DisplayName("E6 合法空 datas 页返回成功空列表（末页条件），不视为失败")
    void e6EmptyDataPageIsSuccessful()
    {
        overrideResponse.set("{\"message\":{\"code\":\"0\",\"msg\":\"success\"},"
                + "\"data\":{\"datajson\":{\"status\":true,\"datas\":[]}}}");

        E10FormDataResult result = service.getAllData(conditionRequest(), baseUrl, null);

        assertTrue(result.isSuccess());
        assertTrue(result.getDataList().isEmpty());
    }

    @Test
    @DisplayName("E6 空响应按调用失败上抛，不返回成功空页")
    void e6BlankResponseIsCallFailure()
    {
        overrideResponse.set("");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.getAllData(conditionRequest(), baseUrl, null));

        assertTrue(ex.getMessage().contains("调用失败"));
        assertTrue(ex.getMessage().contains("无响应或返回为空"));
    }

    @Test
    @DisplayName("E6 HTML 响应按调用失败上抛并保留 JSONException cause")
    void e6HtmlResponseIsCallFailureWithJsonCause()
    {
        overrideResponse.set("<html>502 Bad Gateway</html>");

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.getAllData(conditionRequest(), baseUrl, null));

        assertTrue(ex.getMessage().contains("调用失败"));
        assertTrue(ex.getMessage().contains("不是合法 JSON"));
        assertTrue(ex.getCause() instanceof JSONException);
    }

    @Test
    @DisplayName("EbFormService 提供 E1–E6 六个 v2 新接口统一入口")
    void ebFormServiceExposesAllV2Entrypoints()
    {
        EbFormService ebFormService = new EbFormService();

        assertTrue(ebFormService.getAllDataCount(conditionRequest(), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.GET_ALL_DATA_COUNT_PATH, path.get());

        assertTrue(ebFormService.saveFormData(
                formDataRequest(new E10SaveOperation("false")), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.SAVE_FORM_DATA_PATH, path.get());

        assertTrue(ebFormService.updateFormData(
                formDataRequest(new E10UpdateOperation()), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.UPDATE_FORM_DATA_PATH, path.get());

        assertTrue(ebFormService.deleteData(conditionRequest(), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.DELETE_DATA_PATH, path.get());

        assertTrue(ebFormService.getDataById(conditionRequest(), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.GET_DATA_BY_ID_PATH, path.get());

        assertTrue(ebFormService.getAllData(conditionRequest(), baseUrl, null).isSuccess());
        assertEquals(E10FormDatasetService.GET_ALL_DATA_PATH, path.get());

        assertFalse(body.get().contains("/v1/"), "统一入口不得回退到 v1 路径");
    }
}
