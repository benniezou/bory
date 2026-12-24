package com.bory.fms.constant;

import java.util.Set;

public final class FinanceConstants
{
    private FinanceConstants()
    {
    }

    /** 凭证编号规则编码 */
    public static final String NUMBER_VOUCHER = "FM_VOUCHER";

    /** 应收单据编号规则编码 */
    public static final String NUMBER_AR_INVOICE = "AR_INVOICE";
    public static final String NUMBER_AR_RECEIPT = "AR_RECEIPT";

    /** 应付单据编号规则编码 */
    public static final String NUMBER_AP_INVOICE = "AP_INVOICE";
    public static final String NUMBER_AP_PAYMENT = "AP_PAYMENT";

    /** 自动凭证来源系统标识 */
    public static final String SOURCE_SYSTEM = "FMS";

    /** 应收业务来源类型 */
    public static final String SOURCE_TYPE_AR_INVOICE = "AR_INVOICE";
    public static final String SOURCE_TYPE_AR_RECEIPT = "AR_RECEIPT";

    /** 应付业务来源类型 */
    public static final String SOURCE_TYPE_AP_INVOICE = "AP_INVOICE";
    public static final String SOURCE_TYPE_AP_PAYMENT = "AP_PAYMENT";

    /** 应收/应付核销状态 */
    public static final String WRITEOFF_ACTIVE = "ACTIVE";
    public static final String WRITEOFF_REVERSED = "REVERSED";

    /** 应付装配凭证固定科目：贷方应付账款 / 借方进项税额；销项税为应收专用，禁选 */
    public static final String SUBJECT_CODE_AP_PAYABLE = "2202";
    public static final String SUBJECT_CODE_INPUT_TAX = "2221.01.01";
    public static final String SUBJECT_CODE_OUTPUT_TAX = "2221.01.02";

    /** 应付发票行借方科目禁选集：与固定贷方/税额行重复或错向 */
    public static final Set<String> AP_EXPENSE_FORBIDDEN_SUBJECTS = Set.of(
            SUBJECT_CODE_AP_PAYABLE, SUBJECT_CODE_INPUT_TAX, SUBJECT_CODE_OUTPUT_TAX);

    /** 期末结转凭证来源类型（账结法：损益余额结转至本年利润） */
    public static final String SOURCE_TYPE_CLOSE_CARRY = "CLOSE_CARRY";

    /**
     * 自动过账链占用的业务来源类型（BORY-12-0338）：这些来源键
     * （{@code sourceSystem:sourceType:sourceNo}）只能由业务单据自身的过账写入，
     * 手工录入面占用即等于替该单据预植一张凭证。
     */
    public static final Set<String> MANAGED_SOURCE_TYPES = Set.of(
            SOURCE_TYPE_AR_INVOICE, SOURCE_TYPE_AR_RECEIPT, SOURCE_TYPE_AP_INVOICE,
            SOURCE_TYPE_AP_PAYMENT, SOURCE_TYPE_CLOSE_CARRY);

    /** 来源唯一键列宽（fm_gl_voucher_source.source_key） */
    public static final int SOURCE_KEY_MAX_LENGTH = 180;

    /** 本年利润科目编码 */
    public static final String SUBJECT_CODE_CURRENT_YEAR_PROFIT = "4103";

    public static final String CURRENCY_CNY = "CNY";

    public static final int AMOUNT_SCALE = 6;

    public static final String VOUCHER_DRAFT = "DRAFT";
    public static final String VOUCHER_REVIEWED = "REVIEWED";
    public static final String VOUCHER_POSTED = "POSTED";
    public static final String VOUCHER_REVERSED = "REVERSED";

    public static final String PERIOD_OPEN = "OPEN";
    public static final String PERIOD_CLOSING = "CLOSING";
    public static final String PERIOD_CLOSED = "CLOSED";

    public static final String CLOSE_PENDING = "PENDING";
    public static final String CLOSE_BLOCKED = "BLOCKED";
    public static final String CLOSE_READY = "READY";
    public static final String CLOSE_CLOSED = "CLOSED";

    public static final String ACTION_CLOSE = "CLOSE";
    public static final String ACTION_REOPEN = "REOPEN";

    public static final String DIRECTION_DEBIT = "DEBIT";
    public static final String DIRECTION_CREDIT = "CREDIT";

    public static final String TAX_INPUT = "INPUT";
    public static final String TAX_OUTPUT = "OUTPUT";

    public static final Set<String> TAX_CATEGORIES = Set.of(TAX_INPUT, TAX_OUTPUT);

    public static final String VOUCHER_TYPE_RECEIPT = "RECEIPT";
    public static final String VOUCHER_TYPE_PAYMENT = "PAYMENT";
    public static final String VOUCHER_TYPE_TRANSFER = "TRANSFER";
    public static final String VOUCHER_TYPE_GENERAL = "GENERAL";

    public static final Set<String> VOUCHER_TYPES = Set.of(
            VOUCHER_TYPE_RECEIPT, VOUCHER_TYPE_PAYMENT, VOUCHER_TYPE_TRANSFER, VOUCHER_TYPE_GENERAL);

    public static final Set<String> CASH_FLOW_CATEGORIES = Set.of("OPERATING", "INVESTING", "FINANCING");

    public static final Set<String> CASH_FLOW_DIRECTIONS = Set.of("INFLOW", "OUTFLOW");

    public static final String CATEGORY_ASSET = "ASSET";
    public static final String CATEGORY_LIABILITY = "LIABILITY";
    public static final String CATEGORY_EQUITY = "EQUITY";
    public static final String CATEGORY_PROFIT = "PROFIT";
    public static final String CATEGORY_COST = "COST";

    public static final Set<String> VOUCHER_STATUSES = Set.of(
            VOUCHER_DRAFT, VOUCHER_REVIEWED, VOUCHER_POSTED, VOUCHER_REVERSED);

    public static final Set<String> SUBJECT_CATEGORIES = Set.of(
            CATEGORY_ASSET, CATEGORY_LIABILITY, CATEGORY_EQUITY, CATEGORY_PROFIT, CATEGORY_COST);

    public static final Set<String> DIRECTIONS = Set.of(DIRECTION_DEBIT, DIRECTION_CREDIT);

    /** 已上线的结账检查项；COST/CASH 模块未上线，不参与门禁。 */
    public static final Set<String> AVAILABLE_CLOSE_MODULES = Set.of("VOUCHER", "AR", "AP");
}
