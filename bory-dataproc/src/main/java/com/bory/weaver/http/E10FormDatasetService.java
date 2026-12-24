package com.bory.weaver.http;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import com.alibaba.fastjson2.JSONException;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.eb.params.datasetv2.E10ConditionDataJson;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDataJson;
import com.bory.weaver.pojo.eb.params.datasetv2.E10FormDatasetRequest;
import com.bory.weaver.pojo.eb.params.datasetv2.E10PageInfo;
import com.bory.weaver.pojo.eb.res.datasetv2.E10FormDataResult;
import com.bory.weaver.util.HostUtil;

/**
 * E10 最新开放接口：ebuilder 表单数据集 v2 客户端。
 *
 * <p>对齐用户提供的 6 份 E10 文档（见 wiki/03-业务模块/bory-dataproc-数据调度与OA集成/E10泛微接口清单.md）：
 * E1 getAllDataCount、E2 saveFormData、E3 updateFormData、E4 deleteData、E5 getDataById、E6 getAllData，
 * 均为 POST application/json，前缀 /papi/openapi/api/ebuilder/form/dataset/v2/。</p>
 *
 * <p>令牌为 OpenAPI 调用凭证（Body 的 access_token），不是统一认证中心签发的用户级 TGT。
 * 返回统一包装为 {@link E10FormDataResult}：业务成功判定须以 data.datajson.status 为准
 * （E4 失败实例中顶层 message.code 仍为 "0"）。</p>
 */
@Service
public class E10FormDatasetService
{
    /** E1 获取数据总数 */
    public static final String GET_ALL_DATA_COUNT_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount";
    /** E2 新建表单数据 */
    public static final String SAVE_FORM_DATA_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData";
    /** E3 修改表单数据 */
    public static final String UPDATE_FORM_DATA_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData";
    /** E4 删除表单数据 */
    public static final String DELETE_DATA_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/deleteData";
    /** E5 获取数据详情 */
    public static final String GET_DATA_BY_ID_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/getDataById";
    /** E6 获取分页数据 */
    public static final String GET_ALL_DATA_PATH =
            "/papi/openapi/api/ebuilder/form/dataset/v2/getAllData";

    /**
     * E1 获取数据总数：按 mainTable 条件（多个条件且的关系）计数，返回 data.datajson.datas。
     * 可与 E4 共用同一条件作为删除前的影响面预检。
     */
    public E10FormDataResult getAllDataCount(E10FormDatasetRequest request, String host,
                                             Map<String, String> headers)
    {
        validate(request, "获取数据总数");
        requireConditionDataJson(request, "获取数据总数");
        return post(GET_ALL_DATA_COUNT_PATH, request, host, headers, "获取数据总数");
    }

    /** E2 新建表单数据：datas 内为主表 mainTable 与明细表 detailN。 */
    public E10FormDataResult saveFormData(E10FormDatasetRequest request, String host,
                                          Map<String, String> headers)
    {
        validate(request, "新建表单数据");
        requireFormDataJson(request, "新建表单数据");
        return post(SAVE_FORM_DATA_PATH, request, host, headers, "新建表单数据");
    }

    /** E3 修改表单数据：operationinfo 支持 doAction/needAdd/updateType/updateField/operateType。 */
    public E10FormDataResult updateFormData(E10FormDatasetRequest request, String host,
                                            Map<String, String> headers)
    {
        validate(request, "修改表单数据");
        requireFormDataJson(request, "修改表单数据");
        return post(UPDATE_FORM_DATA_PATH, request, host, headers, "修改表单数据");
    }

    /**
     * E4 删除表单数据：mainTable 为删除条件。
     *
     * <p>安全约束：文档把 mainTable 标为「否」必选但未说明空条件行为，
     * 这里强制条件非空，避免无条件删除；调用方应先以同一条件调 getAllDataCount 预检影响面并取得确认。</p>
     */
    public E10FormDataResult deleteData(E10FormDatasetRequest request, String host,
                                        Map<String, String> headers)
    {
        validate(request, "删除表单数据");
        E10ConditionDataJson dataJson = requireConditionDataJson(request, "删除表单数据");
        if (CollectionUtils.isEmpty(dataJson.getMainTable()))
        {
            throw new ServiceException("删除表单数据失败：删除条件 mainTable 不能为空");
        }
        return post(DELETE_DATA_PATH, request, host, headers, "删除表单数据");
    }

    /**
     * E5 获取数据详情：与 E1/E4 请求同构（header / mainTable 条件 / operationinfo），
     * operationinfo 额外支持 isReturnDetail（y/true 返回明细表）。
     *
     * <p>返回 data.datajson.datas 为数组（每项含 mainTable 与 detailN），用
     * {@link E10FormDataResult#getDataList()} 与 getFieldValues/getDetailList 读取；
     * 本接口不能用 getCount()（那是 E1 的总数）。文档未说明 mainTable 为空时的行为，
     * 接线时建议强制条件非空以避免全表拉取。</p>
     */
    public E10FormDataResult getDataById(E10FormDatasetRequest request, String host,
                                         Map<String, String> headers)
    {
        validate(request, "获取数据详情");
        requireConditionDataJson(request, "获取数据详情");
        return post(GET_DATA_BY_ID_PATH, request, host, headers, "获取数据详情");
    }

