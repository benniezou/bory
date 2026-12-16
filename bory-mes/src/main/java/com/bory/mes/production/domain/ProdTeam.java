package com.bory.mes.production.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 班组主档，对应数据库表 prod_team（Q090 / BORY-12-0169）。
 * <p>
 * 班组是车间（site）/工作中心（work_center，Q089）之下的人员组织单元：
 * 编码 PT-YYYYMM-XXXXX 由统一编码中心 PROD_TEAM 发号（口径对齐 Q089），创建后不可改；
 * 负责人挂 sys_user（leader_user_id），leader_name 为落库快照。
 * 成员不内嵌本表，走 prod_team_member 成员历史（入组/离组时间区间），支持一人跨班组多段履历。
 * 状态 ENABLED/DISABLED 与 work_center 口径一致；停用后不可再新增成员，存量成员历史不动。
 * </p>
 *
 * @author bory
 * @date 2026-12-13
 */
@TableName("prod_team")
public class ProdTeam extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 班组编码（PT-YYYYMM-XXXXX，编码中心 PROD_TEAM 发号，创建后不可改） */
    private String teamCode;

    /** 班组名称 */
    @NotBlank(message = "班组名称不能为空")
    @Size(max = 128, message = "班组名称长度不能超过128个字符")
    private String teamName;

    /** 所属车间地点ID（site.id，可空；填了必须存在且启用） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workshopSiteId;

    /** 挂靠工作中心ID（work_center.id，可空；填了必须存在且启用，Q089 口径） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long workCenterId;

    /** 负责人用户ID（sys_user.user_id，可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leaderUserId;

    /** 负责人姓名快照（保存时按 sys_user 中文名称写入，缺省回退登录账号） */
    @Size(max = 128, message = "负责人姓名长度不能超过128个字符")
    private String leaderName;

    /** 状态：ENABLED 启用 / DISABLED 停用 */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    /** 所属车间名称（查询侧回填，非表列） */
    @TableField(exist = false)
    private String workshopSiteName;

    /** 挂靠工作中心名称（查询侧回填，非表列） */
    @TableField(exist = false)
    private String workCenterName;

    /** 在组人数（查询侧回填，非表列） */
    @TableField(exist = false)
    private Integer activeMemberCount;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTeamCode() { return teamCode; }
    public void setTeamCode(String teamCode) { this.teamCode = teamCode; }

    public String getTeamName() { return teamName; }
    public void setTeamName(String teamName) { this.teamName = teamName; }

    public Long getWorkshopSiteId() { return workshopSiteId; }
    public void setWorkshopSiteId(Long workshopSiteId) { this.workshopSiteId = workshopSiteId; }

    public Long getWorkCenterId() { return workCenterId; }
    public void setWorkCenterId(Long workCenterId) { this.workCenterId = workCenterId; }

    public Long getLeaderUserId() { return leaderUserId; }
    public void setLeaderUserId(Long leaderUserId) { this.leaderUserId = leaderUserId; }

    public String getLeaderName() { return leaderName; }
    public void setLeaderName(String leaderName) { this.leaderName = leaderName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }

    public String getWorkshopSiteName() { return workshopSiteName; }
    public void setWorkshopSiteName(String workshopSiteName) { this.workshopSiteName = workshopSiteName; }

    public String getWorkCenterName() { return workCenterName; }
    public void setWorkCenterName(String workCenterName) { this.workCenterName = workCenterName; }

    public Integer getActiveMemberCount() { return activeMemberCount; }
    public void setActiveMemberCount(Integer activeMemberCount) { this.activeMemberCount = activeMemberCount; }
}
