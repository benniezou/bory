package com.bory.fms.domain.dto;

import java.util.List;
import com.bory.fms.domain.FmGlVoucher;
import com.bory.fms.domain.FmGlVoucherLine;

public class VoucherDetail
{
    private FmGlVoucher voucher;

    private List<FmGlVoucherLine> lines;

    public FmGlVoucher getVoucher()
    {
        return voucher;
    }

    public void setVoucher(FmGlVoucher voucher)
    {
        this.voucher = voucher;
    }

    public List<FmGlVoucherLine> getLines()
    {
        return lines;
    }

    public void setLines(List<FmGlVoucherLine> lines)
    {
        this.lines = lines;
    }
}
