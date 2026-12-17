package com.bory.gad.affair.mail.vo;

import java.util.ArrayList;
import java.util.List;

/** 邮件快递登记详情视图（含交接记录）。 */
public class MailDetailVO extends MailRegisterVO {

    private List<MailHandoverVO> handovers = new ArrayList<>();

    public List<MailHandoverVO> getHandovers() { return handovers; }
    public void setHandovers(List<MailHandoverVO> handovers) { this.handovers = handovers; }
}
