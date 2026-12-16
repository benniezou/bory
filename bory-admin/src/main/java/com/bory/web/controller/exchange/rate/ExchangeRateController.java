package com.bory.web.controller.exchange.rate;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.utils.StringUtils;
import com.bory.exchange.domain.dto.ExchangeRateConvertRequest;
import com.bory.exchange.domain.dto.ExchangeRateQuery;
import com.bory.exchange.service.IExchangeRateService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 汇率档案与人民币换算Controller。
 * <p>
 * 汇率档案为只读历史（追加式存档，V1.0 不开放手工修改）；
 * 换算接口是全 ERP 的统一入口，其他单据保存时的本位币金额都走这里。
 * </p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/md/exchange-rate")
public class ExchangeRateController extends BaseController
{
    @Autowired
    private IExchangeRateService exchangeRateService;

    /**
     * 汇率档案分页（币种/类型/数据源/日期区间过滤）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:list')")
    @GetMapping("/list")
    public TableDataInfo list(ExchangeRateQuery query)
    {
        return getDataTable(exchangeRateService.selectRatePage(startPage(), query));
    }

    /**
     * 各币种最新存量汇率（is_latest=1，按币种排序号排序）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:list')")
    @GetMapping("/latest")
    public AjaxResult latest(@RequestParam(required = false) String rateType,
                             @RequestParam(required = false) String providerCode)
    {
        return success(exchangeRateService.selectLatestList(rateType, providerCode));
    }

    /**
     * 单币种历史汇率（按生效日期倒序）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:query')")
    @GetMapping("/history")
    public AjaxResult history(@RequestParam String currencyCode,
                              @RequestParam(required = false) String rateType,
                              @RequestParam(required = false) String providerCode,
                              @RequestParam(required = false)
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
                              @RequestParam(required = false)
                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate)
    {
        return success(exchangeRateService.getHistory(currencyCode, rateType, providerCode, startDate, endDate));
    }

    /**
     * 取指定业务日期的汇率（1 外币 = N 人民币），供单据页面展示
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:query')")
    @GetMapping("/rate")
    public AjaxResult rate(@RequestParam String currencyCode,
                           @RequestParam(required = false) String baseCurrencyCode,
                           @RequestParam(required = false) String rateType,
                           @RequestParam(required = false)
                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveDate,
                           @RequestParam(required = false) String providerCode)
    {
        LocalDate date = effectiveDate == null ? LocalDate.now() : effectiveDate;
        BigDecimal rate = exchangeRateService.getRate(currencyCode, baseCurrencyCode, rateType, date, providerCode);
        AjaxResult result = success();
        result.put("currencyCode", currencyCode);
        result.put("effectiveDate", date.toString());
        result.put("exchangeRate", rate);
        return result;
    }

    /**
     * 外币金额换算为人民币
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:convert')")
    @PostMapping("/convert")
    public AjaxResult convert(@Valid @RequestBody ExchangeRateConvertRequest request)
    {
        return success(exchangeRateService.convertToCny(request));
    }

    /**
     * 人民币金额换算为指定外币（按该币种金额小数位舍入）
     */
    @PreAuthorize("@ss.hasPermi('md:exchangeRate:convert')")
    @PostMapping("/convert-from-cny")
    public AjaxResult convertFromCny(@RequestParam String currencyCode,
                                     @RequestParam BigDecimal amount,
                                     @RequestParam(required = false) String rateType,
                                     @RequestParam(required = false)
                                     @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveDate)
    {
        if (StringUtils.isEmpty(currencyCode))
        {
            return error("币种不能为空");
        }
        LocalDate date = effectiveDate == null ? LocalDate.now() : effectiveDate;
        AjaxResult result = success();
        result.put("currencyCode", currencyCode);
        result.put("amount", amount);
        result.put("convertedAmount", exchangeRateService.convertFromCny(currencyCode, amount, date, rateType));
        return result;
    }
}
