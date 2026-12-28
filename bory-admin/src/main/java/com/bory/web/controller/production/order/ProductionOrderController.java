package com.bory.web.controller.production.order;

import java.time.LocalDate;
import java.util.List;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.dto.MoCompleteRequest;
import com.bory.mes.production.domain.dto.MoPickRequest;
import com.bory.pmc.mrp.service.IMrpLinkageQueryService;
import com.bory.mes.production.service.IProductionOrderService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 生产工单Controller
 * <p>
 * 单据动线：建单（BOM 展开）→ 下达锁料 → 领料 → 报工 → 完工入库，任一步可作废（未领料时）。
 * 已下达后在途区间可暂停/恢复；领料或报工后不再允许作废时，走关闭端点终止未完数量
 * （关闭前校验未完结报工、质量冻结与在途采购建议）。
 * 库存侧只通过 bory-inventory 的预占/出库/入库单据落地，本控制器不暴露库存细节，
 * 下达返回齐套结论与缺口建议，领料与完工返回生成的库存单号/单据ID。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/production/order")
public class ProductionOrderController extends BaseController
{
    /** 暂停/关闭原因长度上限（与 service 侧一致） */
    private static final int REASON_MAX_LENGTH = 200;

    @Autowired
    private IProductionOrderService moService;

    @Autowired
    private IMrpLinkageQueryService linkageQueryService;

    /**
     * 工单分页列表（工单号/产品模糊，状态/类型/齐套/车间精确）；
     * mes:esop:match:query 为 ESOP 匹配页（FE-03）"从生产订单加载"只读别名
     */
    @PreAuthorize("@ss.hasPermi('production:order:list') or @ss.hasPermi('mes:esop:match:query')")
    @GetMapping("/list")
    public TableDataInfo list(ProductionOrder query)
    {
        return getDataTable(moService.selectMoPage(startPage(), query));
    }

    /**
     * 工单详情（主档 + 用料行含未领量 + 工序报工记录）；
     * mes:esop:match:query 为 ESOP 匹配页（FE-03）"从生产订单加载"只读别名
     */
    @PreAuthorize("@ss.hasPermi('production:order:query') or @ss.hasPermi('mes:esop:match:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(moService.selectMoById(id));
    }

    /**
     * 工单 MRP 溯源：来源建议明细、父工单链与直接子工单
     */
    @PreAuthorize("@ss.hasPermi('production:order:query')")
    @GetMapping("/{id}/trace")
    public AjaxResult trace(@PathVariable Long id)
    {
        return success(linkageQueryService.selectOrderTrace(id));
    }

    /**
     * 工单状态流转日志（倒序，含 MRP 重算触发标记）
     */
    @PreAuthorize("@ss.hasPermi('production:order:query')")
    @GetMapping("/{id}/state-logs")
    public AjaxResult stateLogs(@PathVariable Long id)
    {
        return success(linkageQueryService.selectStateLogs(id));
    }

    /**
     * 新建草稿工单：未传用料行时按已发布默认 BOM 单层展开，工单号由统一编码引擎发号
     */
    @PreAuthorize("@ss.hasPermi('production:order:add')")
    @Log(title = "生产工单", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "生产工单正在创建，请勿重复提交")
    @PostMapping
    public AjaxResult add(@Valid @RequestBody ProductionOrder mo)
    {
        return success(moService.createMo(mo, getUsername()));
    }

    /**
     * 修改草稿工单
     */
    @PreAuthorize("@ss.hasPermi('production:order:edit')")
    @Log(title = "生产工单", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@Valid @RequestBody ProductionOrder mo)
    {
        moService.updateMo(mo, getUsername());
        return success();
    }

    /**
     * 批量删除草稿工单
     */
    @PreAuthorize("@ss.hasPermi('production:order:remove')")
    @Log(title = "生产工单", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable Long[] ids)
    {
        return toAjax(moService.deleteMoByIds(ids));
    }

    /**
     * 下达工单并按发料仓库 FIFO 预占库存，返回齐套结论与缺口建议；可重复调用补锁
     */
    @PreAuthorize("@ss.hasPermi('production:order:release')")
    @Log(title = "生产工单下达", businessType = BusinessType.UPDATE)
    @PutMapping("/release/{id}")
    public AjaxResult release(@PathVariable Long id,
            @RequestParam(required = false) Long warehouseSiteId)
    {
        return success(moService.releaseMo(id, warehouseSiteId, getUsername()));
    }

