package com.bory.weaver.http;

import com.bory.common.json.BoryJson;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDatasetRequest;
import com.bory.weaver.pojo.eb.params.form.EbFormVo;
import com.bory.weaver.pojo.eb.res.datasetv2.E10FormDataResult;
import com.bory.weaver.pojo.eb.res.form.EbFormAuthDetailResultVo;
import com.bory.weaver.pojo.eb.res.form.EbFormFieldResultVo;
import com.bory.weaver.util.HostUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * 表单数据接口统一入口：E1–E6 全部使用 E10 最新版 v2 新接口。
 *
 * <p>用户确认「都使用新接口」（2026-12-24）后，本类补齐 E2–E6 委托，与已替换的 E1 一致，
 * 统一委托 {@link E10FormDatasetService} 的 {@code dataset/v2} 路径常量；
 * 入参用 {@link E10FormDatasetRequest}（access_token/userid/datajson），
 * 返回 {@link E10FormDataResult}（业务成功以 data.datajson.status 为准）。
 * V1-1–V1-5 五个 v1 老接口一律不落地，业务方只用这 6 个新接口入口。</p>
 *
 * <p>getFields/getDetail 是另外两个 v1 接口（台账 F1/P1，Java SDK 示例与现存实现一致），
 * 语义分别为「获取表单字段信息」与「数据权限校验」，**没有 V2 替代文档**，
 * E1–E6 也不具备等价能力，故按规则暂留原实现，标注「待文档」，不凭经验构造路径。</p>
 *
 * <p>台账：wiki/03-业务模块/bory-dataproc-数据调度与OA集成/E10泛微接口清单.md</p>
 */
public class EbFormService {

    private final E10FormDatasetService datasetService = new E10FormDatasetService();

    /** E1 获取数据总数（由 v1 getAllDataCount 替换为 v2）。 */
    public E10FormDataResult getAllDataCount(E10FormDatasetRequest request, String host,
                                             Map<String, String> headers) {
        return datasetService.getAllDataCount(request, host, headers);
    }

    /** E2 新建表单数据（v2）。写操作：仅提供客户端入口，未接业务调用方。 */
    public E10FormDataResult saveFormData(E10FormDatasetRequest request, String host,
                                          Map<String, String> headers) {
        return datasetService.saveFormData(request, host, headers);
    }

    /** E3 修改表单数据（v2）。写操作：仅提供客户端入口，未接业务调用方。 */
    public E10FormDataResult updateFormData(E10FormDatasetRequest request, String host,
                                            Map<String, String> headers) {
        return datasetService.updateFormData(request, host, headers);
    }

    /** E4 删除表单数据（v2）。写操作：仅提供客户端入口；客户端强制 mainTable 非空，未接业务调用方。 */
    public E10FormDataResult deleteData(E10FormDatasetRequest request, String host,
                                        Map<String, String> headers) {
        return datasetService.deleteData(request, host, headers);
    }

    /** E5 获取数据详情（v2）。 */
    public E10FormDataResult getDataById(E10FormDatasetRequest request, String host,
                                         Map<String, String> headers) {
        return datasetService.getDataById(request, host, headers);
    }

    /** E6 获取分页数据（v2）。 */
    public E10FormDataResult getAllData(E10FormDatasetRequest request, String host,
                                        Map<String, String> headers) {
        return datasetService.getAllData(request, host, headers);
    }

    /** F1 获取表单字段信息（v1，官方未提供 V2 替代文档，待文档）。 */
    public EbFormFieldResultVo getFields(EbFormVo ebFormVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebFormVo.getAccessToken());
        paramMap.put("userid", ebFormVo.getUserid());
        paramMap.put("objId", ebFormVo.getObjId());
        paramMap.put("isReturnDetail", ebFormVo.getIsReturnDetail());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/dataset/v1/getFields", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "获取表单字段信息").toJavaObject(EbFormFieldResultVo.class);
    }

    /** P1 数据权限校验（v1，官方未提供 V2 替代文档，待文档）；语义非取数据详情。 */
    public EbFormAuthDetailResultVo getDetail(EbFormVo ebFormVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", ebFormVo.getAccessToken());
        paramMap.put("userid", ebFormVo.getUserid());
        paramMap.put("objId", ebFormVo.getObjId());
        paramMap.put("dataId", ebFormVo.getDataId());
        String resJson = HttpUtils.sendPostJson(host + "/api/ebuilder/form/dataset/v1/getDetail", BoryJson.wire().toJson(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "数据权限校验").toJavaObject(EbFormAuthDetailResultVo.class);
    }
}
