package com.bory.fms.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmArInvoice;
import com.bory.fms.domain.FmArInvoiceLine;
import com.bory.fms.domain.FmArWriteoff;

public class ArInvoiceDetail
{
    private FmArInvoice invoice;

    private List<FmArInvoiceLine> lines = new ArrayList<>();

    private List<FmArWriteoff> writeoffs = new ArrayList<>();

    public FmArInvoice getInvoice()
    {
        return invoice;
    }

    public void setInvoice(FmArInvoice invoice)
    {
        this.invoice = invoice;
    }

    public List<FmArInvoiceLine> getLines()
    {
        return lines;
    }

    public void setLines(List<FmArInvoiceLine> lines)
    {
        this.lines = lines;
    }

    public List<FmArWriteoff> getWriteoffs()
    {
        return writeoffs;
    }

    public void setWriteoffs(List<FmArWriteoff> writeoffs)
    {
        this.writeoffs = writeoffs;
    }
}
