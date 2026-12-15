package com.bory.system.organization;

/**
 * 组织域受控同步单行结果。
 */
public enum OrgSyncOutcome
{
    /** 至少有一项（名称/上级/状态）发生变化并已落库 */
    UPDATED,
    /** 目标组织已存在且与同步值一致，未产生写入 */
    UNCHANGED,
    /** 目标组织不存在或已删除：跳过，不新建、不复活 */
    SKIPPED
}
