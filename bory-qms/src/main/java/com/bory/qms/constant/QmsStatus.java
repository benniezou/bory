package com.bory.qms.constant;

/**
 * QMS 业务状态常量（与 qm_* 表列注释、qms_* 字典值一一对应）
 *
 * @author bory
 * @date 2026-12-09
 */
public final class QmsStatus
{
    private QmsStatus()
    {
    }

    /** 检验类型 */
    public static final class Inspection
    {
        public static final String IQC = "IQC";
        public static final String FAI = "FAI";
        public static final String IPQC = "IPQC";
        public static final String OPQC = "OPQC";
        public static final String FQC = "FQC";
        public static final String OQC = "OQC";

        private Inspection()
        {
        }
    }

    /** 任务状态 */
    public static final class TaskStatus
    {
        public static final String PENDING = "PENDING";
        public static final String ASSIGNED = "ASSIGNED";
        public static final String IN_PROGRESS = "IN_PROGRESS";
        public static final String COMPLETED = "COMPLETED";
        public static final String CANCELLED = "CANCELLED";

        private TaskStatus()
        {
        }
    }

    /** 执行单状态 */
    public static final class OrderStatus
    {
        public static final String IN_PROGRESS = "IN_PROGRESS";
        public static final String SUBMITTED = "SUBMITTED";
        public static final String CONFIRMED = "CONFIRMED";
        public static final String CANCELLED = "CANCELLED";

        private OrderStatus()
        {
        }
    }

    /** 总判定 */
    public static final class Result
    {
        public static final String PENDING = "PENDING";
        public static final String PASS = "PASS";
        public static final String FAIL = "FAIL";
        public static final String CONCESSION = "CONCESSION";

        private Result()
        {
        }
    }

    /** 单项判定 */
    public static final class Judgement
    {
        public static final String PASS = "PASS";
        public static final String FAIL = "FAIL";
        public static final String NA = "NA";
        public static final String PENDING = "PENDING";

        private Judgement()
        {
        }
    }

    /** 判定方式 */
    public static final class JudgementType
    {
        public static final String RANGE = "RANGE";
        public static final String EXACT = "EXACT";
        public static final String OPTIONS = "OPTIONS";
        public static final String TEXT = "TEXT";
        public static final String BOOLEAN = "BOOLEAN";
        public static final String MANUAL = "MANUAL";

        private JudgementType()
        {
        }
    }

    /** 方案状态（检验方案/抽样方案共用） */
    public static final class PlanStatus
    {
        public static final String DRAFT = "DRAFT";
        public static final String PUBLISHED = "PUBLISHED";
        public static final String OBSOLETE = "OBSOLETE";

        private PlanStatus()
        {
        }
    }

    /** 抽样模式 */
    public static final class SamplingMode
    {
        public static final String FULL = "FULL";
        public static final String FIXED = "FIXED";
        public static final String PERCENT = "PERCENT";

        private SamplingMode()
        {
        }
    }

    /** 不合格单状态 */
    public static final class NcrStatus
    {
        public static final String OPEN = "OPEN";
        public static final String REVIEWING = "REVIEWING";
        public static final String PROCESSING = "PROCESSING";
        public static final String VERIFYING = "VERIFYING";
        public static final String CLOSED = "CLOSED";
        public static final String CANCELLED = "CANCELLED";

        private NcrStatus()
        {
        }
    }

    /** 处置决定状态 */
    public static final class DispositionStatus
    {
        public static final String PENDING = "PENDING";
        public static final String APPROVED = "APPROVED";
        public static final String REJECTED = "REJECTED";
        public static final String EXECUTING = "EXECUTING";
        public static final String COMPLETED = "COMPLETED";
        public static final String CANCELLED = "CANCELLED";

        private DispositionStatus()
        {
        }
    }

    /** 处置执行状态 */
    public static final class ActionStatus
    {
        public static final String PENDING = "PENDING";
        public static final String IN_PROGRESS = "IN_PROGRESS";
        public static final String WAIT_VERIFY = "WAIT_VERIFY";
        public static final String COMPLETED = "COMPLETED";
        public static final String FAILED = "FAILED";
        public static final String CANCELLED = "CANCELLED";

