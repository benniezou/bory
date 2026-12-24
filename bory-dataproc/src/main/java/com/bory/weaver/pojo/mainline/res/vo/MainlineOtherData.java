
package com.bory.weaver.pojo.mainline.res.vo;

import java.io.Serializable;
import java.util.List;

public class MainlineOtherData
implements Serializable {
    private List<MainlineStage> stages;
    private List<MainlineParticipate> participate;
    private List<MainlineSharer> sharer;
    private List<MainlineFormData> formDatas;

    public List<MainlineStage> getStages() {
        return this.stages;
    }

    public void setStages(List<MainlineStage> stages) {
        this.stages = stages;
    }

    public List<MainlineParticipate> getParticipate() {
        return this.participate;
    }

    public void setParticipate(List<MainlineParticipate> participate) {
        this.participate = participate;
    }

    public List<MainlineSharer> getSharer() {
        return this.sharer;
    }

    public void setSharer(List<MainlineSharer> sharer) {
        this.sharer = sharer;
    }

    public List<MainlineFormData> getFormDatas() {
        return this.formDatas;
    }

    public void setFormDatas(List<MainlineFormData> formDatas) {
        this.formDatas = formDatas;
    }
}

