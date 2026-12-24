
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.user.params.UserVo;
import com.bory.weaver.pojo.user.res.*;
import com.bory.weaver.pojo.user.res.vo.UserCreate;
import com.bory.weaver.pojo.user.res.vo.UserResult;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserService {
    public NormalRes<UserCreate> createUserV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("name", userVo.getName());
        paramMap.put("mobile", userVo.getMobile());
        paramMap.put("department", userVo.getDepartment());
        paramMap.put("email", userVo.getEmail());
        paramMap.put("jobNum", userVo.getJobNum());
        paramMap.put("telephone", userVo.getTelephone());
        paramMap.put("hireDate", userVo.getHireDate());
        paramMap.put("sex", userVo.getSex());
        String resJson = HttpUtils.sendPost(host + "/user/v3/createUser", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<UserCreate> createUserV4(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("userid", userVo.getUserid());
        paramMap.put("name", userVo.getName());
        paramMap.put("mobile", userVo.getMobile());
        paramMap.put("department", userVo.getDepartment());
        paramMap.put("email", userVo.getEmail());
        paramMap.put("jobNum", userVo.getJobNum());
        paramMap.put("telephone", userVo.getTelephone());
        paramMap.put("hireDate", userVo.getHireDate());
        paramMap.put("sex", userVo.getSex());
        paramMap.put("position", userVo.getPosition());
        paramMap.put("grade", userVo.getGrade());
        paramMap.put("superior", userVo.getSuperior());
        paramMap.put("assistant", userVo.getAssistant());
        paramMap.put("access", userVo.getAccess());
        paramMap.put("idNo", userVo.getIdNo());
        paramMap.put("birthday", userVo.getBirthday());
        paramMap.put("age", userVo.getAge());
        paramMap.put("maritalStatus", userVo.getMaritalStatus());
        paramMap.put("education", userVo.getEducation());
        paramMap.put("degree", userVo.getDegree());
        paramMap.put("graduateSchool", userVo.getGraduateSchool());
        paramMap.put("graduateDate", userVo.getGraduateDate());
        paramMap.put("nativePlace", userVo.getNativePlace());
        paramMap.put("nation", userVo.getNation());
        paramMap.put("householdType", userVo.getHouseholdType());
        paramMap.put("politicsStatus", userVo.getPoliticsStatus());
        paramMap.put("residencePlace", userVo.getResidencePlace());
        paramMap.put("familyContact", userVo.getFamilyContact());
        paramMap.put("firstWorkDate", userVo.getFirstWorkDate());
        paramMap.put("workYear", userVo.getWorkYear());
        paramMap.put("alias", userVo.getAlias());
        paramMap.put("childStatus", userVo.getChildStatus());
        paramMap.put("formDataMap", userVo.getFormDataMap());
        paramMap.put("otherSuperior", userVo.getOtherSuperior());
        paramMap.put("password", userVo.getPassword());
        String resJson = HttpUtils.sendPost(host + "/user/v4/createUser", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public MessageResult updateUserV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("optId", userVo.getOptId());
        paramMap.put("userid", userVo.getUserid());
        paramMap.put("wechatUserId", userVo.getWechatUserId());
        paramMap.put("name", userVo.getName());
        paramMap.put("mobile", userVo.getMobile());
        paramMap.put("department", userVo.getDepartment());
        paramMap.put("email", userVo.getEmail());
        paramMap.put("jobNum", userVo.getJobNum());
        paramMap.put("telephone", userVo.getTelephone());
        paramMap.put("hireDate", userVo.getHireDate());
        paramMap.put("sex", userVo.getSex());
        paramMap.put("position", userVo.getPosition());
        paramMap.put("grade", userVo.getGrade());
        paramMap.put("superior", userVo.getSuperior());
        paramMap.put("assistant", userVo.getAssistant());
        paramMap.put("access", userVo.getAccess());
        paramMap.put("idNo", userVo.getIdNo());
        paramMap.put("birthday", userVo.getBirthday());
        paramMap.put("age", userVo.getAge());
        paramMap.put("maritalStatus", userVo.getMaritalStatus());
        paramMap.put("education", userVo.getEducation());
        paramMap.put("degree", userVo.getDegree());
        paramMap.put("graduateSchool", userVo.getGraduateSchool());
        paramMap.put("graduateDate", userVo.getGraduateDate());
        paramMap.put("nativePlace", userVo.getNativePlace());
        paramMap.put("nation", userVo.getNation());
        paramMap.put("householdType", userVo.getHouseholdType());
        paramMap.put("politicsStatus", userVo.getPoliticsStatus());
        paramMap.put("residencePlace", userVo.getResidencePlace());
        paramMap.put("familyContact", userVo.getFamilyContact());
        paramMap.put("firstWorkDate", userVo.getFirstWorkDate());
        paramMap.put("workYear", userVo.getWorkYear());
        paramMap.put("alias", userVo.getAlias());
        paramMap.put("childStatus", userVo.getChildStatus());
        paramMap.put("formDataMap", userVo.getFormDataMap());
        paramMap.put("otherSuperior", userVo.getOtherSuperior());
        String resJson = HttpUtils.sendPost(host + "/user/v3/updateUser", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult updateUserV2(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("userid", userVo.getUserid());
        paramMap.put("name", userVo.getName());
        paramMap.put("mobile", userVo.getMobile());
        paramMap.put("department", userVo.getDepartment());
        paramMap.put("email", userVo.getEmail());
        paramMap.put("jobNum", userVo.getJobNum());
        paramMap.put("telephone", userVo.getTelephone());
        paramMap.put("hireDate", userVo.getHireDate());
        paramMap.put("sex", userVo.getSex());
        String resJson = HttpUtils.sendPost(host + "/user/v2/updateUser", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public MessageResult deleteUserV2(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("userid", userVo.getUserid());
        String resJson = HttpUtils.sendPost(host + "/user/v2/delete", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<List<UserResult>> findUserV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("userid", userVo.getUserid());
        paramMap.put("name", userVo.getName());
        paramMap.put("mobile", userVo.getMobile());
        paramMap.put("email", userVo.getEmail());
        paramMap.put("jobNum", userVo.getJobNum());
        String resJson = HttpUtils.sendGet(host + "/user/v3/findUser", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferListResult(resJson);
    }

    public UserResultVo findAllUsersV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("page", userVo.getPage());
        String resJson = HttpUtils.sendGet(host + "/user/v3/findAllUsers", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, UserResultVo.class);
    }

    public UserResultVo getUsersV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("userid", userVo.getUserid());
        String resJson = HttpUtils.sendGet(host + "/user/v3/get", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, UserResultVo.class);
    }

    public DepartmentUserResultVo departmentUsersV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("depid", userVo.getDepid());
        paramMap.put("status", userVo.getStatus());
        paramMap.put("fetch_child", userVo.getFetch_child());
        String resJson = HttpUtils.sendGet(host + "/user/v3/departmentUsers", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DepartmentUserResultVo.class);
    }

    public UserResultVo findUpdateUserV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("beginDate", userVo.getBeginDate());
        paramMap.put("endDate", userVo.getEndDate());
        String resJson = HttpUtils.sendGet(host + "/user/v3/findUpdateUser", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, UserResultVo.class);
    }

    public UserFieldResultVo queryUserInfoFieldsV4(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", userVo.getAccessToken());
        String resJson = HttpUtils.sendGet(host + "/user/v4/queryUserInfoFields", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, UserFieldResultVo.class);
    }

    public DeleteUserResultVo findAllPermanentlyDeleteUsersV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", userVo.getAccessToken());
        String resJson = HttpUtils.sendGet(host + "/user/v3/findAllPermanentlyDeleteUsers", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, DeleteUserResultVo.class);
    }

    public NormalRes<List<UserResult>> findUserByWechatUserIdV3(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("wechatUserId", userVo.getWechatUserId());
        String resJson = HttpUtils.sendGet(host + "/user/v3/findUserByWechatUserId", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferListResult(resJson);
    }

    public RehireUserResultVo rehireEmployee(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("datas", userVo.getDatas());
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/rehireEmployee", JSON.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, RehireUserResultVo.class);
    }

    public QueryEmployeeResultVo queryEmployee(UserVo userVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", userVo.getAccessToken());
        paramMap.put("jobNumList", userVo.getJobNumList());
        paramMap.put("subcompanyIds", userVo.getSubcompanyIds());
        paramMap.put("departmentIds", userVo.getDepartmentIds());
        paramMap.put("ids", userVo.getIds());
        paramMap.put("containUserInfo", userVo.isContainUserInfo());
        paramMap.put("containEmployeeExtend", userVo.isContainEmployeeExtend());
        paramMap.put("containUserInfoExtend", userVo.isContainUserInfoExtend());
        paramMap.put("current", userVo.getCurrent());
        paramMap.put("pageSize", userVo.getPageSize());
        paramMap.put("userStatusList", userVo.getUserStatusList());
        paramMap.put("nameLikeList", userVo.getNameLikeList());
        paramMap.put("returnFieldList", userVo.getReturnFieldList());
        paramMap.put("multiFieldList", userVo.getMultiFieldList());
        paramMap.put("account", userVo.getAccount());
        paramMap.put("needAccountInfo", userVo.isNeedAccountInfo());
        String resJson = HttpUtils.sendPostJson(host + "/api/hrm/restful/queryEmployee", JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(resJson, QueryEmployeeResultVo.class);
    }

    public NormalRes<UserCreate> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        UserCreate data = (UserCreate)jsonObject.getObject("data", UserCreate.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<UserCreate> normalRes = new NormalRes<UserCreate>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }

    public NormalRes<List<UserResult>> transferListResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject((String)resJson);
        List data = jsonObject.getJSONArray("data").toJavaList(UserResult.class);
        NormalResult message = (NormalResult)jsonObject.getObject("message", NormalResult.class);
        NormalRes<List<UserResult>> normalRes = new NormalRes<List<UserResult>>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

