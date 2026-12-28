
package com.bory.weaver.pojo.room.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.room.res.vo.Room;
import com.bory.weaver.pojo.room.res.vo.RoomEvent;

import java.util.List;

public class RoomResultVo
extends MessageResult {
    private Room room;
    private List<Room> rooms;
    private List<RoomEvent> events;

    public Room getRoom() {
        return this.room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public List<Room> getRooms() {
        return this.rooms;
    }

    public void setRooms(List<Room> rooms) {
        this.rooms = rooms;
    }

    public List<RoomEvent> getEvents() {
        return this.events;
    }

    public void setEvents(List<RoomEvent> events) {
        this.events = events;
    }
}

