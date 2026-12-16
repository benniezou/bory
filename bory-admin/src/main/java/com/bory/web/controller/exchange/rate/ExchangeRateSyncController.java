package com.bory.web.controller.exchange.rate;

import com.bory.common.annotation.Log;
import com.bory.common.annotation.RepeatSubmit;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.service.IExchangeRateSyncService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 汇率同步记录与手工触发Controller。
 *
 * @author bory
 */
@RestController
@RequestMapping("/md/exchange-rate/sync")
public class ExchangeRateSyncController extends BaseController
{
    @Autowired
    private IExchangeRateSyncService exchangeRateSyncService;

    /**
     * 同步状态快照（是否进行中、最近批次与明细、最近成功批次）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:syncLog')")
    @GetMapping("/status")
    public AjaxResult status()
    {
        return success(exchangeRateSyncService.getStatus());
    }

    /**
     * 同步批次分页
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:syncLog')")
    @GetMapping("/list")
    public TableDataInfo list(ExchangeRateQuery query)
    {
        return getDataTable(exchangeRateSyncService.selectSyncPage(startPage(), query));
    }

    /**
     * 批次明细（每个币种的原始汇率、标准汇率与结果）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:syncLog')")
    @GetMapping("/{syncId:\\d+}")
    public AjaxResult details(@PathVariable Long syncId)
    {
        return success(exchangeRateSyncService.selectDetails(syncId));
    }

    /**
     * 立即同步（同步执行，返回完成后批次；重复点击由 @RepeatSubmit 与分布式锁双重拦截）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:sync')")
    @Log(title = "汇率同步", businessType = BusinessType.OTHER)
    @RepeatSubmit(interval = 10000, message = "汇率同步请求已提交，请勿重复点击")
    @PostMapping
    public AjaxResult sync()
    {
        return success(exchangeRateSyncService.sync("MANUAL"));
    }
}
