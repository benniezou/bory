package com.bory.pmc.service;

import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.pmc.domain.PmcChangeOrder;
import com.bory.pmc.domain.dto.PmcChangeSaveRequest;
import com.bory.pmc.domain.vo.PmcChangeApplyResultVO;
import com.bory.pmc.domain.vo.PmcChangeOrderVO;

/**
 * PMC 计划变更服务（/pmc/change）
 * <p>
 * 已审核的 MPS 行 / 已排程任务是下游承诺的输入，不允许界面直接改字段：
 * 必须提字段级变更单，走 申请（DRAFT）→ 提交（PENDING）→ 审核（APPROVED/REJECTED）→
 * 生效（写回目标对象）的闭环。为什么必须审核后再生效：改计划量/日期会牵动产能占用、
 * pegging 与对外交期承诺，需要第二人复核留痕；生效后 old/new 快照即审计证据。
 * </p>
 * <p>
 * 变更单只写目标对象本身（pmc_mps_line / pmc_schedule_task），不改需求行状态、
 * 不动库存、不下达工单；状态推进仍归各自动作接口。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public interface IPmcChangeService
{
    /**
     * 两种 biz_type 允许变更的字段白名单（含显式排除字段与原因）。
     * 前端据此渲染下拉与输入控件，绝不让用户手写列名。
     */
    List<ChangeFieldGroup> selectChangeableFields();

    /**
     * 变更单分页（单号/来源单号模糊，变更类型/来源类型/审核状态/生效状态精确），批量回填行数。
     */
    IPage<PmcChangeOrderVO> selectOrderPage(Page<PmcChangeOrder> page, PmcChangeOrder query);

    /**
     * 变更单详情（头 + 行，行按行号升序，含 old/new 值与逐行生效结果）。
     */
    PmcChangeOrderVO selectOrderById(Long id);

    /**
     * 新建变更单：PMC_CHANGE 发号，source_doc_* 与行 old 值由服务端查库回填，
     * 行字段按白名单校验并规范化，初始 DRAFT/PENDING。
     */
    PmcChangeOrderVO createOrder(PmcChangeSaveRequest request, String operator);

    /**
     * 修改变更单：仅 DRAFT；行整体替换并按 10 步进重编行号、重新快照 old 值。
     */
    void updateOrder(PmcChangeSaveRequest request, String operator);

    /**
     * 删除变更单：仅 DRAFT，头逻辑删、行物理删（审计记录不留草稿孤儿）。
     */
    void deleteOrders(Long[] ids, String operator);

    /**
     * 提交：DRAFT → PENDING，写申请人/申请时间；要求至少一行且目标对象当前状态允许变更。
     */
    void submit(Long id, String operator);

    /**
     * 审核：仅 PENDING 可审（重复审核报错）。通过 → APPROVED（effect_status 置 PENDING 待生效）；
     * 驳回 → REJECTED（记录意见，effect_status 保持 PENDING 但永不再生效）。
     */
    void audit(Long id, PmcChangeSaveRequest.AuditRequest request, String operator);

    /**
     * 生效：仅 APPROVED 可执行，已 APPLIED 报错。逐行分派写回目标对象，
     * 生效前重读当前值与 old_value 比对，不一致（有人旁路改过）该行失败。
     * 策略为「逐行留痕 + 头汇总」：已成功行不回滚，理由见实现类注释。
     */
    PmcChangeApplyResultVO apply(Long id, String operator);

    /**
     * 某个 biz_type 的字段清单（白名单 + 显式排除项），/fields 接口的返回单元。
     */
    class ChangeFieldGroup
    {
        /** 被变更对象类型：MPS_LINE/SCHEDULE_TASK */
        private String bizType;

        /** 类型中文名 */
        private String bizLabel;

        /** 允许变更的字段 */
        private List<ChangeFieldMeta> fields = new ArrayList<>();

        /** 不允许变更的字段（系统维护列，给出原因供前端提示） */
        private List<ChangeFieldMeta> excludedFields = new ArrayList<>();

        public String getBizType() { return bizType; }
        public void setBizType(String bizType) { this.bizType = bizType; }

        public String getBizLabel() { return bizLabel; }
        public void setBizLabel(String bizLabel) { this.bizLabel = bizLabel; }

        public List<ChangeFieldMeta> getFields() { return fields; }
        public void setFields(List<ChangeFieldMeta> fields) { this.fields = fields; }

        public List<ChangeFieldMeta> getExcludedFields() { return excludedFields; }
        public void setExcludedFields(List<ChangeFieldMeta> excludedFields) { this.excludedFields = excludedFields; }
    }

    /**
     * 字段元数据：名字/中文名/类型/必填/取值范围（排除项复用本形状，valueRange 写排除原因）。
     */
    class ChangeFieldMeta
    {
        /** 字段名（实体属性名） */
        private String fieldName;

        /** 中文名 */
        private String fieldLabel;

        /** 值类型：DECIMAL/DATE/INTEGER/LONG/STRING（排除项为 EXCLUDED） */
        private String valueType;

        /** 是否必填（变更行里该字段的新值是否必须提供） */
        private Boolean required;

        /** 取值范围/排除原因（给前端提示的中文说明） */
        private String valueRange;

        public String getFieldName() { return fieldName; }
        public void setFieldName(String fieldName) { this.fieldName = fieldName; }

        public String getFieldLabel() { return fieldLabel; }
        public void setFieldLabel(String fieldLabel) { this.fieldLabel = fieldLabel; }

        public String getValueType() { return valueType; }
        public void setValueType(String valueType) { this.valueType = valueType; }

        public Boolean getRequired() { return required; }
        public void setRequired(Boolean required) { this.required = required; }

        public String getValueRange() { return valueRange; }
        public void setValueRange(String valueRange) { this.valueRange = valueRange; }
    }
}
