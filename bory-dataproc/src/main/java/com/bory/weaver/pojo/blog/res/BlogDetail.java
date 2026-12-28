
package com.bory.weaver.pojo.blog.res;

import java.io.Serializable;

public class BlogDetail
implements Serializable {
    private Long id;
    private String blogTime;
    private String contnet;
    private String createTime;
    private String formDataId;

    public Long getId() {
        return this.id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBlogTime() {
        return this.blogTime;
    }

    public void setBlogTime(String blogTime) {
        this.blogTime = blogTime;
    }

    public String getContnet() {
        return this.contnet;
    }

    public void setContnet(String contnet) {
        this.contnet = contnet;
    }

    public String getCreateTime() {
        return this.createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public String getFormDataId() {
        return this.formDataId;
    }

    public void setFormDataId(String formDataId) {
        this.formDataId = formDataId;
    }
}

