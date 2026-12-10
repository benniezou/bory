package com.bory.pm.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pm.domain.PmProjectBudget;
import com.bory.pm.domain.PmProjectBudgetChange;
import com.bory.pm.domain.PmProjectBudgetItem;
import com.bory.pm.domain.dto.PmBudgetAllocationSaveDTO;
import com.bory.pm.domain.dto.PmBudgetChangeDTO;
import com.bory.pm.domain.dto.PmBudgetSaveDTO;
import com.bory.pm.domain.vo.PmBudgetDetailVO;
import java.util.List;

/**
 * 项目预算服务（主档 / 明细 / 阶段月度分配 / 预算调整）
 *
 * @author bory
 * @date 2026-12-08
 */
public interface IPmBudgetService
{
    /** 预算分页 */
    IPage<PmProjectBudget> pageBudgets(Page<PmProjectBudget> page, PmProjectBudget query);

    /** 预算详情：主档 + 明细 + 阶段/月度分配 */
    PmBudgetDetailVO getBudgetDetail(Long id);

    /** 新增预算：一个项目仅一份预算，编号 PM_BUDGET，初始 DRAFT，总额=明细合计 */
    Long createBudget(PmBudgetSaveDTO dto);

    /** 编辑预算：仅 DRAFT，明细整体替换，总额服务端重算 */
    boolean updateBudget(PmBudgetSaveDTO dto);

    /** 删除预算：仅 DRAFT，连带软删明细与分配 */
    boolean deleteBudget(Long id);

    /** 生效：DRAFT → ACTIVE，提交/批准信息取当前用户与当前时间 */
    boolean activate(Long id);

    /** 冻结：ACTIVE → FROZEN，原因写入备注 */
    boolean freeze(Long id, String reason);

    /** 维护某个预算明细的阶段/月度分配（整体替换） */
    boolean saveAllocations(PmBudgetAllocationSaveDTO dto);

    /** 预算调整：仅 ACTIVE，写调整履历并应用新的明细集合（版本 +1） */
    Long changeBudget(Long id, PmBudgetChangeDTO dto);

    /** 预算调整履历分页 */
    IPage<PmProjectBudgetChange> pageChanges(Page<PmProjectBudgetChange> page, PmProjectBudgetChange query);

    /** 预算明细分页外的全量列表（按行号升序） */
    List<PmProjectBudgetItem> listItems(Long budgetId);
}
