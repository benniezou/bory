#!/usr/bin/env bash
# =====================================================================
# BE-03.2.1.3.2 — T0 真实 BORY 平台上下文集成测试执行器
#
# 与 hrm-smoke.sh 的分工：
#   hrm-smoke.sh = T1—T7，独立冒烟工程（自建配置、原生分页拦截器、无 MetaObjectHandler）
#   本脚本       = T0，跑真正的 bory-admin（BoryApplication + bory-framework 装配面）
#
# 隔离环境（一次性，绝不触碰生产 aerps）：
#   1. 从生产实例做「只读 schema-only」导出（mysqldump --no-data，不带任何行数据）
#   2. 落到非生产实例 bory-mysql(127.0.0.1:3308) 的独立库 bory_t0
#   3. 追加冒烟侧 hr_shift 样本表（同 V0 DDL），用于与 T7 交叉验证
#   4. 专用账号 bory_t0 只授予 bory_t0.* 权限，残留的生产连接串会以权限拒绝暴露
#   5. 一次性 Redis 容器（默认 127.0.0.1:6399），不接入 6379 生产会话库
#
# 用法：bash scripts/quality-gates/t0-integration.sh
#
# 退出码：
#   0  全部通过
#   2  环境缺失：JDK / Maven / Docker / 容器 / 端口
#   3  隔离环境准备失败（导出、建库、建表）
#   4  编译失败
#   5  T0 集成测试失败
#
# 凭据纪律：DB 口令、token.secret、加解密密钥每次随机生成，只经进程环境变量传递，
# 不落文件、不进日志、不进报告。
# =====================================================================
set -u

REPO_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
EVIDENCE_ROOT="${T0_EVIDENCE_DIR:-$HOME/.bory/t0-evidence}"

# 报告必须落在 target/ 之外：本机 IntelliJ 的 JPS 后台构建会在构建中途清空
# $REPO_ROOT/target（2026-12-14 21:11:45 现场复现），mvn clean 同样会连带删除。
RUN_STAMP=$(date '+%Y%m%dT%H%M%S')
RUN_DIR="$EVIDENCE_ROOT/t0-$RUN_STAMP"
REPORT="$RUN_DIR/t0-integration-report.txt"

T0_MYSQL_CONTAINER="${T0_MYSQL_CONTAINER:-bory-mysql}"      # 非生产实例，宿主端口 3308
T0_SOURCE_MYSQL_CONTAINER="${T0_SOURCE_MYSQL_CONTAINER:-mysql}"  # 结构来源实例
T0_SOURCE_SCHEMA="${T0_SOURCE_SCHEMA:-aerps}"
T0_SCHEMA="bory_t0"
T0_DB_USER="bory_t0"
T0_REDIS_CONTAINER="${T0_REDIS_CONTAINER:-bory-t0-redis}"
T0_REDIS_PORT="${T0_REDIS_PORT:-6399}"
T0_REDIS_IMAGE="${T0_REDIS_IMAGE:-redis:7-alpine}"
T0_TEST_CLASSES="T0PlatformContextTest,T0PaginationOverflowTest,T0AuditFillTest,T0HrmAuditWriteTest"

mkdir -p "$RUN_DIR/surefire-reports"
: > "$REPORT"

log() {
    local line
    line="[$(date '+%H:%M:%S')] $*"
    echo "$line" | tee -a "$REPORT"
}

archive() {
    # 只归档本轮 T0 类的 XML，不带上默认构建遗留的其他用例（R-4 同口径）
    for cls in ${T0_TEST_CLASSES//,/ }; do
        cp "$REPO_ROOT"/bory-admin/target/surefire-reports/TEST-*"$cls"*.xml "$RUN_DIR/surefire-reports/" 2>/dev/null
    done
    ( cd "$RUN_DIR" && find . -type f ! -name MANIFEST.sha256 -exec shasum -a 256 {} \; > MANIFEST.sha256 ) 2>/dev/null
    log "证据已归档（target/ 之外，不受 IDE 清仓与 mvn clean 影响）: $RUN_DIR"
}

die() {
    local code=$1
    shift
    log "结论：$*"
    [ "$code" -ge 3 ] && archive
    exit "$code"
}

# ---------- 0. 环境检查 ----------
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
    JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home 2>/dev/null || true)"
