
package com.bory.weaver.pojo.task.params.vo;

import java.io.Serializable;
import java.util.List;

public class EntityRepeatWeb
implements Serializable {
    private String repeatType;
    private Integer frequency;
    private String orderType;
    private Integer countDays;
    private List<String> weekRepeatDate;
    private String endRepeatType;
    private Integer repeatCount;
    private String endRepeatTime;
    private String dateModel;
    private boolean includeSubTask;
    private boolean includeRelatedMatter;

    public String getRepeatType() {
        return this.repeatType;
    }

    public void setRepeatType(String repeatType) {
        this.repeatType = repeatType;
    }

    public Integer getFrequency() {
        return this.frequency;
    }

    public void setFrequency(Integer frequency) {
        this.frequency = frequency;
    }

    public String getOrderType() {
        return this.orderType;
    }

    public void setOrderType(String orderType) {
        this.orderType = orderType;
    }

    public Integer getCountDays() {
        return this.countDays;
    }

    public void setCountDays(Integer countDays) {
        this.countDays = countDays;
    }

    public List<String> getWeekRepeatDate() {
        return this.weekRepeatDate;
    }

    public void setWeekRepeatDate(List<String> weekRepeatDate) {
        this.weekRepeatDate = weekRepeatDate;
    }

    public String getEndRepeatType() {
        return this.endRepeatType;
    }

    public void setEndRepeatType(String endRepeatType) {
        this.endRepeatType = endRepeatType;
    }

    public Integer getRepeatCount() {
        return this.repeatCount;
    }

    public void setRepeatCount(Integer repeatCount) {
        this.repeatCount = repeatCount;
    }

    public String getEndRepeatTime() {
        return this.endRepeatTime;
    }

    public void setEndRepeatTime(String endRepeatTime) {
        this.endRepeatTime = endRepeatTime;
    }

    public String getDateModel() {
        return this.dateModel;
    }

    public void setDateModel(String dateModel) {
        this.dateModel = dateModel;
    }

    public boolean isIncludeSubTask() {
        return this.includeSubTask;
    }

    public void setIncludeSubTask(boolean includeSubTask) {
        this.includeSubTask = includeSubTask;
    }

    public boolean isIncludeRelatedMatter() {
        return this.includeRelatedMatter;
    }

    public void setIncludeRelatedMatter(boolean includeRelatedMatter) {
        this.includeRelatedMatter = includeRelatedMatter;
    }
}

