#!/usr/bin/env bash
# =====================================================================
# BE-03.2.1.3 — Boot 4 + MyBatis-Plus 冒烟测试执行器（bash 版）
#
# 对应恢复包 tools/run-hrm-smoke.ps1 的语义，本机为 macOS，改用 bash。
# 三步：依赖树 → 编译 → 冒烟测试（T1—T7），另加冒烟库初始化。
#
# 用法：bash scripts/quality-gates/hrm-smoke.sh
#
# 退出码：
#   0  全部通过
#   2  环境缺失：JDK / Maven / Docker / MySQL 容器或凭据不可用
#   3  依赖树解析失败（父 pom 不可达 / 坐标不存在）
#   4  编译失败
#   5  冒烟测试失败
#
# 凭据纪律：冒烟库口令每次随机生成（或由 HRM_SMOKE_DB_PASSWORD 指定），
# 只经环境变量/管道传递，不落文件、不进日志。
# =====================================================================
set -u

REPO_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
REPORT_DIR="$REPO_ROOT/target/hrm-smoke"
REPORT="$REPORT_DIR/hrm-smoke-report.txt"
TREE_FILE="$REPORT_DIR/dependency-tree.txt"
CONTAINER="${HRM_SMOKE_DOCKER_CONTAINER:-mysql}"
SMOKE_CLASSES="HrmBoot4SmokeTest,HrmMapperSmokeTest,HrmMysqlQueryTest,HrmSnowflakeSmokeTest,HrmLogicDeleteSmokeTest,HrmAuditFieldSmokeTest,HrmPaginationSmokeTest"

# 归档目录必须在 target/ 之外：根工程 mvn clean 会连带删除 $REPO_ROOT/target，
# 2026-12-14 首轮 14/14 的报告就是这样丢的。
EVIDENCE_ROOT="${HRM_SMOKE_EVIDENCE_DIR:-$HOME/.bory/hrm-smoke-evidence}"

mkdir -p "$REPORT_DIR"
: > "$REPORT"

log() {
    local line
    line="[$(date '+%H:%M:%S')] $*"
    echo "$line" | tee -a "$REPORT"
}

