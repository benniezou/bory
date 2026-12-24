package com.bory.fms.ar.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.ar.domain.ArReceipt;
import com.bory.fms.ar.domain.ArWriteoff;

public class ArReceiptDetail
{
    private ArReceipt receipt;

    private List<ArWriteoff> writeoffs = new ArrayList<>();

    public ArReceipt getReceipt()
    {
        return receipt;
    }

    public void setReceipt(ArReceipt receipt)
    {
        this.receipt = receipt;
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
