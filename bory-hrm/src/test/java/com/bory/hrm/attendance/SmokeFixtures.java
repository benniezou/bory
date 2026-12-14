package com.bory.hrm.attendance;

import com.bory.hrm.attendance.domain.HrShift;

/**
 * 冒烟测试的造数工具。
 *
 * <p>所有造数都用 DRAFT 状态：DRAFT 时生成列 active_shift_code 为 NULL，
 * 而 MySQL 唯一索引允许多个 NULL，因此不会撞 uk_att_shift_active_code。
 * 若造 ACTIVE 数据，同 company 下第二个同码行会直接报 Duplicate entry——那不是缺陷。
 */
final class SmokeFixtures {

    /** 冒烟专用公司 ID，与真实数据隔离 */
    static final long SMOKE_COMPANY_ID = 990000000000000001L;

    private SmokeFixtures() {
    }

    static HrShift draftShift(String prefix) {
        HrShift shift = new HrShift();
        shift.setCompanyId(SMOKE_COMPANY_ID);
        shift.setShiftCode(unique(prefix));
        shift.setShiftName("冒烟-" + prefix);
        shift.setVersionNo(1);
        shift.setStatus("DRAFT");
        return shift;
    }

    /** 同一张表可能被多次写入，编码必须每次都不同 */
    static String unique(String prefix) {
        return prefix + "-" + System.nanoTime();
    }
}
