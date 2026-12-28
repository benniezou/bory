
package com.bory.weaver.pojo.room.res.vo;

import java.io.Serializable;

public class RoomEvent
implements Serializable {
    private Integer permission;
    private RoomCreator creater;
    private RoomAgenda agenda;
    private Room room;
    private String className;
    private Long creator;

    public String getClassName() {
        return this.className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public Long getCreator() {
        return this.creator;
    }

    public void setCreator(Long creator) {
        this.creator = creator;
    }

    public Integer getPermission() {
        return this.permission;
    }

    public void setPermission(Integer permission) {
        this.permission = permission;
    }

    public RoomCreator getCreater() {
        return this.creater;
    }

    public void setCreater(RoomCreator creater) {
        this.creater = creater;
    }

    public RoomAgenda getAgenda() {
        return this.agenda;
    }

    public void setAgenda(RoomAgenda agenda) {
        this.agenda = agenda;
    }

    public Room getRoom() {
        return this.room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }
}

