
package com.bory.weaver.pojo.crm.params.capital;

import com.bory.weaver.pojo.crm.params.CrmManager;

import java.io.Serializable;

public class CrmCapitalEntityVo
implements Serializable {
    private CrmManager manager;
    private String name;
    private String capitalStatus;
    private CapitalCustomer capitalCustomer;
    private CapitalUnit capitalUnit;
    private String capitalDescription;
    private String id;
    private CapitalAccount capitalAccount;
    private String accountAmount;
    private String accountOperTime;
    private AccountRecMethod accountRecMethod;
    private String accountDescription;
    private String accountExchangeRate;
    private CapitalUnit accountDefaultUnit;
    private Capital capital;

    public Capital getCapital() {
        return this.capital;
    }

    public void setCapital(Capital capital) {
        this.capital = capital;
    }

    public CapitalAccount getCapitalAccount() {
        return this.capitalAccount;
    }

    public void setCapitalAccount(CapitalAccount capitalAccount) {
        this.capitalAccount = capitalAccount;
    }

    public String getAccountAmount() {
        return this.accountAmount;
    }

    public void setAccountAmount(String accountAmount) {
        this.accountAmount = accountAmount;
    }

    public String getAccountOperTime() {
        return this.accountOperTime;
    }

    public void setAccountOperTime(String accountOperTime) {
        this.accountOperTime = accountOperTime;
    }

    public AccountRecMethod getAccountRecMethod() {
        return this.accountRecMethod;
    }

    public void setAccountRecMethod(AccountRecMethod accountRecMethod) {
        this.accountRecMethod = accountRecMethod;
    }

    public String getAccountDescription() {
        return this.accountDescription;
    }

    public void setAccountDescription(String accountDescription) {
        this.accountDescription = accountDescription;
    }

    public String getAccountExchangeRate() {
        return this.accountExchangeRate;
    }

    public void setAccountExchangeRate(String accountExchangeRate) {
        this.accountExchangeRate = accountExchangeRate;
    }

    public CapitalUnit getAccountDefaultUnit() {
        return this.accountDefaultUnit;
    }

    public void setAccountDefaultUnit(CapitalUnit accountDefaultUnit) {
        this.accountDefaultUnit = accountDefaultUnit;
    }

    public CrmManager getManager() {
        return this.manager;
    }

    public void setManager(CrmManager manager) {
        this.manager = manager;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCapitalStatus() {
        return this.capitalStatus;
    }

    public void setCapitalStatus(String capitalStatus) {
        this.capitalStatus = capitalStatus;
    }

    public CapitalCustomer getCapitalCustomer() {
        return this.capitalCustomer;
    }

    public void setCapitalCustomer(CapitalCustomer capitalCustomer) {
        this.capitalCustomer = capitalCustomer;
    }

    public CapitalUnit getCapitalUnit() {
        return this.capitalUnit;
    }

    public void setCapitalUnit(CapitalUnit capitalUnit) {
        this.capitalUnit = capitalUnit;
    }

    public String getCapitalDescription() {
        return this.capitalDescription;
    }

    public void setCapitalDescription(String capitalDescription) {
        this.capitalDescription = capitalDescription;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

