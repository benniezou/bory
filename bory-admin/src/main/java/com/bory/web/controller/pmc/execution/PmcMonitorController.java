package com.bory.web.controller.pmc.execution;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.pmc.domain.PmcMonitorAlert;
import com.bory.pmc.domain.vo.PmcMonitorAlertVO;
import com.bory.pmc.domain.vo.PmcMonitorOverviewVO;
import com.bory.pmc.domain.vo.PmcMonitorTrendVO;
import com.bory.pmc.service.IPmcMonitorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * PMC 计划跟踪/监控 Controller。
 * <p>
 * 快照与预警扫描是「重算」类动作，权限统一挂 pmc:monitor:snapshot（菜单按钮「生成执行快照」），
 * 两个方法同时保证可被 Quartz 经 invoke_target 直接调用 service。
 * 预警的确认/关闭是写动作，单独立在 pmc:monitor:handle 按钮权限上（菜单种子 04 已配），
 * 不与只读的 pmc:monitor:query 混用——只给查询权限的人不应能消警。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
@RestController
@RequestMapping("/pmc/monitor")
public class PmcMonitorController extends BaseController
{
    @Autowired
    private IPmcMonitorService monitorService;

    /**
     * 生成当日执行快照（幂等，同日重跑整日替换），data 为写入行数
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:snapshot')")
    @Log(title = "PMC执行快照", businessType = BusinessType.INSERT)
    @PostMapping("/snapshot")
    public AjaxResult snapshot()
    {
        return AjaxResult.success("快照生成完成", monitorService.refreshDailySnapshot(getUsername()));
    }

    /**
     * 扫描并生成预警（按业务键去重），data 为写入行数（新增 + 刷新）
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:snapshot')")
    @Log(title = "PMC预警扫描", businessType = BusinessType.INSERT)
    @PostMapping("/alert-scan")
    public AjaxResult alertScan()
    {
        return AjaxResult.success("预警扫描完成", monitorService.scanAlerts(getUsername()));
    }

    /**
     * 态势总览：最新快照（全厂 + 分车间）、OPEN 预警计数、任务状态漏斗、MRP 缺料概况
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:list')")
    @GetMapping("/overview")
    public AjaxResult overview()
    {
        PmcMonitorOverviewVO vo = monitorService.overview();
        return success(vo);
    }

    /**
     * 按日趋势序列，days 默认 14、上限 90（超出按 90 截断）
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:list')")
    @GetMapping("/trend")
    public AjaxResult trend(@RequestParam(required = false) Integer days)
    {
        List<PmcMonitorTrendVO> series = monitorService.trend(days);
        return success(series);
    }

    /**
     * 预警分页（类型/严重度/状态精确过滤，bizNo/keyword 模糊）
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:list')")
    @GetMapping("/alert/list")
    public TableDataInfo alertList(@RequestParam(required = false) String alertType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String alertStatus,
            @RequestParam(required = false) String bizNo,
            @RequestParam(required = false) String keyword)
    {
        PmcMonitorAlert query = new PmcMonitorAlert();
        query.setAlertType(alertType);
        query.setSeverity(severity);
        query.setAlertStatus(alertStatus);
        query.setBizNo(bizNo);
        Page<PmcMonitorAlertVO> page = startPage();
        IPage<PmcMonitorAlertVO> result = monitorService.selectAlertPage(page, query, keyword);
        return getDataTable(result);
    }

    /**
     * 预警详情
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:query')")
    @GetMapping("/alert/{id}")
    public AjaxResult alertDetail(@PathVariable Long id)
    {
        return success(monitorService.selectAlertById(id));
    }

    /**
     * 确认预警（OPEN → ACKED）
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:handle')")
    @Log(title = "PMC预警确认", businessType = BusinessType.UPDATE)
    @PutMapping("/alert/{id}/ack")
    public AjaxResult alertAck(@PathVariable Long id)
    {
        monitorService.ackAlert(id, getUsername());
        return success();
    }

    /**
     * 关闭预警（OPEN/ACKED → CLOSED，处理说明必填）
     */
    @PreAuthorize("@ss.hasPermi('pmc:monitor:handle')")
    @Log(title = "PMC预警关闭", businessType = BusinessType.UPDATE)
    @PutMapping("/alert/{id}/close")
    public AjaxResult alertClose(@PathVariable Long id, @RequestParam(required = false) String remark)
    {
        monitorService.closeAlert(id, remark, getUsername());
        return success();
    }
}
