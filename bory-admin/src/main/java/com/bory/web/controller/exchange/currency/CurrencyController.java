package com.bory.web.controller.exchange.currency;

import com.bory.common.annotation.Log;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.enums.BusinessType;
import com.bory.exchange.domain.MdCurrency;
import com.bory.exchange.service.ICurrencyService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 币种档案Controller。
 * <p>
 * 币种集合由初始化脚本落库，页面只开放启停、排序与备注维护；
 * options 接口供全 ERP 的币种下拉复用（只返回启用币种）。
 * </p>
 *
 * @author bory
 */
@RestController
@RequestMapping("/md/currency")
public class CurrencyController extends BaseController
{
    @Autowired
    private ICurrencyService currencyService;

    /**
     * 币种档案分页
     */
    @PreAuthorize("@ss.hasPermi('md:currency:list')")
    @GetMapping("/list")
    public TableDataInfo list(MdCurrency query)
    {
        return getDataTable(currencyService.selectCurrencyPage(startPage(), query));
    }

    /**
     * 启用币种下拉（全 ERP 共用，不要求列表权限）
     */
    @GetMapping("/options")
    public AjaxResult options()
    {
        return success(currencyService.selectEnabledList());
    }

    /**
     * 币种详情
     */
    @PreAuthorize("@ss.hasPermi('md:currency:query')")
    @GetMapping("/{currencyCode}")
    public AjaxResult getInfo(@PathVariable String currencyCode)
    {
        return success(currencyService.requireByCode(currencyCode));
    }

    /**
     * 修改币种（只接受 status / sortOrder / remark；本位币不允许停用）
     */
    @PreAuthorize("@ss.hasPermi('md:currency:edit')")
    @Log(title = "币种档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody MdCurrency currency)
    {
        currencyService.updateCurrency(currency);
        return success();
    }
}
