package com.bory.framework.idempotency;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 基于 erp_idempotency_record 的幂等状态仓储（MySQL 9.7 兼容，本地测试可用 H2）。
 *
 * <p>抢占采用「条件 UPDATE + 主键 INSERT」原子路径：已过期行直接覆盖；留存未过期但
 * FAILED 或租约过期的 IN_PROGRESS 仅允许相同 request_hash 接管；其余情况插入依赖主键唯一约束，
 * 冲突返回 false。完成态回写与释放均带令牌和有效租约条件，租约过期记录由清理任务回收为
 * FAILED / LEASE_EXPIRED。过期终态清理采用先查主键再批量 DELETE 的两步式，避免大事务锁表。</p>
 *
 * @author bory
 */
@Component
public class JdbcIdempotencyRepository implements IdempotencyRepository
{
    private static final int DEFAULT_DELETE_BATCH = 1000;

    private static final String SELECT_COLUMNS = "status, token, request_hash, biz_type, biz_id, http_status, "
            + "response_code, response_summary, response_json, locked_until, expires_at, created_by, "
            + "created_time, updated_time";

    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public JdbcIdempotencyRepository(DataSource dataSource)
    {
        this(new JdbcTemplate(dataSource));
    }

    JdbcIdempotencyRepository(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public IdempotencyRecord findActive(String stateKey, long nowMillis)
    {
        List<IdempotencyRecord> rows = jdbcTemplate.query(
                "SELECT " + SELECT_COLUMNS + " FROM erp_idempotency_record "
                        + "WHERE idem_key = ? AND expires_at > ?",
                (rs, rowNum) -> mapRecord(rs), stateKey, timestamp(nowMillis));
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public boolean tryStart(String stateKey, IdempotencyRecord record, long nowMillis)
    {
        Timestamp now = timestamp(nowMillis);
        int updated = jdbcTemplate.update(
                "UPDATE erp_idempotency_record SET status = ?, token = ?, request_hash = ?, biz_type = ?, "
                        + "biz_id = ?, http_status = NULL, response_code = NULL, response_summary = NULL, "
                        + "response_json = NULL, locked_until = ?, expires_at = ?, created_by = ?, "
                        + "created_time = ?, updated_time = ? WHERE idem_key = ? AND ("
                        + "expires_at <= ? "
                        + "OR (status = ? AND request_hash = ?) "
                        + "OR (status = ? AND locked_until <= ? AND request_hash = ?))",
                IdempotencyRecord.STATUS_IN_PROGRESS, record.token(), record.requestHash(), record.bizType(),
                record.bizId(), timestamp(record.lockedUntilEpochMs()), timestamp(record.expiresAtEpochMs()),
                record.createdBy(), timestamp(record.createdAtEpochMs()), timestamp(record.updatedAtEpochMs()),
                stateKey, now,
                IdempotencyRecord.STATUS_FAILED, record.requestHash(),
                IdempotencyRecord.STATUS_IN_PROGRESS, now, record.requestHash());
        if (updated == 1)
        {
            return true;
        }
        try
        {
            return jdbcTemplate.update(
                    "INSERT INTO erp_idempotency_record (idem_key, biz_type, biz_id, request_hash, status, "
                            + "token, http_status, response_code, response_summary, response_json, locked_until, "
                            + "expires_at, created_by, created_time, updated_time) "
                            + "VALUES (?, ?, ?, ?, ?, ?, NULL, NULL, NULL, NULL, ?, ?, ?, ?, ?)",
                    stateKey, record.bizType(), record.bizId(), record.requestHash(),
                    IdempotencyRecord.STATUS_IN_PROGRESS, record.token(),
                    timestamp(record.lockedUntilEpochMs()), timestamp(record.expiresAtEpochMs()),
                    record.createdBy(), timestamp(record.createdAtEpochMs()),
                    timestamp(record.updatedAtEpochMs())) == 1;
        }
        catch (DuplicateKeyException e)
        {
            return false;
        }
    }

    @Override
    public boolean markCompleted(String stateKey, String token, IdempotencyRecord completed, long nowMillis)
    {
        return jdbcTemplate.update(
                "UPDATE erp_idempotency_record SET status = ?, http_status = ?, response_code = ?, "
                        + "response_summary = ?, response_json = ?, locked_until = ?, expires_at = ?, "
                        + "updated_time = ? WHERE idem_key = ? AND status = ? AND token = ? "
                        + "AND expires_at > ? AND locked_until > ?",
                IdempotencyRecord.STATUS_COMPLETED, completed.httpStatus(), completed.responseCode(),
                completed.responseSummary(), completed.responseJson(), timestamp(nowMillis),
                timestamp(completed.expiresAtEpochMs()), timestamp(nowMillis), stateKey,
                IdempotencyRecord.STATUS_IN_PROGRESS, token, timestamp(nowMillis), timestamp(nowMillis)) == 1;
    }

    @Override
    public boolean releaseIfInProgress(String stateKey, String token, long nowMillis)
    {
        return jdbcTemplate.update(
                "UPDATE erp_idempotency_record SET status = ?, response_code = ?, locked_until = ?, "
                        + "updated_time = ? WHERE idem_key = ? AND status = ? AND token = ? "
                        + "AND expires_at > ? AND locked_until > ?",
                IdempotencyRecord.STATUS_FAILED, IdempotencyRecord.CODE_RELEASED, timestamp(nowMillis),
                timestamp(nowMillis), stateKey, IdempotencyRecord.STATUS_IN_PROGRESS, token,
                timestamp(nowMillis), timestamp(nowMillis)) == 1;
    }

    @Override
    public int reclaimExpiredLeases(long nowMillis)
    {
        return jdbcTemplate.update(
                "UPDATE erp_idempotency_record SET status = ?, response_code = ?, locked_until = ?, "
                        + "updated_time = ? WHERE status = ? AND locked_until <= ?",
                IdempotencyRecord.STATUS_FAILED, IdempotencyRecord.CODE_LEASE_EXPIRED, timestamp(nowMillis),
                timestamp(nowMillis), IdempotencyRecord.STATUS_IN_PROGRESS, timestamp(nowMillis));
    }

    @Override
    public int deleteExpiredTerminal(long nowMillis, int limit)
    {
        int batchLimit = limit <= 0 ? DEFAULT_DELETE_BATCH : limit;
        List<String> keys = jdbcTemplate.queryForList(
                "SELECT idem_key FROM erp_idempotency_record WHERE expires_at <= ? "
                        + "AND status IN (?, ?) ORDER BY expires_at ASC LIMIT ?",
                String.class, timestamp(nowMillis), IdempotencyRecord.STATUS_COMPLETED,
                IdempotencyRecord.STATUS_FAILED, batchLimit);
        if (keys.isEmpty())
        {
            return 0;
        }
        String placeholders = String.join(",", Collections.nCopies(keys.size(), "?"));
        List<Object> args = new ArrayList<>(keys.size() + 3);
        args.addAll(keys);
        args.add(timestamp(nowMillis));
        args.add(IdempotencyRecord.STATUS_COMPLETED);
        args.add(IdempotencyRecord.STATUS_FAILED);
        return jdbcTemplate.update(
                "DELETE FROM erp_idempotency_record WHERE idem_key IN (" + placeholders + ") "
                        + "AND expires_at <= ? AND status IN (?, ?)",
                args.toArray());
    }

    private static IdempotencyRecord mapRecord(ResultSet rs) throws SQLException
    {
        int httpStatus = rs.getInt("http_status");
        Integer nullableStatus = rs.wasNull() ? null : httpStatus;
        return new IdempotencyRecord(
                rs.getString("status"),
                rs.getString("token"),
                rs.getString("request_hash"),
                rs.getString("biz_type"),
                rs.getLong("biz_id"),
                nullableStatus,
                rs.getString("response_code"),
                rs.getString("response_summary"),
                rs.getString("response_json"),
                epochMillis(rs.getTimestamp("locked_until")),
                epochMillis(rs.getTimestamp("expires_at")),
                rs.getLong("created_by"),
                epochMillis(rs.getTimestamp("created_time")),
                epochMillis(rs.getTimestamp("updated_time")));
    }

    private static Timestamp timestamp(long epochMillis)
    {
        return new Timestamp(epochMillis);
    }

    private static long epochMillis(Timestamp timestamp)
    {
        return timestamp == null ? 0L : timestamp.getTime();
    }
}