fi
if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in /Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home \
                     /usr/lib/jvm/java-25-openjdk \
                     /usr/local/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home; do
        [ -x "$candidate/bin/java" ] && JAVA_HOME="$candidate" && break
    done
fi
if [ -n "${JAVA_HOME:-}" ]; then
    export JAVA_HOME
    export PATH="$JAVA_HOME/bin:$PATH"
fi
command -v java   >/dev/null 2>&1 || die 2 "本机缺少 JDK，T0 未执行。状态保持『待执行』，不得标记为通过。"
command -v mvn    >/dev/null 2>&1 || die 2 "本机缺少 Maven，T0 未执行。状态保持『待执行』，不得标记为通过。"
command -v docker >/dev/null 2>&1 || die 2 "本机缺少 Docker，无法准备隔离环境。"
RUNNING=$(docker ps --format '{{.Names}}')
echo "$RUNNING" | grep -qx "$T0_MYSQL_CONTAINER" \
    || die 2 "隔离 MySQL 容器 $T0_MYSQL_CONTAINER 不在运行，T0 未执行。"
echo "$RUNNING" | grep -qx "$T0_SOURCE_MYSQL_CONTAINER" \
    || die 2 "结构来源容器 $T0_SOURCE_MYSQL_CONTAINER 不在运行，T0 未执行。"
(echo > /dev/tcp/127.0.0.1/3308) 2>/dev/null \
    || die 2 "127.0.0.1:3308 未监听，与 application-t0.yml 的连接串不符，T0 未执行。"

log "仓库根: $REPO_ROOT"
log "结构来源: $T0_SOURCE_MYSQL_CONTAINER/$T0_SOURCE_SCHEMA（只读导出）"
log "隔离库: $T0_MYSQL_CONTAINER/$T0_SCHEMA（宿主端口 3308）"

# ---------- 1. 一次性 Redis ----------
if ! echo "$RUNNING" | grep -qx "$T0_REDIS_CONTAINER"; then
    docker run -d --name "$T0_REDIS_CONTAINER" --memory=128m \
        -p "127.0.0.1:${T0_REDIS_PORT}:6379" "$T0_REDIS_IMAGE" \
        redis-server --save '' --appendonly no >/dev/null \
        || die 2 "启动一次性 Redis 容器 $T0_REDIS_CONTAINER 失败（镜像 $T0_REDIS_IMAGE）。"
    log "已创建一次性 Redis 容器 $T0_REDIS_CONTAINER（127.0.0.1:$T0_REDIS_PORT，无持久化）"
else
    log "复用已存在的一次性 Redis 容器 $T0_REDIS_CONTAINER"
fi
(echo > /dev/tcp/127.0.0.1/$T0_REDIS_PORT) 2>/dev/null \
    || die 2 "$T0_REDIS_PORT 未监听，Redis 隔离实例不可用。"

# ---------- 2. 隔离库结构落位 ----------
SCHEMA_SQL=$(mktemp) || die 3 "临时文件创建失败。"
cleanup_sql() { rm -f "$SCHEMA_SQL"; }
trap cleanup_sql EXIT

log "=== 1/3 schema-only 导出 $T0_SOURCE_SCHEMA（无行数据） ==="
docker exec "$T0_SOURCE_MYSQL_CONTAINER" \
    sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysqldump -uroot --no-data --single-transaction --skip-comments --set-gtid-purged=OFF --triggers "'"$T0_SOURCE_SCHEMA"'"' \
    > "$SCHEMA_SQL" 2>>"$REPORT" \
    || die 3 "结构导出失败（检查源库可达性与 mysqldump 权限）。"
