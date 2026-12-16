package com.bory.web.controller.fms.gl;

import java.time.LocalDate;
import com.bory.common.core.controller.BaseController;
import com.bory.common.core.page.TableDataInfo;
import com.bory.fms.gl.service.ILedgerService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 明细账 */
@RestController
@RequestMapping("/fms/gl/ledger")
public class LedgerController extends BaseController
{
    private final ILedgerService ledgerService;

    public LedgerController(ILedgerService ledgerService)
    {
        this.ledgerService = ledgerService;
    }

    @PreAuthorize("@ss.hasPermi('fms:ledger:list')")
    @GetMapping("/list")
    public TableDataInfo list(@RequestParam(required = false) Long periodId,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String currencyCode,
            @RequestParam(required = false) String voucherNo,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate beginDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate)
    {
        return getDataTable(ledgerService.selectPage(startPage(), periodId, subjectId, currencyCode,
                voucherNo, beginDate, endDate));
    }
}
