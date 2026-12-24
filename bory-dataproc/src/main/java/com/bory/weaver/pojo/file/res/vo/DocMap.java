
package com.bory.weaver.pojo.file.res.vo;

import java.io.Serializable;

public class DocMap
implements Serializable {
    private String secretLevelValidity;
    private Integer secretLevel;

    public String getSecretLevelValidity() {
        return this.secretLevelValidity;
    }

    public void setSecretLevelValidity(String secretLevelValidity) {
        this.secretLevelValidity = secretLevelValidity;
    }

    public Integer getSecretLevel() {
        return this.secretLevel;
    }

    public void setSecretLevel(Integer secretLevel) {
        this.secretLevel = secretLevel;
    }
}