TABLES=$(grep -c '^CREATE TABLE' "$SCHEMA_SQL")
[ "$TABLES" -gt 300 ] || die 3 "导出的建表语句只有 $TABLES 条，与 $T0_SOURCE_SCHEMA 的表规模不符，终止落位。"
log "导出完成：$TABLES 张表，GTID_PURGED 语句 $(grep -c GTID_PURGED "$SCHEMA_SQL") 条（应为 0）"

T0_DB_PASSWORD=$(openssl rand -hex 16)
log "=== 2/3 建库 $T0_SCHEMA + 最小权限账号 $T0_DB_USER ==="
# 口令只经 stdin 进入容器内 mysql，不进 argv、不进报告（heredoc 内容不会被回显）
if ! docker exec -i "$T0_MYSQL_CONTAINER" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot' \
        >> "$REPORT" 2>&1 <<SQL
CREATE DATABASE IF NOT EXISTS \`$T0_SCHEMA\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$T0_DB_USER'@'%';
ALTER USER '$T0_DB_USER'@'%' IDENTIFIED BY '$T0_DB_PASSWORD';
GRANT ALL PRIVILEGES ON \`$T0_SCHEMA\`.* TO '$T0_DB_USER'@'%';
FLUSH PRIVILEGES;
SQL
then
    die 3 "建库/建账号失败（报告内不含口令）。"
fi

if ! docker exec -i "$T0_MYSQL_CONTAINER" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot '"$T0_SCHEMA" \
        < "$SCHEMA_SQL" >> "$REPORT" 2>&1; then
    die 3 "建表语句落位失败（看报告尾部错误）。"
fi

# hr_shift 冒烟样本表：DDL 单一来源仍是 bory-hrm 的 V0 脚本，这里只替换库名
log "追加冒烟样本表 hr_shift（源自 bory-hrm V0__smoke_hr_shift.sql，仅替换库名）"
sed 's/bory_hrm_smoke/'"$T0_SCHEMA"'/g' \
    "$REPO_ROOT/bory-hrm/src/test/resources/db/hrm-smoke/V0__smoke_hr_shift.sql" \
    | docker exec -i "$T0_MYSQL_CONTAINER" sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot' \
        >> "$REPORT" 2>&1 || die 3 "hr_shift 建表失败，T0-2/T0-3 的样本前提不成立。"

LOADED=$(docker exec "$T0_MYSQL_CONTAINER" sh -c "MYSQL_PWD=\"\$MYSQL_ROOT_PASSWORD\" mysql -uroot -N -e \"select count(*) from information_schema.tables where table_schema='$T0_SCHEMA'\"")
log "隔离库 $T0_SCHEMA 表数：$LOADED"

# ---------- 3. 运行 T0 ----------
log "=== 3/3 T0 集成测试（真实 BoryApplication 上下文） ==="
T0_DB_PASSWORD="$T0_DB_PASSWORD" \
T0_TOKEN_SECRET="$(openssl rand -base64 48)" \
T0_SUPPLIER_BANK_KEY="$(openssl rand -base64 32)" \
    mvn -o -B -pl bory-admin -am \
        "-Dbory.t0=true" \
        "-Dbory.test.excludedGroups=" \
        "-Dtest=$T0_TEST_CLASSES" \
        "-Dsurefire.failIfNoSpecifiedTests=false" \
        test >> "$REPORT" 2>&1
RC=$?
unset T0_DB_PASSWORD
if [ $RC -ne 0 ]; then
    die 5 "T0 集成测试失败（mvn 退出码 $RC）。逐项对照报告末尾的 Failures/Errors 段落。"
fi

log "三步全部通过。报告：$REPORT（另见 bory-admin/target/surefire-reports）。"
archive
log "注意：隔离库 bory_t0 与一次性 Redis 容器 $T0_REDIS_CONTAINER 保留现场，复跑会重建同名表。"
exit 0
