package com.bory.gad.base.sequence.dto;

/** 生成下一业务编码请求。 */
public class CodeSequenceNextRequest {

    private String sequenceKey;

    private String sequenceScope;

    public String getSequenceKey() { return sequenceKey; }
    public void setSequenceKey(String sequenceKey) { this.sequenceKey = sequenceKey; }
    public String getSequenceScope() { return sequenceScope; }
    public void setSequenceScope(String sequenceScope) { this.sequenceScope = sequenceScope; }
}
