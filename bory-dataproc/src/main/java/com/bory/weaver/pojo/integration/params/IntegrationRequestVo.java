
package com.bory.weaver.pojo.integration.params;

import java.io.Serializable;
import java.util.List;

public class IntegrationRequestVo
implements Serializable {
    private String accessToken;
    private List<String> channelIds;
    private List<String> requestIds;

    public String getAccessToken() {
        return this.accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }

    public List<String> getChannelIds() {
        return this.channelIds;
    }

    public void setChannelIds(List<String> channelIds) {
        this.channelIds = channelIds;
    }

    public List<String> getRequestIds() {
        return this.requestIds;
    }

    public void setRequestIds(List<String> requestIds) {
        this.requestIds = requestIds;
    }
}

