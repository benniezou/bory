
package com.bory.weaver.http;


import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.json.BoryJson;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.dept.params.DeptListParam;
import com.bory.weaver.pojo.dept.params.DeptParamVo;
import com.bory.weaver.pojo.dept.params.DeptSyncData;
import com.bory.weaver.pojo.dept.params.DeptSyncRequest;
import com.bory.weaver.pojo.dept.res.DeptCreate;
import com.bory.weaver.pojo.dept.res.DeptDisable;
import com.bory.weaver.pojo.dept.res.DeptList;
import com.bory.weaver.pojo.dept.res.DeptVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DeptService {
    /** E10 最新开放接口：同步部门（POST JSON，按 dataRule 判重：命中更新否则新增） */
    public static final String SYNC_DEPARTMENT_PATH = "/papi/openapi/api/hrm/restful/syncDepartment";

    /**
     * 同步部门到 E10（对齐最新 E10 文档「同步部门」）。
     *
     * <p>请求体为 application/json：access_token + data（部门对象数组）+ dataRule（数据规则）。
     * 入参校验按官方必填项执行：name、parent、dataRule.department 必填，status 仅允许 1/0。
     * access_token 由调用方提供（E10 openapi 令牌体系，不由本方法换取）。</p>
     *
     * @param request 同步请求体
     * @param host    E10 基础地址（如 http://192.168.0.35:10600）
     * @param headers 额外请求头，可为 null
     * @return E10 原始返回体（响应字段随 E10 版本差异，交调用方按对应接口文档取值）
     */
    public JSONObject syncDepartment(DeptSyncRequest request, String host, Map<String, String> headers) {
        validateSyncDepartment(request);
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        String resJson = HttpUtils.sendPostJson(host + SYNC_DEPARTMENT_PATH, BoryJson.wire().toJson(request), headers);
        return E10JsonParser.parseE10Json(resJson, "同步部门");
    }

    /** 同步部门必填项校验（对齐官方文档必选列） */
    private static void validateSyncDepartment(DeptSyncRequest request) {
        if (request == null || StringUtils.isBlank(request.getAccessToken())) {
            throw new ServiceException("同步部门失败：access_token 不能为空");
        }
        if (CollectionUtils.isEmpty(request.getData())) {
            throw new ServiceException("同步部门失败：data 不能为空");
        }
        if (request.getDataRule() == null || StringUtils.isBlank(request.getDataRule().getDepartment())) {
            throw new ServiceException("同步部门失败：dataRule.department 不能为空");
        }
        for (int i = 0; i < request.getData().size(); i++) {
            DeptSyncData item = request.getData().get(i);
            if (item == null || StringUtils.isBlank(item.getName())) {
                throw new ServiceException("同步部门失败：data[" + i + "].name 不能为空");
            }
            if (StringUtils.isBlank(item.getParent())) {
                throw new ServiceException("同步部门失败：data[" + i + "].parent 不能为空");
            }
            if (item.getStatus() != null && !"0".equals(item.getStatus()) && !"1".equals(item.getStatus())) {
                throw new ServiceException("同步部门失败：data[" + i + "].status 仅支持 1(启用)/0(禁用)");
            }
        }
    }

    public DeptList listDeptV2(DeptListParam deptListParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", deptListParam.getAccessToken());
        paramMap.put("depid", deptListParam.getDeptId());
        paramMap.put("status", deptListParam.getStatus());
        paramMap.put("isDelete", deptListParam.getIsDelete());
        String resJson = HttpUtils.sendGet(host + "/department/v2/list", HttpUtils.buildUrlParams(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "查询部门列表").toJavaObject(DeptList.class);
    }

    public NormalRes<DeptCreate> createDeptV2(DeptParamVo createDeptParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", createDeptParam.getAccessToken());
        paramMap.put("parentId", createDeptParam.getParentId());
        paramMap.put("name", createDeptParam.getName());
        paramMap.put("description", createDeptParam.getDescription());
        paramMap.put("disporder", createDeptParam.getDisporder());
        paramMap.put("code", createDeptParam.getCode());
        String resJson = HttpUtils.sendPost(host + "/department/v2/create", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult updateDeptV2(DeptParamVo createDeptParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", createDeptParam.getAccessToken());
        paramMap.put("parentId", createDeptParam.getParentId());
        paramMap.put("name", createDeptParam.getName());
        paramMap.put("description", createDeptParam.getDescription());
        paramMap.put("disporder", createDeptParam.getDisporder());
        paramMap.put("code", createDeptParam.getCode());
        paramMap.put("depid", createDeptParam.getDeptId());
        String resJson = HttpUtils.sendPost(host + "/department/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "修改部门").toJavaObject(MessageResult.class);
    }

    public MessageResult delDeptV2(String accessToken, Long deptId, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", accessToken);
        paramMap.put("depid", deptId);
        String resJson = HttpUtils.sendPost(host + "/department/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "删除部门").toJavaObject(MessageResult.class);
    }

    public DeptVo getDeptV2(String accessToken, Long deptId, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", accessToken);
        paramMap.put("depid", deptId);
        String resJson = HttpUtils.sendPost(host + "/department/v2/get", HttpUtils.buildUrlParams(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "查询部门详情").toJavaObject(DeptVo.class);
    }

    public DeptList findUpdateDepartmentV2(String accessToken, String beginDate, String endDate, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", accessToken);
        paramMap.put("beginDate", beginDate);
        paramMap.put("endDate", endDate);
        String resJson = HttpUtils.sendPost(host + "/department/v2/findUpdateDepartment", HttpUtils.buildUrlParams(paramMap), headers);
        return E10JsonParser.parseE10Json(resJson, "查询更新部门").toJavaObject(DeptList.class);
    }

    public NormalRes<List<DeptDisable>> disableDepartmentV2(String accessToken, List<Long> ids, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        JSONArray bodyArr = new JSONArray();
        JSONObject body = new JSONObject();
        if (!CollectionUtils.isEmpty(ids)) {
            ids.forEach(id -> {
                JSONObject item = new JSONObject();
                item.put("id", id);
                bodyArr.add(item);
            });
        }
        body.put("datas", bodyArr);
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/disableDepartment?access_token=" + accessToken, BoryJson.wire().toJson(body), headers);
        return this.transferListResult(resJson);
    }

    public NormalRes<List<DeptDisable>> enableDepartmentV2(String accessToken, List<Long> ids, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        JSONArray bodyArr = new JSONArray();
        JSONObject body = new JSONObject();
        if (!CollectionUtils.isEmpty(ids)) {
            ids.forEach(id -> {
                JSONObject item = new JSONObject();
                item.put("id", id);
                bodyArr.add(item);
            });
        }
        body.put("datas", bodyArr);
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/enableDepartment?access_token=" + accessToken, BoryJson.wire().toJson(body), headers);
        return this.transferListResult(resJson);
    }

    public NormalRes<DeptCreate> transferResult(String resJson) {
        JSONObject jsonObject = E10JsonParser.parseE10Json(resJson, "创建部门");
        Object rawData = jsonObject.get("data");
        if (rawData == null) {
            throw new ServiceException("创建部门调用失败：缺少 data 字段");
        }
        if (!(rawData instanceof JSONObject)) {
            throw new ServiceException("创建部门调用失败：data 不是对象");
        }
        DeptCreate data = ((JSONObject) rawData).toJavaObject(DeptCreate.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<DeptCreate> normalRes = new NormalRes<DeptCreate>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<List<DeptDisable>> transferListResult(String resJson) {
        JSONObject jsonObject = E10JsonParser.parseE10Json(resJson, "启停部门");
        Object rawData = jsonObject.get("data");
        if (rawData == null) {
            throw new ServiceException("启停部门调用失败：缺少 data 字段");
        }
        if (!(rawData instanceof JSONArray)) {
            throw new ServiceException("启停部门调用失败：data 不是数组");
        }
        List<DeptDisable> data = ((JSONArray) rawData).toJavaList(DeptDisable.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<List<DeptDisable>> normalRes = new NormalRes<List<DeptDisable>>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

