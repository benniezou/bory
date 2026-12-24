
package com.bory.weaver.pojo.crm.params.clue;

import com.bory.weaver.pojo.crm.params.CrmManager;

import java.io.Serializable;

public class CrmClueEntityVo
implements Serializable {
    private CrmManager manager;
    private String name;
    private String clueStatus;
    private ClueSource clueSource;
    private String clueContact;
    private CrmClueIndustry clueIndustry;
    private CrmClueRegion clueRegion;
    private String clueTelephone;
    private String cluePhoneNumber;
    private Integer clueSex;
    private String clueEmail;
    private String clueAddress;
    private ClueFollowStatus clueFollowStatus;
    private String clueProcessResult;
    private String clueDescription;
    private CluePool cluePool;
    private String id;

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

    public String getClueStatus() {
        return this.clueStatus;
    }

    public void setClueStatus(String clueStatus) {
        this.clueStatus = clueStatus;
    }

    public ClueSource getClueSource() {
        return this.clueSource;
    }

    public void setClueSource(ClueSource clueSource) {
        this.clueSource = clueSource;
    }

    public String getClueContact() {
        return this.clueContact;
    }

    public void setClueContact(String clueContact) {
        this.clueContact = clueContact;
    }

    public CrmClueIndustry getClueIndustry() {
        return this.clueIndustry;
    }

    public void setClueIndustry(CrmClueIndustry clueIndustry) {
        this.clueIndustry = clueIndustry;
    }

    public CrmClueRegion getClueRegion() {
        return this.clueRegion;
    }

    public void setClueRegion(CrmClueRegion clueRegion) {
        this.clueRegion = clueRegion;
    }

    public String getClueTelephone() {
        return this.clueTelephone;
    }

    public void setClueTelephone(String clueTelephone) {
        this.clueTelephone = clueTelephone;
    }

    public String getCluePhoneNumber() {
        return this.cluePhoneNumber;
    }

    public void setCluePhoneNumber(String cluePhoneNumber) {
        this.cluePhoneNumber = cluePhoneNumber;
    }

    public Integer getClueSex() {
        return this.clueSex;
    }

    public void setClueSex(Integer clueSex) {
        this.clueSex = clueSex;
    }

    public String getClueEmail() {
        return this.clueEmail;
    }

    public void setClueEmail(String clueEmail) {
        this.clueEmail = clueEmail;
    }

    public String getClueAddress() {
        return this.clueAddress;
    }

    public void setClueAddress(String clueAddress) {
        this.clueAddress = clueAddress;
    }

    public ClueFollowStatus getClueFollowStatus() {
        return this.clueFollowStatus;
    }

    public void setClueFollowStatus(ClueFollowStatus clueFollowStatus) {
        this.clueFollowStatus = clueFollowStatus;
    }

    public String getClueProcessResult() {
        return this.clueProcessResult;
    }

    public void setClueProcessResult(String clueProcessResult) {
        this.clueProcessResult = clueProcessResult;
    }

    public String getClueDescription() {
        return this.clueDescription;
    }

    public void setClueDescription(String clueDescription) {
        this.clueDescription = clueDescription;
    }

    public CluePool getCluePool() {
        return this.cluePool;
    }

    public void setCluePool(CluePool cluePool) {
        this.cluePool = cluePool;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }
}

