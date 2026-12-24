package com.bory.fms.ar.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.ar.domain.ArInvoice;
import com.bory.fms.ar.domain.ArInvoiceLine;
import com.bory.fms.ar.domain.ArWriteoff;

public class ArInvoiceDetail
{
    private ArInvoice invoice;

    private List<ArInvoiceLine> lines = new ArrayList<>();

    private List<ArWriteoff> writeoffs = new ArrayList<>();

    public ArInvoice getInvoice()
    {
        return invoice;
    }

    public void setInvoice(ArInvoice invoice)
    {
        this.invoice = invoice;
    }

    public List<ArInvoiceLine> getLines()
    {
        return lines;
    }

    public void setLines(List<ArInvoiceLine> lines)
    {
        this.lines = lines;
    }

    public List<ArWriteoff> getWriteoffs()
    {
        return writeoffs;
    }

    public void setWriteoffs(List<ArWriteoff> writeoffs)
    {
        this.writeoffs = writeoffs;
    }
}
