
package com.bory.weaver.http;


import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.file.params.DocVo;
import com.bory.weaver.pojo.file.params.Document;
import com.bory.weaver.pojo.file.params.FileVo;
import com.bory.weaver.pojo.file.res.*;
import com.bory.weaver.util.HostUtil;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class FileService {
    public FileResultVo uploadFileV2(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("name", fileVo.getName());
        paramMap.put("file", fileVo.getFile());
        paramMap.put("userid", fileVo.getUserid());
        paramMap.put("createDocument", fileVo.isCreateDocument());
        paramMap.put("folderId", fileVo.getFolderId());
        paramMap.put("module", fileVo.getModule());
        paramMap.put("size", fileVo.getSize());
        paramMap.put("lastModified", fileVo.getLastModified());
        paramMap.put("createDocContent", fileVo.isCreateDocContent());
        paramMap.put("MD5", fileVo.getMD5());
        paramMap.put("refId", fileVo.getRefId());
        String resJson = HttpUtils.sendPost(host + "/api/file/v2/common/upload", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FileResultVo.class);
    }

    public InputStream downloadFileV2(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("userid", fileVo.getUserid());
        paramMap.put("module", fileVo.getModule());
        return HttpUtils.sendGetStream(host + "/api/file/v2/common/download/" + fileVo.getFileId(), HttpUtils.buildUrlParams(paramMap), headers);
    }

    public DocResultVo createDoc(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("folderId", fileVo.getFolderId());
        paramMap.put("virtualFolderIds", fileVo.getVirtualFolderIds());
        paramMap.put("name", fileVo.getName());
        paramMap.put("content", fileVo.getContent());
        paramMap.put("contentType", fileVo.getContentType());
        paramMap.put("folderType", fileVo.getFolderType());
        paramMap.put("attIds", fileVo.getAttIds());
        paramMap.put("tags", fileVo.getTags());
        paramMap.put("secLevel", fileVo.getSecLevel());
        paramMap.put("validity", fileVo.getValidity());
        paramMap.put("formData", fileVo.getFormData());
        paramMap.put("customFormData", fileVo.getCustomFormData());
        paramMap.put("operateType", fileVo.getOperateType());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/create?access_token=%s&userid=%s", fileVo.getAccessToken(), fileVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocResultVo.class);
    }

    public DocAttResultVo attList(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String jsonRes = HttpUtils.sendGet(host + String.format("/api/doc/v2/attList/%s?access_token=%s&userid=%s", fileVo.getDocId(), fileVo.getAccessToken(), fileVo.getUserid()), "", headers);
        return JSONObject.parseObject(jsonRes, DocAttResultVo.class);
    }

    public DocDelResultVo delDoc(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("docIds", fileVo.getDocIds());
        paramMap.put("definitieve", fileVo.getDefinitieve());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/destory?access_token=%s&userid=%s", fileVo.getAccessToken(), fileVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocDelResultVo.class);
    }

    public DocTabInfoResultVo docTabInfo(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String jsonRes = HttpUtils.sendGet(host + String.format("/api/doc/document/v2/tabInfo?access_token=%s", fileVo.getAccessToken()), "", headers);
        return JSONObject.parseObject(jsonRes, DocTabInfoResultVo.class);
    }

    public DocResultVo docInfo(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String jsonRes = HttpUtils.sendGet(host + String.format("/api/doc/document/v2/info?access_token=%s&id=%s&userid=%s", fileVo.getAccessToken(), fileVo.getDocId(), fileVo.getUserid()), "", headers);
        return JSONObject.parseObject(jsonRes, DocResultVo.class);
    }

    public DocResultVo docProperty(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String jsonRes = HttpUtils.sendGet(host + String.format("/api/doc/document/v2/property?access_token=%s&id=%s&userid=%s", fileVo.getAccessToken(), fileVo.getDocId(), fileVo.getUserid()), "", headers);
        return JSONObject.parseObject(jsonRes, DocResultVo.class);
    }

    public DocVersionResultVo docVersion(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&id=%s&userid=%s&pageNo=%s&pageSize=%s&startDate=%s&endDate=%s&creatorId=%s", fileVo.getAccessToken(), fileVo.getDocId(), fileVo.getUserid(), StringUtils.isNotEmpty(fileVo.getPageNo()) ? fileVo.getPageNo() : "", StringUtils.isNotEmpty(fileVo.getPageSize()) ? fileVo.getPageSize() : "", StringUtils.isNotEmpty(fileVo.getStartDate()) ? fileVo.getStartDate() : "", StringUtils.isNotEmpty(fileVo.getEndDate()) ? fileVo.getEndDate() : "", StringUtils.isNotEmpty(fileVo.getCreatorId()) ? fileVo.getCreatorId() : "");
        String jsonRes = HttpUtils.sendGet(host + "/api/doc/document/v2/versions", param, headers);
        return JSONObject.parseObject(jsonRes, DocVersionResultVo.class);
    }

    public DocLogResultVo docLog(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        String param = String.format("access_token=%s&id=%s&userid=%s&pageNo=%s&pageSize=%s", fileVo.getAccessToken(), fileVo.getDocId(), fileVo.getUserid(), StringUtils.isNotEmpty(fileVo.getPageNo()) ? fileVo.getPageNo() : "", StringUtils.isNotEmpty(fileVo.getPageSize()) ? fileVo.getPageSize() : "");
        String jsonRes = HttpUtils.sendGet(host + "/api/doc/document/v2/logs", param, headers);
        return JSONObject.parseObject(jsonRes, DocLogResultVo.class);
    }

    public DocCountResultVo docCount(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("conditions", docVo.getConditions());
        paramMap.put("keywords", docVo.getKeywords());
        paramMap.put("folder", docVo.getFolder());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/docCount?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocCountResultVo.class);
    }

    public DocListResultVo docList(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("folderId", docVo.getFolderId());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/folderDocList?access_token=%s", docVo.getAccessToken()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocListResultVo.class);
    }

    public DocSaveResultVo docSave(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("document", docVo.getDocument());
        paramMap.put("folderId", docVo.getFolderId());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/saveDoc?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocSaveResultVo.class);
    }

    public DocSaveResultVo docCheck(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Document> paramMap = new HashMap<String, Document>();
        paramMap.put("document", docVo.getDocument());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/checkEditLock?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocSaveResultVo.class);
    }

    public DocResultVo addDocLog(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("operatetype", docVo.getOperateType());
        paramMap.put("targetId", docVo.getTargetId());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/document/v2/addDocumentLog?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocResultVo.class);
    }

    public MessageResult docInvalidate(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "multipart/form-data");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", docVo.getAccessToken());
        paramMap.put("docId", docVo.getDocId());
        paramMap.put("userid", docVo.getUserid());
        String jsonRes = HttpUtils.sendPost(host + "/api/doc/document/v2/invalidate", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(jsonRes, MessageResult.class);
    }

    public DocumentListResultVo docListAll(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("pageNo", docVo.getPageNo());
        paramMap.put("pageSize", docVo.getPageSize());
        paramMap.put("keywords", docVo.getKeywords());
        paramMap.put("queryReadStatus", docVo.getQueryReadStatus());
        paramMap.put("order", docVo.getOrder());
        paramMap.put("conditions", docVo.getConditions());
        paramMap.put("queryAbstractText", docVo.isQueryAbstractText());
        paramMap.put("queryCoverPicture", docVo.isQueryCoverPicture());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/documents/list/all?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocumentListResultVo.class);
    }

    public DocumentListResultVo docListMine(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("pageNo", docVo.getPageNo());
        paramMap.put("pageSize", docVo.getPageSize());
        paramMap.put("keywords", docVo.getKeywords());
        paramMap.put("queryReadStatus", docVo.getQueryReadStatus());
        paramMap.put("order", docVo.getOrder());
        paramMap.put("conditions", docVo.getConditions());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/documents/list/mine?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocumentListResultVo.class);
    }

    public DocCountResultVo docListAllCount(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("keywords", docVo.getKeywords());
        paramMap.put("conditions", docVo.getConditions());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/documents/list/getAllCount?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocCountResultVo.class);
    }

    public DocNodeResultVo rootNodes(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("type", docVo.getType());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/folder/tree/rootNodes?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocNodeResultVo.class);
    }

    public DocSubNodeResultVo rootSubNodes(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("folderId", docVo.getFolderId());
        paramMap.put("module", docVo.getModule());
        paramMap.put("moduleId", docVo.getModuleId());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/folder/tree/subNodes?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, DocSubNodeResultVo.class);
    }

    public FolderListResultVo docFolderList(DocVo docVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("folderId", docVo.getFolderId());
        String jsonRes = HttpUtils.sendPostJson(host + String.format("/api/doc/folder/list?access_token=%s&userid=%s", docVo.getAccessToken(), docVo.getUserid()), JSONObject.toJSONString(paramMap), headers);
        return JSONObject.parseObject(jsonRes, FolderListResultVo.class);
    }

    public FileResultVo uploadBase64File(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("base64", fileVo.getBase64());
        paramMap.put("contentType", fileVo.getContentType());
        paramMap.put("name", fileVo.getName());
        paramMap.put("size", fileVo.getSize());
        paramMap.put("lastModified", fileVo.getLastModified());
        paramMap.put("module", fileVo.getModule());
        paramMap.put("folderId", fileVo.getFolderId());
        paramMap.put("createDocContent", fileVo.isCreateDocContent());
        paramMap.put("createDocument", fileVo.isCreateDocument());
        paramMap.put("refId", fileVo.getRefId());
        String resJson = HttpUtils.sendPost(host + "/api/file/v2/common/upload/base64", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FileResultVo.class);
    }

    public FileResultVo queryFileInfo(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("userid", fileVo.getUserid());
        paramMap.put("fileIdList", fileVo.getContentType());
        paramMap.put("module", fileVo.getModule());
        paramMap.put("tenantKey", fileVo.getTenantKey());
        paramMap.put("queryAll", fileVo.isQueryAll());
        paramMap.put("pageNo", fileVo.getPageNo());
        paramMap.put("pageSize", fileVo.getPageSize());
        paramMap.put("auth", fileVo.isAuth());
        String resJson = HttpUtils.sendPost(host + "/api/file/v2/common/file/queryFileInfo", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FileResultVo.class);
    }

    public FileResultVo getFileVersion(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/json");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("userid", fileVo.getUserid());
        paramMap.put("fileId", fileVo.getFileId());
        paramMap.put("name", fileVo.getName());
        paramMap.put("startTime", fileVo.getStartTime());
        paramMap.put("endTime", fileVo.getEndTime());
        paramMap.put("pageNo", fileVo.getPageNo());
        paramMap.put("pageSize", fileVo.getPageSize());
        paramMap.put("creatorIds", fileVo.getCreatorIds());
        paramMap.put("tenantKey", fileVo.getTenantKey());
        paramMap.put("module", fileVo.getModule());
        String resJson = HttpUtils.sendPost(host + "/api/file/v2/common/file/getFileVersion", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, FileResultVo.class);
    }

    public InputStream downloadE9File(FileVo fileVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", fileVo.getAccessToken());
        paramMap.put("userid", fileVo.getUserid());
        paramMap.put("e9FileKey", fileVo.getE9FileKey());
        return HttpUtils.sendGetStream(host + "/api/file/v2/common/download/e9", HttpUtils.buildUrlParams(paramMap), headers);
    }
}

