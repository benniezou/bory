package com.bory.gad.visitor.dto;

/** 身份核验匹配请求（按证件类型 + 证件号匹配已有档案）。 */
public class VisitorVerificationMatchRequest {


    private String docType;

    private String docNo;

    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }
    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }
}
