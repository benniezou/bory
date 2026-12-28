
package com.bory.weaver.pojo.placard.params;

import java.io.Serializable;

public class PlaCardVo
implements Serializable {
    private String accessToken;
    private Long userid;
    private Integer pageNo;
    private Integer datamap;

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

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getDatamap() {
        return this.datamap;
    }

    public void setDatamap(Integer datamap) {
        this.datamap = datamap;
    }
}

