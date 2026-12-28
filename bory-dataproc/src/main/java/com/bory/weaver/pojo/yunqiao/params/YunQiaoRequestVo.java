
package com.bory.weaver.pojo.yunqiao.params;

import java.io.Serializable;

public class YunQiaoRequestVo
implements Serializable {
    private String accessToken;
    private String agentKey;
    private String corpKey;
    private String thirdUserId;
    private String oaEmployeeId;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public String getAgentKey() {
        return this.agentKey;
    }

    public void setAgentKey(String agentKey) {
        this.agentKey = agentKey;
    }

    public String getCorpKey() {
        return this.corpKey;
    }

    public void setCorpKey(String corpKey) {
        this.corpKey = corpKey;
    }

    public String getThirdUserId() {
        return this.thirdUserId;
    }

    public void setThirdUserId(String thirdUserId) {
        this.thirdUserId = thirdUserId;
    }

    public String getOaEmployeeId() {
        return this.oaEmployeeId;
    }

    public void setOaEmployeeId(String oaEmployeeId) {
        this.oaEmployeeId = oaEmployeeId;
    }
}

