
package com.bory.weaver.pojo.calendar.params.vo;

import java.io.Serializable;
import java.util.List;

public class PlaceType
implements Serializable {
    private String placeType;
    private String place;
    private List<Long> roomIds;

    public String getPlaceType() {
        return this.placeType;
    }

    public void setPlaceType(String placeType) {
        this.placeType = placeType;
    }

    public String getPlace() {
        return this.place;
    }

    public void setPlace(String place) {
        this.place = place;
    }

    public List<Long> getRoomIds() {
        return this.roomIds;
    }

    public void setRoomIds(List<Long> roomIds) {
        this.roomIds = roomIds;
    }
}

