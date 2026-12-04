
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;

public class Addr
implements Serializable {
    private String longitude;
    private String latitude;
    private String address;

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

    public String getAddress() {
        return this.address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}

