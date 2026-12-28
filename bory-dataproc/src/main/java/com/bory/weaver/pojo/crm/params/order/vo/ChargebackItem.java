
package com.bory.weaver.pojo.crm.params.order.vo;

import com.bory.weaver.pojo.crm.params.capital.CapitalAccount;

import java.io.Serializable;

public class ChargebackItem
implements Serializable {
    private CapitalAccount capitalAccount;
    private String amount;

    public CapitalAccount getCapitalAccount() {
        return this.capitalAccount;
    }

    public void setCapitalAccount(CapitalAccount capitalAccount) {
        this.capitalAccount = capitalAccount;
    }

    public String getAmount() {
        return this.amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }
}

