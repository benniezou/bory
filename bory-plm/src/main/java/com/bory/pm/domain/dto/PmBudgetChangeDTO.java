package com.bory.pm.domain.dto;

import java.util.List;

/**
 * 预算调整请求：替换生效预算的明细集合，版本自增
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetChangeDTO
{
    /** 乐观锁版本号，必填；按该版本更新，冲突报错 */
    private Integer version;
    /** 调整原因，必填 */
    private String changeReason;
    /** 调整后的预算明细全量 */
    private List<PmBudgetItemSaveDTO> items;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public List<PmBudgetItemSaveDTO> getItems() { return items; }
    public void setItems(List<PmBudgetItemSaveDTO> items) { this.items = items; }
}
