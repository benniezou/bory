package com.bory.fms.ap.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.ap.domain.ApInvoice;
import com.bory.fms.ap.domain.ApInvoiceLine;
import com.bory.fms.ap.domain.ApWriteoff;

public class ApInvoiceDetail
{
    private ApInvoice invoice;

    private List<ApInvoiceLine> lines = new ArrayList<>();

    private List<ApWriteoff> writeoffs = new ArrayList<>();

    public ApInvoice getInvoice()
    {
        return invoice;
    }

    public void setInvoice(ApInvoice invoice)
    {
        this.invoice = invoice;
    }

    public List<ApInvoiceLine> getLines()
    {
        return lines;
    }

    public void setLines(List<ApInvoiceLine> lines)
    {
        this.lines = lines;
    }

    public List<ApWriteoff> getWriteoffs()
    {
        return writeoffs;
    }

    public void setWriteoffs(List<ApWriteoff> writeoffs)
    {
        this.writeoffs = writeoffs;
    }
}
