package com.bory.pm.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 预算新增/编辑请求
 * <p>
 * 明细整表替换：服务端按提交顺序重排 item_no，并重算预算总额，客户端传入的总额一律忽略。
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmBudgetSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 预算币种，留空取项目本位币 */
    private String currency;
    private String remark;
    /** 预算明细，新增/编辑时整体替换 */
    @NotEmpty(message = "预算明细不能为空")
    private List<@Valid PmBudgetItemSaveDTO> items;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<PmBudgetItemSaveDTO> getItems() { return items; }
    public void setItems(List<PmBudgetItemSaveDTO> items) { this.items = items; }
}