        private ActionStatus()
        {
        }
    }

    /** 质量冻结状态 */
    public static final class HoldStatus
    {
        public static final String HELD = "HELD";
        public static final String PARTIAL_RELEASE = "PARTIAL_RELEASE";
        public static final String RELEASED = "RELEASED";
        public static final String CANCELLED = "CANCELLED";

        private HoldStatus()
        {
        }
    }

    /** 冻结事件类型 */
    public static final class HoldEventType
    {
        public static final String HOLD = "HOLD";
        public static final String RELEASE = "RELEASE";
        public static final String ADJUST = "ADJUST";
        public static final String CANCEL = "CANCEL";

        private HoldEventType()
        {
        }
    }

    /** CAPA状态 */
    public static final class CapaStatus
    {
        public static final String OPEN = "OPEN";
        public static final String ANALYZING = "ANALYZING";
        public static final String ACTION = "ACTION";
        public static final String VERIFYING = "VERIFYING";
        public static final String CLOSED = "CLOSED";
        public static final String CANCELLED = "CANCELLED";

        private CapaStatus()
        {
        }
    }

    /** CAPA措施状态 */
    public static final class CapaActionStatus
    {
        public static final String PENDING = "PENDING";
        public static final String IN_PROGRESS = "IN_PROGRESS";
        public static final String COMPLETED = "COMPLETED";
        public static final String OVERDUE = "OVERDUE";
        public static final String CANCELLED = "CANCELLED";

        private CapaActionStatus()
        {
        }
    }

    /** CAPA验证结果 */
    public static final class VerifyResult
    {
        public static final String PASS = "PASS";
        public static final String FAIL = "FAIL";
        public static final String PENDING = "PENDING";

        private VerifyResult()
        {
        }
    }

    /** 巡检排程状态 */
    public static final class PatrolStatus
    {
        public static final String PENDING = "PENDING";
        public static final String GENERATED = "GENERATED";
        public static final String COMPLETED = "COMPLETED";
        public static final String SKIPPED = "SKIPPED";
        public static final String OVERDUE = "OVERDUE";

        private PatrolStatus()
        {
        }
    }

    /** 任务来源 */
    public static final class SourceType
    {
        public static final String PO_RECEIPT = "PO_RECEIPT";
        public static final String MO = "MO";
        public static final String MO_OPERATION = "MO_OPERATION";
        public static final String SHIPMENT = "SHIPMENT";
        public static final String MANUAL = "MANUAL";
        public static final String PATROL = "PATROL";

        private SourceType()
        {
        }
    }

    /** 状态审计业务类型 */
    public static final class BusinessType
    {
        public static final String TASK = "TASK";
        public static final String INSPECTION_ORDER = "INSPECTION_ORDER";
        public static final String NCR = "NCR";
        public static final String HOLD = "HOLD";
        public static final String CAPA = "CAPA";
        public static final String PATROL_SCHEDULE = "PATROL_SCHEDULE";

        private BusinessType()
        {
        }
    }

    /** 发件箱事件类型 */
    public static final class EventType
    {
        public static final String QUALITY_HOLD = "QUALITY_HOLD";
        public static final String QUALITY_RELEASE = "QUALITY_RELEASE";
        public static final String INSPECTION_RESULT = "INSPECTION_RESULT";
        public static final String NCR_CLOSED = "NCR_CLOSED";

        private EventType()
        {
        }
    }

    /** 编号规则 */
    public static final class CodeRule
    {
        public static final String ORDER = "QMS_ORDER";
        public static final String NCR = "QMS_NCR";
        public static final String HOLD = "QMS_HOLD";
        public static final String CAPA = "QMS_CAPA";
        public static final String DISPOSITION_ACTION = "QMS_DISPOSITION_ACTION";
        public static final String VERIFY = "QMS_VERIFY";
        public static final String ITEM = "QMS_ITEM";
        public static final String PLAN = "QMS_PLAN";
        public static final String PATROL = "QMS_PATROL";

        private CodeRule()
        {
        }

        /** 检验任务按类型取号：QMS_TASK_IQC ... */
        public static String taskRule(String inspectionType)
        {
            return "QMS_TASK_" + inspectionType;
        }
    }
}
