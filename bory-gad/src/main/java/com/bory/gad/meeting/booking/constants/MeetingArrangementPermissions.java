package com.bory.gad.meeting.booking.constants;

/** GAD-04 批次5B 会议安排权限码。 */
public final class MeetingArrangementPermissions {

    private MeetingArrangementPermissions() {
    }

    public static final String LIST = "gad:meeting:arrangement:list";

    public static final String QUERY = "gad:meeting:arrangement:query";

    public static final String ADD = "gad:meeting:arrangement:add";

    public static final String EDIT = "gad:meeting:arrangement:edit";

    public static final String CONFIRM = "gad:meeting:arrangement:confirm";

    public static final String REJECT = "gad:meeting:arrangement:reject";
}
