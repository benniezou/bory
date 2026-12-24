package com.bory.mes.production.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 班组成员历史，对应数据库表 prod_team_member（Q090 / BORY-12-0169）。
 * <p>
 * 一行一段履历：join_time 入组、leave_time 离组（空 = 当前在组）。同一员工在同一班组
 * 同一时段只允许一条在组记录（服务层守卫），跨班组/离组后可再入组形成新行，历史不覆盖。
 * emp_name/job_type 为入组时按 prod_employee 写入的快照，档案改名不回刷。
 * 员工挂 prod_employee.id（生产人员档案），不是 sys_user.user_id —— 未建档人员不能进班组。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("prod_team_member")
public class ProdTeamMember extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 班组ID（prod_team.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "班组不能为空")
    private Long teamId;

    /** 生产人员档案ID（prod_employee.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    @NotNull(message = "生产人员不能为空")
    private Long employeeId;

    /** 姓名快照（入组时按 prod_employee 写入） */
    @Size(max = 128, message = "姓名长度不能超过128个字符")
    private String empName;

    /** 工种快照（入组时按 prod_employee 写入） */
    @Size(max = 64, message = "工种长度不能超过64个字符")
    private String jobType;

    /** 入组时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime joinTime;

    /** 离组时间（空 = 当前在组） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime leaveTime;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTeamId() { return teamId; }
    public void setTeamId(Long teamId) { this.teamId = teamId; }

    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }

    public String getEmpName() { return empName; }
    public void setEmpName(String empName) { this.empName = empName; }

    public String getJobType() { return jobType; }
    public void setJobType(String jobType) { this.jobType = jobType; }

    public LocalDateTime getJoinTime() { return joinTime; }
    public void setJoinTime(LocalDateTime joinTime) { this.joinTime = joinTime; }

    public LocalDateTime getLeaveTime() { return leaveTime; }
    public void setLeaveTime(LocalDateTime leaveTime) { this.leaveTime = leaveTime; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
