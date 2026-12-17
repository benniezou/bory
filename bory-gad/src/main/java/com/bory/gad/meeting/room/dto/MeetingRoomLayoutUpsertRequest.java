package com.bory.gad.meeting.room.dto;

/** 会议室座位布局新增/修改请求。 */
public class MeetingRoomLayoutUpsertRequest {

    private Long id;

    private Long companyId;

    private Long roomId;

    private String layoutCode;

    private String layoutName;

    /** THEATER/CLASSROOM/U_SHAPE/BOARDROOM/ROUND/OTHER */
    private String layoutType;

    private Integer seatCount;

    /** 合法 JSON 字符串，可空。 */
    private String layoutConfig;

    /** 0/1，默认 0；设为 1 时自动清除同会议室其他默认布局。 */
    private Integer isDefault;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public String getLayoutCode() { return layoutCode; }
    public void setLayoutCode(String layoutCode) { this.layoutCode = layoutCode; }
    public String getLayoutName() { return layoutName; }
    public void setLayoutName(String layoutName) { this.layoutName = layoutName; }
    public String getLayoutType() { return layoutType; }
    public void setLayoutType(String layoutType) { this.layoutType = layoutType; }
    public Integer getSeatCount() { return seatCount; }
    public void setSeatCount(Integer seatCount) { this.seatCount = seatCount; }
    public String getLayoutConfig() { return layoutConfig; }
    public void setLayoutConfig(String layoutConfig) { this.layoutConfig = layoutConfig; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
}
