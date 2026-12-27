package com.bory.dataproc.outbound.auth;

/**
 * 凭据解析端口：任务行只存 {@code credential_key}，真凭据在发送瞬间由这里取。
 *
 * <p>本模块提供基于 Spring {@code Environment} 的默认实现
 * {@link EnvironmentCredentialResolver}（可被部署侧自定义 bean 覆盖）：密钥来源是
 * Vault/KMS 还是环境变量/配置属于部署决策，代码里不写死任何明文，也不把凭据带进
 * 任务表与日志。没有可用实现或解析不到凭据时，需要凭据的策略一律 fail-closed
 * （抛 {@link IllegalStateException}），而不是裸发请求。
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
