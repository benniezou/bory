package com.bory.dataproc.outbound.auth;

/**
 * 凭据解析端口：任务行只存 {@code credential_key}，真凭据在发送瞬间由这里取。
 *
 * <p>本模块<b>不</b>内置实现：密钥来源是 Vault/KMS 还是 sys_config 属于部署决策，
 * 写死任何一种都会把密钥带进任务表与日志。没有实现 bean 时，需要凭据的策略
 * 一律 fail-closed（抛 {@link IllegalStateException}），而不是裸发请求。
 *
 * @author bory
 */
public interface CredentialResolver
{
    /**
     * @param tenantId      租户
     * @param credentialKey 凭据引用键
     * @return 凭据明文；不存在时返回 null（调用方按 fail-closed 处理）
     */
    String resolve(String tenantId, String credentialKey);
}
