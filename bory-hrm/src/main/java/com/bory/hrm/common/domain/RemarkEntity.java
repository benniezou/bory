package com.bory.hrm.common.domain;

import com.baomidou.mybatisplus.annotation.TableField;

/**
 * 带 remark 列的 HRM 实体基类。
 *
 * <p>拆出来的原因：DDL 里 remark 不是每张表都有。
 * 若把它放进 {@link AuditBaseEntity}，没有该列的表一旦继承，
 * MyBatis-Plus 就会拼出数据库不存在的列，INSERT/SELECT 直接报 Unknown column。
 *
 * <p>13 张考勤表的归类（按实测 DDL）：
 * <ul>
 *   <li>继承本类（10 张）：hr_shift、hr_shift_segment、hr_shift_rotation、
 *       hr_shift_rotation_item、hr_shift_rotation_assignment、hr_employee_schedule、
 *       hr_employee_schedule_segment、hr_attendance_calendar、
 *       hr_attendance_calendar_day、hr_attendance_shift_mapping</li>
 *   <li>直接继承 AuditBaseEntity（3 张）：hr_employee_schedule_adjustment、
 *       hr_employee_schedule_generation、hr_employee_schedule_generation_detail</li>
 * </ul>
 */
public abstract class RemarkEntity extends AuditBaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("remark")
    private String remark;

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
