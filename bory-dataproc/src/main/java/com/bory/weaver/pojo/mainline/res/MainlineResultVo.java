
package com.bory.weaver.pojo.mainline.res;

import com.bory.weaver.pojo.MessageResult;
import com.bory.weaver.pojo.mainline.res.vo.*;

import java.util.List;

public class MainlineResultVo
extends MessageResult {
    private Long mainlineId;
    private MainlineInfo mainline;
    private List<MainlineInfo> mainlines;
    private List<MainlineTask> tasks;
    private List<MainlineDomain> domains;
    private List<MainlineGroup> mainlineGroups;
    private MainlineFormInfo formInfo;

    public MainlineFormInfo getFormInfo() {
        return this.formInfo;
    }

    public void setFormInfo(MainlineFormInfo formInfo) {
        this.formInfo = formInfo;
    }

    public List<MainlineGroup> getMainlineGroups() {
        return this.mainlineGroups;
    }

    public void setMainlineGroups(List<MainlineGroup> mainlineGroups) {
        this.mainlineGroups = mainlineGroups;
    }

    public List<MainlineDomain> getDomains() {
        return this.domains;
    }

    public void setDomains(List<MainlineDomain> domains) {
        this.domains = domains;
    }

    public List<MainlineTask> getTasks() {
        return this.tasks;
    }

    public void setTasks(List<MainlineTask> tasks) {
        this.tasks = tasks;
    }

    public List<MainlineInfo> getMainlines() {
        return this.mainlines;
    }

    public void setMainlines(List<MainlineInfo> mainlines) {
        this.mainlines = mainlines;
    }

    public MainlineInfo getMainline() {
        return this.mainline;
    }

    public void setMainline(MainlineInfo mainline) {
        this.mainline = mainline;
    }

    public Long getMainlineId() {
        return this.mainlineId;
    }

    public void setMainlineId(Long mainlineId) {
        this.mainlineId = mainlineId;
    }
}

