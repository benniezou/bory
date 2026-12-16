package com.bory.web.controller.pmc.execution;

import java.util.Map;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.common.exception.ServiceException;
import com.bory.pmc.domain.PmcKitCheck;
import com.bory.pmc.service.IPmcKitCheckService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PMC 齐套检查 Controller（/pmc/kit）
 * <p>
 * 执行层多工单齐套：按优先级把共享供应分给具体生产工单的待领用料，只算不调——
 * 不锁库存、不写预占、不改工单状态。两类检查：SIMULATION 模拟齐套（全部在执行工单）、
 * RELEASE 下达复核（只圈草稿工单，下达动作仍由生产模块执行）。表内无删除权限
 * （pmc:kit 只有 list/query/run），故不提供删除端点。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/kit")
public class PmcKitController extends BaseController
{
    @Autowired
    private IPmcKitCheckService kitCheckService;

    /**
     * 执行齐套检查：body {scopeType: ALL/SITE/SCHEDULE, scopeRefId: 车间ID或排程计划ID（ALL 传空）,
     * checkType: SIMULATION/RELEASE（缺省 SIMULATION）}，返回本次检查单号与工单/齐套/缺料汇总
     */
    @PreAuthorize("@ss.hasPermi('pmc:kit:run')")
    @Log(title = "齐套检查", businessType = BusinessType.INSERT)
    @PostMapping("/run")
    public AjaxResult run(@RequestBody(required = false) Map<String, Object> body)
    {
        String scopeType = body == null || body.get("scopeType") == null
                ? null : String.valueOf(body.get("scopeType"));
        Long scopeRefId = toLong(body == null ? null : body.get("scopeRefId"));
        String checkType = body == null || body.get("checkType") == null
                ? null : String.valueOf(body.get("checkType"));
        return success(kitCheckService.run(scopeType, scopeRefId, checkType, getUsername()));
    }

    /**
     * 检查单分页（单号模糊/状态精确/check_time 区间 beginTime,endTime=yyyy-MM-dd），时间倒序
     */
    @PreAuthorize("@ss.hasPermi('pmc:kit:list')")
    @GetMapping("/list")
    public TableDataInfo list(PmcKitCheck query,
            @RequestParam(required = false) String beginTime,
            @RequestParam(required = false) String endTime)
    {
        return getDataTable(kitCheckService.selectCheckPage(startPage(),
                query == null ? null : query.getCheckNo(),
                query == null ? null : query.getStatus(), beginTime, endTime));
    }

    /**
     * 检查单详情（头表汇总 + 明细行总数/缺料行数统计）
     */
    @PreAuthorize("@ss.hasPermi('pmc:kit:query')")
    @GetMapping("/{id}")
    public AjaxResult getInfo(@PathVariable Long id)
    {
        return success(kitCheckService.selectCheckById(id));
    }

    /**
     * 检查明细行分页：lineStatus 精确、materialKeyword 对物料编码/名称模糊，
     * 每行附带供应来源明细 items 与预计齐套日（由跑单摘要还原）
     */
    @PreAuthorize("@ss.hasPermi('pmc:kit:query')")
    @GetMapping("/{id}/lines")
    public TableDataInfo lines(@PathVariable Long id,
            @RequestParam(required = false) String lineStatus,
            @RequestParam(required = false) String materialKeyword)
    {
        return getDataTable(kitCheckService.selectLinePage(startPage(), id, lineStatus, materialKeyword));
    }

    /** scopeRefId 兼容字符串/数字两种 JSON 写法（前端 Long 一般传字符串） */
    private static Long toLong(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Number number)
        {
            return number.longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty())
        {
            return null;
        }
        try
        {
            return Long.parseLong(text);
        }
        catch (NumberFormatException e)
        {
            throw new ServiceException("范围引用ID格式不正确");
        }
    }
}