    /**
     * 生产领料：按发料仓库分组生成 PRODUCTION_PICK 出库单并立即过账
     */
    @PreAuthorize("@ss.hasPermi('production:order:pick')")
    @Log(title = "生产领料", businessType = BusinessType.INSERT)
    @PostMapping("/pick")
    public AjaxResult pick(@RequestBody @Valid MoPickRequest request)
    {
        List<String> issueNos = moService.pickMaterials(request, getUsername());
        return success(issueNos);
    }

    /**
     * 工序报工：追加报工记录并把已下达工单推进为生产中；同工序累计（合格+报废）不得超过计划数量
     */
    @PreAuthorize("@ss.hasPermi('production:order:report')")
    @Log(title = "工序报工", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "报工正在提交，请勿重复提交")
    @PostMapping("/report")
    public AjaxResult report(@Valid @RequestBody ProductionWorkReport report)
    {
        return success(moService.reportWork(report, getUsername()));
    }

    /**
     * 完工入库：生成 PRODUCTION 入库单并走完提交→审核→过账，返回入库单ID；已完工工单不可重复入库
     */
    @PreAuthorize("@ss.hasPermi('production:order:complete')")
    @Log(title = "生产完工入库", businessType = BusinessType.INSERT)
    @RepeatSubmit(interval = 5000, message = "工单完工正在提交，请勿重复提交")
    @PostMapping("/complete")
    public AjaxResult complete(@RequestBody @Valid MoCompleteRequest request)
    {
        return success(moService.completeMo(request, getUsername()));
    }

    /**
     * 作废工单：释放有效预占并忽略本单 MRP 建议
     */
    @PreAuthorize("@ss.hasPermi('production:order:cancel')")
    @Log(title = "生产工单作废", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{id}")
    public AjaxResult cancel(@PathVariable Long id)
    {
        moService.cancelMo(id, getUsername());
        return success();
    }

    /**
     * 暂停工单：在途工单（已下达/生产中/部分完工）挂起为已暂停，预占与齐套状态保持不变
     */
    @PreAuthorize("@ss.hasPermi('production:order:pause')")
    @Log(title = "生产工单暂停", businessType = BusinessType.UPDATE)
    @PutMapping("/pause/{id}")
    public AjaxResult pause(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        moService.pauseMo(id, normalizeReason(reason), getUsername());
        return success();
    }

    /**
     * 恢复工单：已暂停工单按实况回到已下达/生产中/部分完工
     */
    @PreAuthorize("@ss.hasPermi('production:order:resume')")
    @Log(title = "生产工单恢复", businessType = BusinessType.UPDATE)
    @PutMapping("/resume/{id}")
    public AjaxResult resume(@PathVariable Long id)
    {
        moService.resumeMo(id, getUsername());
        return success();
    }

    /**
     * 关闭工单：校验未完结报工/质量冻结/在途采购建议后终止未完数量并释放残留预占
     */
    @PreAuthorize("@ss.hasPermi('production:order:close')")
    @Log(title = "生产工单关闭", businessType = BusinessType.UPDATE)
    @PutMapping("/close/{id}")
    public AjaxResult close(@PathVariable Long id, @RequestParam(required = false) String reason)
    {
        moService.closeMo(id, normalizeReason(reason), getUsername());
        return success();
    }

    /**
     * 车间负荷汇总（按计划日期区间过滤，返回完成率）
     */
    @PreAuthorize("@ss.hasPermi('production:order:list')")
    @GetMapping("/workshop-load")
    public AjaxResult workshopLoad(@RequestParam(required = false) Long workshopSiteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate)
    {
        return success(moService.selectWorkshopLoadSummary(workshopSiteId, beginDate, endDate));
    }

    /** 暂停/关闭原因归一：空白视同未填，超长直接拒绝（防止超长文本灌入操作日志与状态日志） */
    private static String normalizeReason(String reason)
    {
        if (!StringUtils.hasText(reason))
        {
            return null;
        }
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX_LENGTH)
        {
            throw new ServiceException("操作原因不能超过 " + REASON_MAX_LENGTH + " 个字符");
        }
        return trimmed;
    }
}
