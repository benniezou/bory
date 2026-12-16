package com.bory.gad.base.role.dto;

/**
 * 角色数据范围配置请求。
 *
 * <p>scopeLevel 仅支持 L0/L1/L2/L3/L4；scopeMode 仅支持 ALL/ASSIGNED/SELF（缺省 ASSIGNED）；
 * scopeConfig 为 JSON 文本，保存授权对象标识。
 */
public class RoleDataScopeRequest {

    private String domainCode;

    private String scopeLevel;

    private String scopeMode;

    private String scopeConfig;

    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getScopeLevel() { return scopeLevel; }
    public void setScopeLevel(String scopeLevel) { this.scopeLevel = scopeLevel; }
    public String getScopeMode() { return scopeMode; }
    public void setScopeMode(String scopeMode) { this.scopeMode = scopeMode; }
    public String getScopeConfig() { return scopeConfig; }
    public void setScopeConfig(String scopeConfig) { this.scopeConfig = scopeConfig; }
}
