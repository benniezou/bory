package com.bory.fms.ap.domain.dto;

import java.util.ArrayList;
import java.util.List;
import com.bory.fms.ap.domain.ApPayment;
import com.bory.fms.ap.domain.ApWriteoff;

public class ApPaymentDetail
{
    private ApPayment payment;

    private List<ApWriteoff> writeoffs = new ArrayList<>();

    public ApPayment getPayment()
    {
        return payment;
    }

    public void setPayment(ApPayment payment)
    {
        this.payment = payment;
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
