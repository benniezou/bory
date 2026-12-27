package com.bory.common.port;

/**
 * 项目关联变更留痕端口（project_id 下沉方案 A，bus_project_link_change 唯一写入出口）。
 * <p>
 * 消费方（MES/QMS/EAM 关联变更服务）定义形状、提供方（bory-plm）适配实现：
 * 三域只依赖本端口，不直连留痕表 Mapper（P0-2 教训）。留痕表只追加不修改，
 * 本端口不提供任何 update/delete 通道；change_time 由实现方按服务端时间落列。
 * 参照物为 production_order_state_log 的纪律：日志列按业务口径落列，
 * 不复用 create_by/update_by 语义。
 * </p>
 *
 * @author bory
 * @date 2026-12-28
 */
public interface ProjectLinkChangeRecorder
{
    /** 业务域：MES 生产工单 */
    String BIZ_MES_ORDER = "MES_ORDER";

    /** 业务域：QMS 检验任务 */
    String BIZ_QMS_TASK = "QMS_TASK";

    /** 业务域：EAM 设备维修 */
    String BIZ_EAM_REPAIR = "EAM_REPAIR";

    /** 变更类型：NULL→项目 */
    String CHANGE_BIND = "BIND";

    /** 变更类型：项目A→项目B */
    String CHANGE_REBIND = "REBIND";

    /** 变更类型：项目→NULL */
    String CHANGE_UNBIND = "UNBIND";

    /** 来源：人工显式操作 */
    String SOURCE_MANUAL = "MANUAL";

    /** 来源：系统受控路径（MRP 下推继承、父单 REBIND 子树级联） */
    String SOURCE_SYSTEM = "SYSTEM";

    /**
     * 追加一条关联变更留痕（与业务 CAS 更新同事务，主流程回滚则留痕一并回滚）。
     *
     * @param change 留痕命令，changeType/bizType/bizId/changeReason 必填，由实现方校验
     */
    void record(LinkChange change);

    /**
     * 留痕命令（字段与 bus_project_link_change 列一一对应，change_time 除外）。
     */
    final class LinkChange
    {
        private final String bizType;
        private final Long bizId;
        private final String bizNo;
        private final Long oldProjectId;
        private final Long newProjectId;
        private final String changeType;
        private final String changeReason;
        private final Long operatorId;
        private final String operatorName;
        private final String source;
        private final String approvalNo;
        private final String extPayload;

        public LinkChange(String bizType, Long bizId, String bizNo, Long oldProjectId, Long newProjectId,
                String changeType, String changeReason, Long operatorId, String operatorName,
                String source, String approvalNo, String extPayload)
        {
            this.bizType = bizType;
            this.bizId = bizId;
            this.bizNo = bizNo;
            this.oldProjectId = oldProjectId;
            this.newProjectId = newProjectId;
            this.changeType = changeType;
            this.changeReason = changeReason;
            this.operatorId = operatorId;
            this.operatorName = operatorName;
            this.source = source;
            this.approvalNo = approvalNo;
            this.extPayload = extPayload;
        }

        public String getBizType()
        {
            return bizType;
        }

        public Long getBizId()
        {
            return bizId;
        }

        public String getBizNo()
        {
            return bizNo;
        }

        public Long getOldProjectId()
        {
            return oldProjectId;
        }

        public Long getNewProjectId()
        {
            return newProjectId;
        }

        public String getChangeType()
        {
            return changeType;
        }

        public String getChangeReason()
        {
            return changeReason;
        }

        public Long getOperatorId()
        {
            return operatorId;
        }

        public String getOperatorName()
        {
            return operatorName;
        }

        public String getSource()
        {
            return source;
        }

        public String getApprovalNo()
        {
            return approvalNo;
        }

        public String getExtPayload()
        {
            return extPayload;
        }
    }
}
