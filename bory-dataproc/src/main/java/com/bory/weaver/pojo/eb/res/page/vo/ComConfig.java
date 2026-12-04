
package com.bory.weaver.pojo.eb.res.page.vo;

import java.io.Serializable;

public class ComConfig
implements Serializable {
    private String id;
    private String pid;
    private String refCompId;
    private String type;
    private String tenantKey;
    private Config config;

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getPid() {
        return this.pid;
    }

    public void setPid(String pid) {
        this.pid = pid;
    }

    public String getRefCompId() {
        return this.refCompId;
    }

    public void setRefCompId(String refCompId) {
        this.refCompId = refCompId;
    }

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTenantKey() {
        return this.tenantKey;
    }

    public void setTenantKey(String tenantKey) {
        this.tenantKey = tenantKey;
    }

    public Config getConfig() {
        return this.config;
    }

    public void setConfig(Config config) {
        this.config = config;
    }
}

