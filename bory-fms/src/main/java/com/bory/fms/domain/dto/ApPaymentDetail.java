package com.bory.fms.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.domain.FmApPayment;
import com.bory.fms.domain.FmApWriteoff;

public class ApPaymentDetail
{
    private FmApPayment payment;

    private List<FmApWriteoff> writeoffs = new ArrayList<>();

    public FmApPayment getPayment()
    {
        return payment;
    }

    public void setPayment(FmApPayment payment)
    {
        this.payment = payment;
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
