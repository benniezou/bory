package com.bory.sop.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.utils.SecurityUtils;
import com.bory.sop.domain.SopReadAck;
import com.bory.sop.domain.SopReadRecord;
import com.bory.sop.domain.dto.SopAckRequest;
import com.bory.sop.domain.dto.SopViewRequest;
import com.bory.sop.service.ISopAckService;
import com.bory.sop.service.ISopMasterService;
import com.bory.sop.service.ISopReadService;
import com.bory.sop.service.ISopVersionService;

/**
 * 员工阅读与签收（§3.1.11/§3.1.12，W04：员工身份一律取服务端登录态，请求体自报无效）。
 * <p>阅读上报 isAuthenticated 即可（工作台侧另有 mes:esop:* 线）；签收动作保留员工侧动作码
 * sop:read:ack（§10.1 归并口径）；阅读页候选版本与当前生效版本内容快照同样以 sop:read:ack
 * 提供最小只读入口（仅 ACTIVE+EFFECTIVE，不放开管理列表/历史快照权限）。</p>
 */
@RestController
@RequestMapping("/sop/read")
public class SopReadController extends BaseController
{
    private final ISopReadService readService;

    private final ISopAckService ackService;

    private final ISopMasterService masterService;

    private final ISopVersionService versionService;

    public SopReadController(ISopReadService readService, ISopAckService ackService,
            ISopMasterService masterService, ISopVersionService versionService)
    {
        this.readService = readService;
        this.ackService = ackService;
        this.masterService = masterService;
        this.versionService = versionService;
    }

    /** 员工侧可选生效版本（仅 ACTIVE 主档 + 当前有效版本 EFFECTIVE，最小字段）。 */
    @PreAuthorize("@ss.hasPermi('sop:read:ack')")
    @GetMapping("/standards")
    public AjaxResult standards()
    {
        return AjaxResult.success(masterService.listActiveEffectiveStandards());
    }

    /** 员工侧版本内容快照（仅当前生效版本可读，不暴露历史/草稿快照）。 */
    @PreAuthorize("@ss.hasPermi('sop:read:ack')")
    @GetMapping("/version/{versionId}/content")
    public AjaxResult content(@PathVariable("versionId") Long versionId)
    {
        return AjaxResult.success(versionService.getEffectiveSnapshot(versionId));
    }

    @PreAuthorize("isAuthenticated()")
    @Log(title = "SOP阅读上报", businessType = BusinessType.INSERT, isSaveResponseData = false)
    @PostMapping("/view")
    public AjaxResult view(@RequestBody SopViewRequest request)
    {
        return AjaxResult.success(readService.recordView(request, SecurityUtils.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('sop:read:ack')")
    @Log(title = "SOP签收", businessType = BusinessType.INSERT, isSaveResponseData = false)
    @PostMapping("/ack")
    public AjaxResult ack(@RequestBody SopAckRequest request)
    {
        return AjaxResult.success(ackService.ack(request.getVersionId(), request.getChannel(),
                SecurityUtils.getUserId()));
    }

    @PreAuthorize("isAuthenticated()")
    @GetMapping("/my/acks")
    public TableDataInfo myAcks(@RequestParam(value = "ackStatus", required = false) String ackStatus,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        SopReadAck query = new SopReadAck();
        query.setEmployeeId(SecurityUtils.getUserId());
        query.setAckStatus(ackStatus);
        IPage<SopReadAck> page = ackService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    @PreAuthorize("@ss.hasPermi('sop:standard:list')")
    @GetMapping("/records")
    public TableDataInfo records(SopReadRecord query,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        IPage<SopReadRecord> page = readService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }

    /** 版本级签收完成度查询（管理侧盯未签收：page 过滤 PENDING 即未签收清单）。 */
    @PreAuthorize("@ss.hasPermi('sop:standard:list')")
    @GetMapping("/version/{versionId}/pending")
    public TableDataInfo pending(@PathVariable("versionId") Long versionId,
            @RequestParam(value = "pageNum", defaultValue = "1") int pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize)
    {
        SopReadAck query = new SopReadAck();
        query.setSopVersionId(versionId);
        query.setAckStatus("PENDING");
        IPage<SopReadAck> page = ackService.page(query, pageNum, pageSize);
        TableDataInfo table = new TableDataInfo(page.getRecords(), page.getTotal());
        table.setCode(200);
        table.setMsg("查询成功");
        return table;
    }
}
