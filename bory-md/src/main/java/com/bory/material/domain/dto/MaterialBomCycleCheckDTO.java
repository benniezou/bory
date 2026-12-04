package com.bory.material.domain.dto;

import java.util.List;

import com.bory.material.domain.MaterialBomItem;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * BOM 子件明细保存/循环校验入参
 * <p>
 * 保存与校验共用同一个 DTO：一次提交的是「整份草稿明细」，服务端先做循环引用检查，
 * 再整表替换，避免增量更新留下旧行。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomCycleCheckDTO
{
    /** BOM 主表ID */
    @NotNull(message = "BOM主表ID不能为空")
    private Long bomId;

    /** 子件明细列表（整份草稿，提交空列表表示清空明细） */
    @NotNull(message = "子件明细列表不能为空")
    private List<MaterialBomItem> itemList;

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public List<MaterialBomItem> getItemList() { return itemList; }
    public void setItemList(List<MaterialBomItem> itemList) { this.itemList = itemList; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("bomId", getBomId())
                .append("itemList", getItemList())
                .toString();
    }
}
