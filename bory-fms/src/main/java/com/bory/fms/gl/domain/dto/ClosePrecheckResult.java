package com.bory.fms.gl.domain.dto;

import java.util.ArrayList;
import java.util.List;

public class ClosePrecheckResult
{
    private Long periodId;

    private String periodName;

    private boolean ready;

    private List<Item> items = new ArrayList<>();

    public Long getPeriodId()
    {
        return periodId;
    }

    public void setPeriodId(Long periodId)
    {
        this.periodId = periodId;
    }

    public String getPeriodName()
    {
        return periodName;
    }

    public void setPeriodName(String periodName)
    {
        this.periodName = periodName;
    }

    public boolean isReady()
    {
        return ready;
    }

    public void setReady(boolean ready)
    {
        this.ready = ready;
    }

    public List<Item> getItems()
    {
        return items;
    }

    public void setItems(List<Item> items)
    {
        this.items = items;
    }

    public static class Item
    {
        private String code;

        private String label;

        private boolean passed;

        private boolean skipped;

        private String detail;

        public Item()
        {
        }

        public Item(String code, String label, boolean passed, boolean skipped, String detail)
        {
            this.code = code;
            this.label = label;
            this.passed = passed;
            this.skipped = skipped;
            this.detail = detail;
        }

        public String getCode()
        {
            return code;
        }

        public void setCode(String code)
        {
            this.code = code;
        }

        public String getLabel()
        {
            return label;
        }

        public void setLabel(String label)
        {
            this.label = label;
        }

        public boolean isPassed()
        {
            return passed;
        }

        public void setPassed(boolean passed)
        {
            this.passed = passed;
        }

        public boolean isSkipped()
        {
            return skipped;
        }

        public void setSkipped(boolean skipped)
        {
            this.skipped = skipped;
        }

        public String getDetail()
        {
            return detail;
        }

        public void setDetail(String detail)
        {
            this.detail = detail;
        }
    }
}
