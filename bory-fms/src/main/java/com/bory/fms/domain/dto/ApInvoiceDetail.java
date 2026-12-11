package com.bory.fms.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmApInvoice;
import com.bory.fms.domain.FmApInvoiceLine;
import com.bory.fms.domain.FmApWriteoff;

public class ApInvoiceDetail
{
    private FmApInvoice invoice;

    private List<FmApInvoiceLine> lines = new ArrayList<>();

    private List<FmApWriteoff> writeoffs = new ArrayList<>();

    public FmApInvoice getInvoice()
    {
        return invoice;
    }

    public void setInvoice(FmApInvoice invoice)
    {
        this.invoice = invoice;
    }

    public List<FmApInvoiceLine> getLines()
    {
        return lines;
    }

    public void setLines(List<FmApInvoiceLine> lines)
    {
        this.lines = lines;
    }

    public List<FmApWriteoff> getWriteoffs()
    {
        return writeoffs;
    }

    public void setWriteoffs(List<FmApWriteoff> writeoffs)
    {
        this.writeoffs = writeoffs;
    }
}
