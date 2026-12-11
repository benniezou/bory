package com.bory.fms.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmArReceipt;
import com.bory.fms.domain.FmArWriteoff;

public class ArReceiptDetail
{
    private FmArReceipt receipt;

    private List<FmArWriteoff> writeoffs = new ArrayList<>();

    public FmArReceipt getReceipt()
    {
        return receipt;
    }

    public void setReceipt(FmArReceipt receipt)
    {
        this.receipt = receipt;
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
