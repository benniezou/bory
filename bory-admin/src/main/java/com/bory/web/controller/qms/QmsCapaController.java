package com.bory.web.controller.qms;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.qms.capa.domain.Capa;
import com.bory.qms.capa.service.ICapaService;
import com.bory.qms.domain.dto.QmsDtos.CapaActionCompleteDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaActionDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaCreateDTO;
import com.bory.qms.domain.dto.QmsDtos.CapaVerifyDTO;

import jakarta.validation.Valid;

/**
 * CAPA Controller
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/qms/capa")
public class QmsCapaController extends BaseController
{
    @Autowired
    private ICapaService capaService;

    @PreAuthorize("@ss.hasPermi('qms:capa:list')")
    @GetMapping("/list")
    public TableDataInfo list(Capa query)
    {
        return getDataTable(capaService.selectPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('qms:capa:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(capaService.detail(id));
    }

    @PreAuthorize("@ss.hasPermi('qms:capa:add')")
    @Log(title = "CAPA", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody CapaCreateDTO dto)
    {
        return success(capaService.create(dto, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('qms:capa:edit')")
    @Log(title = "CAPA", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public AjaxResult edit(@PathVariable Long id, @RequestBody CapaCreateDTO dto)
    {
        capaService.update(dto, id, getUserId());
        return success();
    }

    /**
     * 记录原因分析
     */
    @PreAuthorize("@ss.hasPermi('qms:capa:edit')")
    @Log(title = "CAPA", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/analyze")
    public AjaxResult analyze(@PathVariable Long id, @RequestParam String rootCauseMethod,
            @RequestParam String rootCauseDescription)
    {
        capaService.analyze(id, rootCauseMethod, rootCauseDescription, getUserId());
        return success();
    }

    /**
     * 新增纠正预防措施
     */
    @PreAuthorize("@ss.hasPermi('qms:capa:action')")
    @Log(title = "CAPA", businessType = BusinessType.INSERT)
    @PostMapping("/actions")
    public AjaxResult addAction(@Valid @RequestBody CapaActionDTO dto)
    {
        return success(capaService.addAction(dto, getUserId()));
    }

    /**
     * 完成措施（必须填写完成证据）
     */
    @PreAuthorize("@ss.hasPermi('qms:capa:action')")
    @Log(title = "CAPA", businessType = BusinessType.UPDATE)
    @PostMapping("/actions/complete")
    public AjaxResult completeAction(@Valid @RequestBody CapaActionCompleteDTO dto)
    {
        capaService.completeAction(dto, getUserId());
        return success();
    }

    /**
     * 效果验证（通过关闭；不通过退回措施）
     */
    @PreAuthorize("@ss.hasPermi('qms:capa:verify')")
    @Log(title = "CAPA", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/verify")
    public AjaxResult verify(@PathVariable Long id, @Valid @RequestBody CapaVerifyDTO dto)
    {
        dto.setCapaId(id);
        capaService.verify(dto, getUserId());
        return success();
    }

    @PreAuthorize("@ss.hasPermi('qms:capa:close')")
    @Log(title = "CAPA", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/cancel")
    public AjaxResult cancel(@PathVariable Long id, @RequestParam String reason)
    {
        capaService.cancel(id, reason, getUserId());
        return success();
    }
}
