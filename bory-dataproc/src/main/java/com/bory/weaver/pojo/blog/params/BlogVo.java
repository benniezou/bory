
package com.bory.weaver.pojo.blog.params;

import java.io.Serializable;
import java.util.List;

public class BlogVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private List<Long> userIds;
    private String blogTime;
    private String content;
    private Long blogId;
    private String startDate;
    private String endDate;
    private String queryType;

    public BlogVo() {
    }

    public BlogVo(String accessToken, Long userid, String blogTime, String content) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.blogTime = blogTime;
        this.content = content;
    }

    public BlogVo(String accessToken, Long userid, String blogTime, String content, Long blogId) {
        this.accessToken = accessToken;
        this.userid = userid;
        this.blogTime = blogTime;
        this.content = content;
        this.blogId = blogId;
    }

    public BlogVo(String accessToken, List<Long> userIds, String startDate, String endDate) {
        this.accessToken = accessToken;
        this.userIds = userIds;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public BlogVo(String accessToken, String startDate, String endDate, String queryType) {
        this.accessToken = accessToken;
        this.startDate = startDate;
        this.endDate = endDate;
        this.queryType = queryType;
    }

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public Long getUserid() {
        return this.userid;
    }

    public void setUserid(Long userid) {
        this.userid = userid;
    }

    public List<Long> getUserIds() {
        return this.userIds;
    }

    public void setUserIds(List<Long> userIds) {
        this.userIds = userIds;
    }

    public String getBlogTime() {
        return this.blogTime;
    }

    public void setBlogTime(String blogTime) {
        this.blogTime = blogTime;
    }

    public String getContent() {
        return this.content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getBlogId() {
        return this.blogId;
    }

    public void setBlogId(Long blogId) {
        this.blogId = blogId;
    }

    public String getStartDate() {
        return this.startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return this.endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public String getQueryType() {
        return this.queryType;
    }

    public void setQueryType(String queryType) {
        this.queryType = queryType;
    }
}

