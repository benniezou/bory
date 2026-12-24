package com.bory.fms.gl.domain.dto;

import java.util.List;
import com.bory.fms.gl.domain.GlVoucher;
import com.bory.fms.gl.domain.GlVoucherLine;
import com.bory.fms.gl.domain.GlVoucherSource;

public class VoucherDetail
{
    private GlVoucher voucher;

    private List<GlVoucherLine> lines;

    private List<GlVoucherSource> sources;

    public GlVoucher getVoucher()
    {
        return voucher;
    }

    public void setVoucher(GlVoucher voucher)
    {
        this.voucher = voucher;
    }

    public List<GlVoucherLine> getLines()
    {
        return lines;
    }

    public void setLines(List<GlVoucherLine> lines)
    {
        this.lines = lines;
    }

    public List<GlVoucherSource> getSources()
    {
        return sources;
    }

    public void setSources(List<GlVoucherSource> sources)
    {
        this.sources = sources;
    }
}
