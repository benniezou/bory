
package com.bory.weaver.pojo.eb.params;

import java.io.Serializable;

public class EbVo
implements Serializable {
    private String accessToken;
    private Long userid;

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
}

