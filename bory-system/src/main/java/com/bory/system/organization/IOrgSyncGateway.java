package com.bory.system.organization;

/**
 * 组织域受控同步网关（dataproc 同步组织数据的唯一写入口，D8）。
 * <p>实现由 bory-hrm 提供，复用组织域服务并维护闭包/结构版本/变更日志；不新建组织、不复活已删除组织。</p>
 *
 * @author bory
 * @date 2026-12-15
 */
public interface IOrgSyncGateway
{
    OrgSyncOutcome syncOrg(OrgSyncRow row, Long operatorId);
}
