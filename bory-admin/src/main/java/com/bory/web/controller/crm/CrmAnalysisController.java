package com.bory.web.controller.crm;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.page.TableDataInfo;
import com.bory.crm.analysis.dto.CrmAnalysisDtos;
import com.bory.crm.analysis.service.ICrmAnalysisService;

/**
 * CRM-09 经营分析（只读统计查询）。
 */
@RestController
@RequestMapping("/crm/analysis")
public class CrmAnalysisController extends BaseController
{
    private final ICrmAnalysisService analysisService;

    public CrmAnalysisController(ICrmAnalysisService analysisService)
    {
        this.analysisService = analysisService;
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/overview")
    public AjaxResult overview(CrmAnalysisDtos.AnalysisQuery query)
    {
        return success(analysisService.overview(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/customer")
    public TableDataInfo customer(CrmAnalysisDtos.CustomerQuery query)
    {
        return getDataTable(analysisService.customerPage(startPage(), query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/sales")
    public AjaxResult sales(CrmAnalysisDtos.SalesQuery query)
    {
        return success(analysisService.sales(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/contract")
    public AjaxResult contract(CrmAnalysisDtos.ContractQuery query)
    {
        return success(analysisService.contract(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/receivable")
    public AjaxResult receivable(CrmAnalysisDtos.ReceivableQuery query)
    {
        return success(analysisService.receivable(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/invoice")
    public AjaxResult invoice(CrmAnalysisDtos.InvoiceQuery query)
    {
        return success(analysisService.invoice(query));
    }

    @PreAuthorize("@ss.hasPermi('crm:analysis:view')")
    @GetMapping("/service")
    public AjaxResult service(CrmAnalysisDtos.ServiceQuery query)
    {
        return success(analysisService.service(query));
    }
}
