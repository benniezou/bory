
package com.bory.weaver.pojo.attend.params;

import java.io.Serializable;

public class AttendCheckVo
implements Serializable {
    private Long userid;
    private String type;
    private String longitude;
    private String latitude;
    private String checkAddress;
    private String wifiId;
    private String wifiName;
    private String accessToken;

    public AttendCheckVo() {
    }

    public AttendCheckVo(Long userid, String type, String accessToken) {
        this.userid = userid;
        this.type = type;
        this.accessToken = accessToken;
    }

    public AttendCheckVo(Long userid, String type, String longitude, String latitude, String checkAddress, String wifiId, String wifiName, String accessToken) {
        this.userid = userid;
        this.type = type;
        this.longitude = longitude;
        this.latitude = latitude;
        this.checkAddress = checkAddress;
        this.wifiId = wifiId;
        this.wifiName = wifiName;
        this.accessToken = accessToken;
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

    public String getType() {
        return this.type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getLongitude() {
        return this.longitude;
    }

    public void setLongitude(String longitude) {
        this.longitude = longitude;
    }

    public String getLatitude() {
        return this.latitude;
    }

    public void setLatitude(String latitude) {
        this.latitude = latitude;
    }

    public String getCheckAddress() {
        return this.checkAddress;
    }

    public void setCheckAddress(String checkAddress) {
        this.checkAddress = checkAddress;
    }

    public String getWifiId() {
        return this.wifiId;
    }

    public void setWifiId(String wifiId) {
        this.wifiId = wifiId;
    }

    public String getWifiName() {
        return this.wifiName;
    }

    public void setWifiName(String wifiName) {
        this.wifiName = wifiName;
    }
}

