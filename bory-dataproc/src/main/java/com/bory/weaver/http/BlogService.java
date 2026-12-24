
package com.bory.weaver.http;

import com.alibaba.fastjson2.JSONObject;
import com.bory.common.utils.http.HttpUtils;
import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.NormalRes;
import com.bory.weaver.pojo.NormalResult;
import com.bory.weaver.pojo.blog.params.BlogVo;
import com.bory.weaver.pojo.blog.res.BlogCreateVo;
import com.bory.weaver.pojo.blog.res.BlogQueryVo;
import com.bory.weaver.util.HostUtil;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class BlogService {
    public BlogCreateVo createBlogV2(BlogVo blogVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", blogVo.getAccessToken());
        paramMap.put("userid", blogVo.getUserid());
        paramMap.put("blogTime", blogVo.getBlogTime());
        paramMap.put("content", blogVo.getContent());
        String resJson = HttpUtils.sendPost(host + "/blog/v2/createBlog", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, BlogCreateVo.class);
    }

    public MessageResult updateBlogV2(BlogVo blogVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", blogVo.getAccessToken());
        paramMap.put("userid", blogVo.getUserid());
        paramMap.put("blogId", blogVo.getBlogId());
        paramMap.put("blogTime", blogVo.getBlogTime());
        paramMap.put("content", blogVo.getContent());
        String resJson = HttpUtils.sendPost(host + "/blog/v2/updateBlog", HttpUtils.buildUrlParams(paramMap), headers);
        return JSONObject.parseObject(resJson, MessageResult.class);
    }

    public NormalRes<BlogQueryVo> queryBlogV2(BlogVo blogVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", blogVo.getAccessToken());
        paramMap.put("userIds", blogVo.getUserIds());
        paramMap.put("startDate", blogVo.getStartDate());
        paramMap.put("endDate", blogVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/blog/v2/queryBlog", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<BlogQueryVo> queryBlogStatisticV2(BlogVo blogVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, Object> paramMap = new HashMap<String, Object>();
        paramMap.put("access_token", blogVo.getAccessToken());
        paramMap.put("userIds", blogVo.getUserIds());
        paramMap.put("startDate", blogVo.getStartDate());
        paramMap.put("endDate", blogVo.getEndDate());
        String resJson = HttpUtils.sendPost(host + "/blog/v2/queryBlogStatistic", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<BlogQueryVo> queryDateBlogV2(BlogVo blogVo, String host, Map<String, String> headers) {
        host = HostUtil.beforeRequestCheckHeaders(host, headers, "application/x-www-form-urlencoded");
        HashMap<String, String> paramMap = new HashMap<String, String>();
        paramMap.put("access_token", blogVo.getAccessToken());
        paramMap.put("startDate", blogVo.getStartDate());
        paramMap.put("endDate", blogVo.getEndDate());
        paramMap.put("queryType", blogVo.getQueryType());
        String resJson = HttpUtils.sendPost(host + "/blog/v2/queryDateBlog", HttpUtils.buildUrlParams(paramMap), headers);
        return this.transferResult(resJson);
    }

    public NormalRes<BlogQueryVo> transferResult(String resJson) {
        JSONObject jsonObject = JSONObject.parseObject(resJson);
        BlogQueryVo data = jsonObject.getObject("data", BlogQueryVo.class);
        NormalResult message = jsonObject.getObject("message", NormalResult.class);
        NormalRes<BlogQueryVo> normalRes = new NormalRes<BlogQueryVo>();
        normalRes.setData(data);
        normalRes.setMessage(message);
        return normalRes;
    }
}

