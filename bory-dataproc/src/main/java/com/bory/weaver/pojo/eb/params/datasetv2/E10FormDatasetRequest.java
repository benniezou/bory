package com.bory.weaver.pojo.eb.params.datasetv2;

import java.io.Serializable;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * E10 ebuilder 数据集 v2 统一请求体（E1 getAllDataCount / E2 saveFormData /
 * E3 updateFormData / E4 deleteData 共用顶层结构）。
 *
 * <p>对齐 E10 文档：access_token、userid、datajson 三项必选。
 * datajson 依接口形态分别为 {@link E10ConditionDataJson}（E1/E4 条件型）
 * 或 {@link E10FormDataJson}（E2/E3 数据型）。注意官方参数示例省略了 access_token，
 * 但参数表标注必选，本实现按必选校验。</p>
 */
public class E10FormDatasetRequest implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 调用接口凭证（OpenAPI 凭证，非统一认证中心 TGT） */
    @JSONField(name = "access_token")
    @JsonProperty("access_token")
    private String accessToken;

    /** 操作人 id（E1 标 Long，E2/E3/E4 标 String；按 String 保持超长 ID 精度） */
    private String userid;

    /** 数据信息：E10ConditionDataJson 或 E10FormDataJson */
    private Object datajson;

    public E10FormDatasetRequest()
    {
    }

    public E10FormDatasetRequest(String accessToken, String userid, Object datajson)
    {
        this.accessToken = accessToken;
        this.userid = userid;
        this.datajson = datajson;
    }

    public static E10FormDatasetRequest condition(String accessToken, String userid, E10ConditionDataJson datajson)
    {
        return new E10FormDatasetRequest(accessToken, userid, datajson);
    }

    public static E10FormDatasetRequest formData(String accessToken, String userid, E10FormDataJson datajson)
    {
        return new E10FormDatasetRequest(accessToken, userid, datajson);
    }

    /** 供客户端统一必填校验：取 datajson.header.objId */
    public String getObjId()
    {
        E10FormHeader header = null;
        if (datajson instanceof E10ConditionDataJson)
        {
            header = ((E10ConditionDataJson) datajson).getHeader();
        }
        else if (datajson instanceof E10FormDataJson)
        {
            header = ((E10FormDataJson) datajson).getHeader();
        }
        return header == null ? null : header.getObjId();
    }

    public String getAccessToken()
    {
        return accessToken;
    }

    public void setAccessToken(String accessToken)
    {
        this.accessToken = accessToken;
    }

    public String getUserid()
    {
        return userid;
    }

    public void setUserid(String userid)
    {
        this.userid = userid;
    }

    public Object getDatajson()
    {
        return datajson;
    }

    public void setDatajson(Object datajson)
    {
        this.datajson = datajson;
    }
}
