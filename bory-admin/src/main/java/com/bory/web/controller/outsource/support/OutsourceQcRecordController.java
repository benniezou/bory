package com.bory.web.controller.outsource.support;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.outsource.domain.OsQcRecord;
import com.bory.outsource.domain.dto.OsQcJudgeDTO;
import com.bory.outsource.service.IOutsourceQcService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 委外质检记录 Controller：本层只做权限、分页与操作人透传。
 *
 * @author bory
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/outsource/qc-records")
public class OutsourceQcRecordController extends BaseController
{
    @Autowired
    private IOutsourceQcService qcService;

    /**
     * 待检/已检分页列表
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:query')")
    @GetMapping("/list")
    public TableDataInfo list(OsQcRecord query)
    {
        return getDataTable(qcService.selectQcPage(startPage(), query));
    }

    /**
     * 质检详情
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(qcService.selectQcDetail(id));
    }

    /**
     * 判定放行
     */
    @PreAuthorize("@ss.hasPermi('outsource:receipt:judge')")
    @Log(title = "委外质检", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/judge")
    public AjaxResult judge(@PathVariable Long id, @RequestBody OsQcJudgeDTO dto)
    {
        qcService.judge(id, dto, getUsername());
        return success();
    }
}
