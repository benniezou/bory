
package com.bory.weaver.pojo.blog.res;

import java.io.Serializable;
import java.util.List;

public class BlogQueryVo
implements Serializable {
    private Long userId;
    private String userName;
    private List<BlogDetail> blogs;
    private List<BlogStatus> statusList;

    public List<BlogStatus> getStatusList() {
        return this.statusList;
    }

    public void setStatusList(List<BlogStatus> statusList) {
        this.statusList = statusList;
    }

    public Long getUserId() {
        return this.userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return this.userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public List<BlogDetail> getBlogs() {
        return this.blogs;
    }

    public void setBlogs(List<BlogDetail> blogs) {
        this.blogs = blogs;
    }
}

