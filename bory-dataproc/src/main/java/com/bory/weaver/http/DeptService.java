
package com.bory.weaver.http;


import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.dept.params.DeptListParam;
import com.bory.weaver.pojo.dept.params.DeptParamVo;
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
    public DeptList listDeptV2(DeptListParam deptListParam, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", deptListParam.getAccessToken());
        paramMap.put("depid", deptListParam.getDeptId());
        paramMap.put("status", deptListParam.getStatus());
        paramMap.put("isDelete", deptListParam.getIsDelete());
        String resJson = HttpUtils.sendGet(host + "/department/v2/list", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DeptList.class);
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
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult delDeptV2(String accessToken, Long deptId, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", accessToken);
        paramMap.put("depid", deptId);
        String resJson = HttpUtils.sendPost(host + "/department/v2/update", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public DeptVo getDeptV2(String accessToken, Long deptId, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", accessToken);
        paramMap.put("depid", deptId);
        String resJson = HttpUtils.sendPost(host + "/department/v2/get", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DeptVo.class);
    }

    public DeptList findUpdateDepartmentV2(String accessToken, String beginDate, String endDate, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", accessToken);
        paramMap.put("beginDate", beginDate);
        paramMap.put("endDate", endDate);
        String resJson = HttpUtils.sendPost(host + "/department/v2/findUpdateDepartment", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DeptList.class);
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
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/disableDepartment?access_token=" + accessToken, body.toJSONString(), headers);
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
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/enableDepartment?access_token=" + accessToken, body.toJSONString(), headers);
        return this.transferListResult(resJson);
    }

    public NormalRes<DeptCreate> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        DeptCreate data = (DeptCreate)jsonObject.getObject("data", DeptCreate.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<DeptCreate> normalRes = new NormalRes<DeptCreate>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<List<DeptDisable>> transferListResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        List data = jsonObject.getJSONArray("data").toJavaList(DeptDisable.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<List<DeptDisable>> normalRes = new NormalRes<List<DeptDisable>>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