archive() {
    local stamp dst
    stamp=$(date '+%Y%m%dT%H%M%S')
    dst="$EVIDENCE_ROOT/smoke-$stamp"
    mkdir -p "$dst/surefire-reports" 2>/dev/null || return 0
    cp "$REPORT" "$dst/" 2>/dev/null
    cp "$TREE_FILE" "$dst/" 2>/dev/null
    cp "$REPO_ROOT"/bory-hrm/target/surefire-reports/*.xml "$dst/surefire-reports/" 2>/dev/null
    ( cd "$dst" && shasum -a 256 ./* ./surefire-reports/* > MANIFEST.sha256 ) 2>/dev/null
    log "证据已归档（target/ 之外，不受 mvn clean 影响）: $dst"
}

die() {
    local code=$1
    shift
    log "结论：$*"
    [ "$code" -ge 3 ] && archive
    exit "$code"
}

# ---------- 0. 环境检查 ----------
# /usr/bin/java 只是 macOS 桩，PATH 里有它不代表 JAVA_HOME 可用；mvn 缺 JAVA_HOME 直接失败。
# 解析顺序：调用方 JAVA_HOME → macOS java_home（按根 pom 的 java.version=25）→ 常见 JDK 25 位置兜底。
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
command -v java >/dev/null 2>&1 || die 2 "本机缺少 JDK，冒烟测试未执行。状态保持『待执行』，不得标记为通过。"
command -v mvn  >/dev/null 2>&1 || die 2 "本机缺少 Maven，冒烟测试未执行。状态保持『待执行』，不得标记为通过。"
command -v docker >/dev/null 2>&1 || die 2 "本机缺少 Docker，无法启动冒烟库。"
docker ps --format '{{.Names}}' 2>/dev/null | grep -qx "$CONTAINER" \
    || die 2 "MySQL 容器 $CONTAINER 不在运行，无法启动冒烟库。"

log "仓库根: $REPO_ROOT"
log "冒烟库容器: $CONTAINER"
log "java: $(java -version 2>&1 | head -1)"

# ---------- 0.5 冒烟库初始化（隔离库 bory_hrm_smoke，绝不触碰生产 schema） ----------
SMOKE_PASSWORD="${HRM_SMOKE_DB_PASSWORD:-$(openssl rand -hex 16)}"

log "=== 0/3 初始化冒烟库 bory_hrm_smoke ==="
printf "CREATE DATABASE IF NOT EXISTS bory_hrm_smoke DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;\nCREATE USER IF NOT EXISTS 'hrm_smoke'@'%%';\nALTER USER 'hrm_smoke'@'%%' IDENTIFIED BY '%s';\nGRANT ALL PRIVILEGES ON bory_hrm_smoke.* TO 'hrm_smoke'@'%%';\n" "$SMOKE_PASSWORD" \
    | docker exec -i -e SMOKE_PW="$SMOKE_PASSWORD" "$CONTAINER" \
        sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot' >> "$REPORT" 2>&1 \
    || die 2 "冒烟库初始化失败（容器内 root 凭据或 SQL 执行异常）。"

docker exec -i "$CONTAINER" \
    sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot' \
    < "$REPO_ROOT/bory-hrm/src/test/resources/db/hrm-smoke/V0__smoke_hr_shift.sql" >> "$REPORT" 2>&1 \
    || die 2 "V0__smoke_hr_shift.sql 执行失败（检查 MySQL 版本是否 >= 8.0.16）。"

export HRM_SMOKE_DB_USER="hrm_smoke"
export HRM_SMOKE_DB_PASSWORD="$SMOKE_PASSWORD"
log "冒烟库就绪（用户 hrm_smoke，口令随机生成，仅进程环境可见）"

cd "$REPO_ROOT" || die 2 "无法进入仓库根目录。"

# ---------- 1. 依赖树：先证明坐标能解析 ----------
log "=== 1/3 dependency:tree ==="
mvn -o -B -pl bory-hrm -am dependency:tree \
    '-Dincludes=com.baomidou:mybatis-plus-spring-boot4-starter,com.baomidou:mybatis-plus-jsqlparser,com.baomidou:mybatis-plus-extension' \
    > "$TREE_FILE" 2>&1
if [ $? -ne 0 ]; then
    cat "$TREE_FILE" >> "$REPORT"
    die 3 "依赖树解析失败。常见原因：父 pom 版本不对、离线仓库缺坐标。"
fi
grep -q 'mybatis-plus-spring-boot4-starter' "$TREE_FILE" || log "警告：依赖树里没有 mybatis-plus-spring-boot4-starter，Boot 4 下不会装配 SqlSessionFactory。"
grep -q 'mybatis-plus-jsqlparser' "$TREE_FILE" || log "警告：依赖树里没有 mybatis-plus-jsqlparser，分页会抛 NoClassDefFoundError。"
grep -q 'mybatis-plus-spring-boot4-starter' "$TREE_FILE" && grep -q 'mybatis-plus-jsqlparser' "$TREE_FILE" \
    && log "依赖树命中：mybatis-plus-spring-boot4-starter + mybatis-plus-jsqlparser 均在类路径。"

# ---------- 2. 编译 ----------
log "=== 2/3 package -DskipTests ==="
mvn -o -B -pl bory-hrm -am -DskipTests package >> "$REPORT" 2>&1 \
    || die 4 "编译失败，冒烟测试不执行。"

# ---------- 3. 冒烟测试 ----------
log "=== 3/3 冒烟测试 T1—T7 ==="
mvn -o -B -pl bory-hrm \
    "-Dhrm.smoke=true" \
    "-Dspring.profiles.active=hrm-smoke" \
    "-Dtest=$SMOKE_CLASSES" \
    "-Dsurefire.failIfNoSpecifiedTests=false" \
    test >> "$REPORT" 2>&1
RC=$?
if [ $RC -ne 0 ]; then
    die 5 "冒烟测试失败（mvn 退出码 $RC）。逐项对照报告末尾的 Failures/Errors 段落。"
fi

log "三步全部通过。报告：$REPORT（另见同目录 surefire 输出）。"
archive
log "注意：本脚本只覆盖 MP/Boot 兼容性的七项。真实 BORY 上下文的自动配置冲突（T0）需单独跑 bory-admin 的上下文测试。"
exit 0
