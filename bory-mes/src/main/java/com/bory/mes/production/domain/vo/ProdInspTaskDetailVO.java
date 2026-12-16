package com.bory.mes.production.domain.vo;

import java.util.List;

import com.bory.mes.production.domain.ProdInspTask;
import com.bory.mes.production.domain.ProdInspTaskItem;

/**
 * 巡检任务详情出参：主档 + 现场实测明细 + 检验标准名称
 *
 * @author bory
 * @date 2026-12-02
 */
public class ProdInspTaskDetailVO
{
    /** 任务主档 */
    private ProdInspTask task;

    /** 检验标准名称（基线被删后仍按快照回显基线ID，名称为空） */
    private String baselineName;

    /** 现场实测明细（按 sortOrder 升序） */
    private List<ProdInspTaskItem> items;

    public ProdInspTask getTask() { return task; }
    public void setTask(ProdInspTask task) { this.task = task; }

    public String getBaselineName() { return baselineName; }
    public void setBaselineName(String baselineName) { this.baselineName = baselineName; }

    public List<ProdInspTaskItem> getItems() { return items; }
    public void setItems(List<ProdInspTaskItem> items) { this.items = items; }
}
