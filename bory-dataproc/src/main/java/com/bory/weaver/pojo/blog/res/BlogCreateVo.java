
package com.bory.weaver.pojo.blog.res;

import com.bory.weaver.pojo.MessageResult;

import java.io.Serializable;

public class BlogCreateVo
extends MessageResult
implements Serializable {
    private String blogId;

    public String getBlogId() {
        return this.blogId;
    }

    public void setBlogId(String blogId) {
        this.blogId = blogId;
    }
}

