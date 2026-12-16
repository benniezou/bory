package com.bory.gad.site.office.vo;

import java.util.ArrayList;
import java.util.List;

/**
 * 办公场所动作结果。
 *
 * <p>成功和「被阻止」都返回 HTTP 200：data.success 区分结果，
 * blockers 为空表示成功；有 blockers 表示未修改档案，前端弹清单让用户处理。
 */
public class OfficeSiteActionVO {

    private boolean success;

    private String message;

    private List<OfficeSiteBlockerVO> blockers = new ArrayList<OfficeSiteBlockerVO>();

    private String currentStatus;

    public OfficeSiteActionVO() {
    }

    public static OfficeSiteActionVO success(String message, String currentStatus) {
        OfficeSiteActionVO vo = new OfficeSiteActionVO();
        vo.setSuccess(true);
        vo.setMessage(message);
        vo.setCurrentStatus(currentStatus);
        return vo;
    }

    public static OfficeSiteActionVO blocked(
            String message,
            List<OfficeSiteBlockerVO> blockers,
            String currentStatus) {
        OfficeSiteActionVO vo = new OfficeSiteActionVO();
        vo.setSuccess(false);
        vo.setMessage(message);
        vo.setBlockers(blockers);
        vo.setCurrentStatus(currentStatus);
        return vo;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public List<OfficeSiteBlockerVO> getBlockers() {
        return blockers;
    }

    public void setBlockers(List<OfficeSiteBlockerVO> blockers) {
        this.blockers = blockers == null ? new ArrayList<OfficeSiteBlockerVO>() : blockers;
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(String currentStatus) {
        this.currentStatus = currentStatus;
    }
}
