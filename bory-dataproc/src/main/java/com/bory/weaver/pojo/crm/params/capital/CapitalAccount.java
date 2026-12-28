
package com.bory.weaver.pojo.crm.params.capital;

import java.io.Serializable;

public class CapitalAccount
implements Serializable {
    private String name;
    private String balance;

    public String getBalance() {
        return this.balance;
    }

    public void setBalance(String balance) {
        this.balance = balance;
    }

    public CapitalAccount() {
    }

    public CapitalAccount(String name) {
        this.name = name;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }
}