    /**
     * E6 获取分页数据：与 E5 请求同构，额外支持 datajson.pageInfo（pageNo/pageSize，最大 1000）。
     *
     * <p>返回结构与 E5 完全一致（data.datajson.datas 数组 + status），复用
     * {@link E10FormDataResult#getDataList()} 等解析方法，不新增返回 DTO。
     * pageInfo 为可选；一旦传入则校验页码为正整数且 pageSize 在 1..1000。</p>
     */
    public E10FormDataResult getAllData(E10FormDatasetRequest request, String host,
                                        Map<String, String> headers)
    {
        validate(request, "获取分页数据");
        E10ConditionDataJson dataJson = requireConditionDataJson(request, "获取分页数据");
        validatePageInfo(dataJson, "获取分页数据");
        return post(GET_ALL_DATA_PATH, request, host, headers, "获取分页数据");
    }

    private void validatePageInfo(E10ConditionDataJson dataJson, String apiName)
    {
        E10PageInfo pageInfo = dataJson.getPageInfo();
        if (pageInfo == null)
        {
            return;
        }
        if (pageInfo.getPageNoAsInt() < 1)
        {
            throw new ServiceException(apiName + "失败：pageInfo.pageNo 须为正整数");
        }
        int pageSize = pageInfo.getPageSizeAsInt();
        if (pageSize < 1 || pageSize > E10PageInfo.MAX_PAGE_SIZE)
        {
            throw new ServiceException(apiName + "失败：pageInfo.pageSize 须在 1.."
                    + E10PageInfo.MAX_PAGE_SIZE + " 之间");
        }
    }

    /** 统一必填校验（对齐 6 份文档的「必选」列） */
    private void validate(E10FormDatasetRequest request, String apiName)
    {
        if (request == null)
        {
            throw new ServiceException(apiName + "失败：请求体不能为空");
        }
        if (StringUtils.isBlank(request.getAccessToken()))
        {
            throw new ServiceException(apiName + "失败：access_token 不能为空");
        }
        if (StringUtils.isBlank(request.getUserid()))
        {
            throw new ServiceException(apiName + "失败：userid 不能为空");
        }
        Object dataJson = request.getDatajson();
        if (dataJson == null)
        {
            throw new ServiceException(apiName + "失败：datajson 不能为空");
        }
        if (!(dataJson instanceof E10ConditionDataJson) && !(dataJson instanceof E10FormDataJson))
        {
            throw new ServiceException(apiName + "失败：datajson 类型不支持，须为 E10ConditionDataJson 或 E10FormDataJson");
        }
        if (StringUtils.isBlank(request.getObjId()))
        {
            throw new ServiceException(apiName + "失败：datajson.header.objId 不能为空");
        }
    }

    private E10ConditionDataJson requireConditionDataJson(E10FormDatasetRequest request, String apiName)
    {
        Object dataJson = request.getDatajson();
        if (!(dataJson instanceof E10ConditionDataJson))
        {
            throw new ServiceException(apiName + "失败：datajson 须为条件型 E10ConditionDataJson");
        }
        return (E10ConditionDataJson) dataJson;
    }

    private E10FormDataJson requireFormDataJson(E10FormDatasetRequest request, String apiName)
    {
        Object dataJson = request.getDatajson();
        if (!(dataJson instanceof E10FormDataJson))
        {
            throw new ServiceException(apiName + "失败：datajson 须为数据型 E10FormDataJson");
        }
        E10FormDataJson form = (E10FormDataJson) dataJson;
        if (CollectionUtils.isEmpty(form.getDatas()))
        {
            throw new ServiceException(apiName + "失败：datajson.datas 不能为空");
        }
        return form;
    }

    private E10FormDataResult post(String path, E10FormDatasetRequest request, String host,
                                   Map<String, String> headers, String apiName)
    {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        String resJson = HttpUtils.sendPostJson(host + path, JSONObject.toJSONString(request), headers);
        if (StringUtils.isBlank(resJson))
        {
            throw new ServiceException(apiName + "失败：E10 无响应或返回为空");
        }
        try
        {
            JSONObject raw = JSONObject.parseObject(resJson);
            if (raw == null)
            {
                throw new ServiceException(apiName + "失败：E10 返回不是合法 JSON 对象");
            }
            return new E10FormDataResult(raw);
        }
        catch (JSONException e)
        {
            throw new ServiceException(apiName + "失败：E10 返回不是合法 JSON");
        }
    }
}
