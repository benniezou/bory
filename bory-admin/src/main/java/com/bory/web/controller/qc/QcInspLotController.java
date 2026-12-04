package com.bory.web.controller.qc;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qc.domain.QcInspLot;
import com.bory.qc.domain.dto.QcJudgeSubmitDTO;
import com.bory.qc.service.IQcInspectionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 检验批Controller
 * <p>
 * 判定与放行同事务完成：库存状态转换、实测结果与 NCR 生成均在服务层一次落库。
 * 本层只做权限、分页与操作人透传。
 * </p>
 *
 * @author bory
 * @date 2026-12-01
 */
@RestController
@RequestMapping("/qc/insp-lot")
public class QcInspLotController extends BaseController
{
    @Autowired
    private IQcInspectionService qcInspectionService;

    /**
     * 检验批分页列表
     */
    @PreAuthorize("@ss.hasPermi('quality:inspLot:list')")
    @GetMapping("/list")
    public TableDataInfo list(QcInspLot lot)
    {
        return getDataTable(qcInspectionService.selectLotPage(startPage(), lot));
    }

    /**
     * 顶部四卡统计
     */
    @PreAuthorize("@ss.hasPermi('quality:inspLot:list')")
    @GetMapping("/stats")
    public AjaxResult stats()
    {
        return success(qcInspectionService.selectStats());
    }

    /**
     * 检验批详情（主档 + 库存关联 + 项目/实测结果）
     */
    @PreAuthorize("@ss.hasPermi('quality:inspLot:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(qcInspectionService.selectLotDetail(id));
    }

    /**
     * 判定并放行（库存转换 + NCR 同事务）
     */
    @PreAuthorize("@ss.hasPermi('quality:inspLot:judge')")
    @Log(title = "检验批", businessType = BusinessType.UPDATE)
    @PostMapping("/complete-judge")
    public AjaxResult completeJudge(@RequestBody QcJudgeSubmitDTO dto)
    {
        qcInspectionService.completeJudge(dto, getUsername());
        return success();
    }

    /**
     * 取消待检批
     */
    @PreAuthorize("@ss.hasPermi('quality:inspLot:cancel')")
    @Log(title = "检验批", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id)
    {
        qcInspectionService.cancelLot(id, getUsername());
        return success();
    }
}
