package com.bory.gad.vendor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务商写操作幂等记录。
 *
 * <p><b>为什么需要一张独立的表</b>：仓库里没有统一幂等基础设施，也没有 Outbox。
 * 幂等键如果只放在 history 里，既没有唯一约束（重复提交只会多写一条历史，不会报错），
 * 也无法在创建前判断「这次重试是不是同一次操作」。
 *
 * <p>用法是「先插幂等记录、再执行业务、同事务提交」：
 * <ul>
 *   <li>首次请求：插入成功 → 执行业务 → 提交；业务失败则一起回滚，幂等记录消失，允许重试；</li>
 *   <li>同键并发：第二个事务在唯一键上阻塞，第一个提交后它拿 1062 → 读已有记录：
 *       指纹相同返回原结果，指纹不同报冲突；</li>
 *   <li>同键不同内容：唯一键挡住，指纹比对失败 → 拒绝。</li>
 * </ul>
 *
 * <p>本表的行与业务数据同生同灭，不做逻辑删除：留着它没有意义，反而会永久占住幂等键。
 */
@TableName("gad_service_provider_idempotency")
public class VendorIdempotency implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务类型：GAD_SERVICE_PROVIDER_CREATE / GAD_SERVICE_PROVIDER_UPDATE。 */
    @TableField("business_type")
    private String businessType;

    @TableField("idempotency_key")
    private String idempotencyKey;

    /** 请求指纹（SHA-256 十六进制），用于识别「同键不同内容」。 */
    @TableField("request_fingerprint")
    private String requestFingerprint;

    /** 上次成功执行产生的业务主键（档案 ID）。 */
    @TableField("result_id")
    private Long resultId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public VendorIdempotency() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBusinessType() {
        return businessType;
    }

    public void setBusinessType(String businessType) {
        this.businessType = businessType;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public String getRequestFingerprint() {
        return requestFingerprint;
    }

    public void setRequestFingerprint(String requestFingerprint) {
        this.requestFingerprint = requestFingerprint;
    }

    public Long getResultId() {
        return resultId;
    }

    public void setResultId(Long resultId) {
        this.resultId = resultId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
