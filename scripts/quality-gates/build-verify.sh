#!/usr/bin/env bash
# 门禁 G2（0193）：统一后端复测入口 —— 源码卫生门禁 + 批次口径门禁 + 构建串行守卫 + mvn clean verify
# 背景：0186/0193 两轮都是「副本源文件让 clean 构建必失败，但增量构建按 stale 子集跳过」，
#      且本仓库无固定复测入口，各会话临时拼 mvn 命令（不带 clean 会把 target 内的
#      "<原名> <数字>.class" 副本打进 jar）。本脚本把三件事合成一条命令。
# 依赖：git（缺失时按目录结构反推仓库根）/ ps / awk / mvn；JDK 由 JAVA_HOME 或 PATH 提供
# 用法：
#   ./scripts/quality-gates/build-verify.sh                 # 门禁 → mvn clean verify（全模块）
#   ./scripts/quality-gates/build-verify.sh -pl bory-mes    # 透传额外 Maven 参数（-pl/-Dtest=… 等）
#   SKIP_HYGIENE=1 ./scripts/quality-gates/build-verify.sh  # 跳过门禁（仅限演练，默认不允许）
#   ALLOW_CONCURRENT_BUILD=1 …                              # 已有构建在跑时仍要继续（默认拒绝）
#   MVN_FLAGS="" ./scripts/quality-gates/build-verify.sh    # 取消离线模式（CI/首次拉取依赖时用）
#   STRICT_SERIAL=1 …                                  # IDE 常驻 Maven Server 也视为冲突（默认只提示）
#   SENTINEL=0 …                                       # 关闭构建期同树哨兵（默认每 5 秒采样一次）
# 退出码：0 通过 / 1 构建或门禁失败 / 2 环境错误（含检出并发构建、哨兵中断）
#
# A-21：本入口原先只在启动瞬间 ps 一次，挡不住「构建中途外来 mvn clean 把同一工作树的
#      target/classes 清掉」——实测两次假红（bory-gad 101 条 NoClassDefFoundError、
#      bory-fms NoClassDefFoundError: …SyncStatusVO）。现在加两道闸：
#      ① 同树互斥锁（.git/<worktree>/bory-build.lock，mkdir 原子抢锁，持锁进程消失即回收）
#      ② 构建期哨兵（每 SENTINEL_INTERVAL 秒复查同树 Maven 进程，出现即终止本次构建并 exit 2）
#      其它 worktree / 其它仓库的构建只提示不阻断（fix-loop 的并行线路靠这个）。
set -euo pipefail

GATE_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(git -C "$GATE_DIR" rev-parse --show-toplevel 2>/dev/null || true)"
if [ -z "$REPO_ROOT" ]; then
  REPO_ROOT="$(cd "$GATE_DIR/../.." && pwd)"
fi
GIT_DIR_ABS="$(cd "$REPO_ROOT" && git rev-parse --absolute-git-dir 2>/dev/null || true)"
LOCK_DIR="${GIT_DIR_ABS:-$REPO_ROOT}/bory-build.lock"

# JDK：优先沿用调用方的 JAVA_HOME；macOS 上按 pom 的 <java.version>25</java.version> 择版本；
# 其它平台无 java_home 工具时保持环境现状，交给 mvn 自行解析。
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home 2>/dev/null || true)"
  [ -n "$JAVA_HOME" ] && export JAVA_HOME
fi
MVN_FLAGS="${MVN_FLAGS--o}"
SENTINEL="${SENTINEL-1}"
SENTINEL_INTERVAL="${SENTINEL_INTERVAL-5}"

if [[ "${SKIP_HYGIENE:-0}" != "1" ]]; then
  echo "==> G1 源码卫生门禁（副本命名 + 公有类型名一致性，JDK: ${JAVA_HOME:-PATH 默认}）"
  # 本入口必定执行 mvn clean，target 内副本随之消解，故只拦源树副本与类型名不一致
  "$GATE_DIR/check-source-hygiene.sh" --allow-build-copies || { echo "门禁未通过，未启动构建"; exit 1; }
  echo "==> G5 库存批次口径门禁（ERP 侧 is_batch 清洗在位 + 外协台账双口径未被统一）"
  "$GATE_DIR/check-lot-batch-scope.sh" || { echo "门禁未通过，未启动构建"; exit 1; }
fi

# 构建串行守卫：Maven 的 JVM 主类与 surefire 引导进程。
# 模式用字符类打断自身匹配，并排除本进程与其父进程——否则 `ps | awk` 这条检测管道
# 自身的 argv 会命中关键字，把「没有构建」误判成「有构建在跑」（干净克隆复测时实测到）。
# 分级：同一工作树（argv 里的 -Dmaven.multiModuleProjectDirectory 等于本树）视为冲突（硬拦）；
#      其它 worktree/仓库的 Maven 只提示；IDE 常驻 Maven Server（带 -Didea.version）默认只提示。
pattern='classwor[l]ds|surefireboot[e]r'
TREE_KEY="-Dmaven.multiModuleProjectDirectory=$REPO_ROOT"
probe_builds() {  # $1：需要额外排除的 pid（构建期哨兵传 mvn 的 pid）
  ps -eo pid,command | awk -v re="$pattern" -v self="$$" -v parent="$PPID" -v skip="${1:-0}" \
    -v tree="$TREE_KEY" '{ p = $1; $1 = ""; if (p != self && p != parent && p != skip && $0 ~ re) printf "%s\t%s\n", p, $0 }' || true
}
probe="$(probe_builds 0)"
same_tree="$(printf '%s\n' "$probe" | awk -F'\t' -v tree="$TREE_KEY" 'NF > 1 && index($2, tree) > 0 && $2 !~ /-Didea[.]version=/ {print $1}')"
other_tree="$(printf '%s\n' "$probe" | awk -F'\t' -v tree="$TREE_KEY" 'NF > 1 && index($2, tree) == 0 && $2 !~ /-Didea[.]version=/ {print $1}')"
ideserver="$(printf '%s\n' "$probe" | awk -F'\t' 'NF > 1 && $2 ~ /-Didea[.]version=/ {print $1}')"
if [ -n "$other_tree" ]; then
  echo "提示：其它工作树/仓库有 Maven 在跑（pid $(echo "$other_tree" | tr '\n' ' ')），不阻断本树构建。" >&2
fi
if [ -n "$ideserver" ]; then
  echo "提示：检出 IDE 常驻 Maven Server（pid $(echo "$ideserver" | tr '\n' ' ')），未视为构建冲突。" >&2
  echo "      若此刻从 IDE 触发构建会争用同一 target/；需要一并硬拦请设 STRICT_SERIAL=1。" >&2
  [[ "${STRICT_SERIAL:-0}" == "1" ]] && same_tree="$same_tree $ideserver"
fi
if [ -n "$same_tree" ] && [[ "${ALLOW_CONCURRENT_BUILD:-0}" != "1" ]]; then
  echo "检出同工作树其它 Maven/surefire 进程在跑：$(echo "$same_tree" | tr '\n' ' ')" >&2
  echo "本仓库口径为构建树内串行（同一 target/ 会被对方的 clean 清成假红）；等其结束后复跑，" >&2
  echo "或明确 ALLOW_CONCURRENT_BUILD=1 承担并发风险。" >&2
  exit 2
elif [ -n "$same_tree" ]; then
  echo "注意：ALLOW_CONCURRENT_BUILD=1 已放行，同工作树仍有 Maven 在跑（pid $(echo "$same_tree" | tr '\n' ' ')）；" >&2
  echo "      若本次结果出现 NoClassDefFoundError 一类假红，先按对方进程的构建时段归因。" >&2
fi

# ---- A-21 ①：同树互斥锁（拦的是「两个门禁实例抢同一棵树」，与上面的进程探测互补）----
take_lock() {
  if ! mkdir "$LOCK_DIR" 2>/dev/null; then
    local owner
    owner="$(cat "$LOCK_DIR/owner" 2>/dev/null || echo '')"
    if [ -n "$owner" ] && kill -0 "$owner" 2>/dev/null; then
      echo "本树已有门禁构建持锁（pid $owner，锁 $LOCK_DIR）。等它结束，或 ALLOW_CONCURRENT_BUILD=1 抢跑。" >&2
      exit 2
    fi
    echo "回收失效锁（原持有者 pid ${owner:-未知} 已退出）" >&2
    rm -rf "$LOCK_DIR"
    mkdir "$LOCK_DIR" || return 1
  fi
  printf '%s\n' "$$" > "$LOCK_DIR/owner"
  printf '%s\t%s\t%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$$" "$*" > "$LOCK_DIR/info"
  trap 'rm -rf "$LOCK_DIR"' EXIT
}
if [[ "${ALLOW_CONCURRENT_BUILD:-0}" != "1" ]]; then
  take_lock || { echo "抢锁失败（并发抢锁），未启动构建" >&2; exit 2; }
fi

if [[ "${ALLOW_CONCURRENT_BUILD:-0}" == "1" ]]; then
  echo "注意：ALLOW_CONCURRENT_BUILD=1 绕过同树互斥锁；若本次出现 NoClassDefFoundError 一类假红，" >&2
  echo "      先按同树 Maven 进程的构建时段归因（用 ps -eo pid,lstart,command 取证）。" >&2
fi
if [[ "$SENTINEL" != "1" ]]; then
  echo "注意：SENTINEL=0 关闭了构建期同树哨兵，构建中途出现的 clean 不会被拦下。" >&2
fi
echo "==> Maven clean verify（JDK: ${JAVA_HOME:-PATH 默认}，参数：${MVN_FLAGS:-无} $*）"
cd "$REPO_ROOT"
# shellcheck disable=SC2086
if [[ "$SENTINEL" != "1" ]]; then
  mvn ${MVN_FLAGS} clean verify "$@"
  exit $?
fi

mvn ${MVN_FLAGS} clean verify "$@" &
BUILD_PID=$!
# 哨兵自身随构建收尾（下一次采样前发现 mvn 已被回收就退出），避免 kill 后台作业留下
# "Terminated: 15" 噪音——那行字会被读成构建异常。
(
  while sleep "$SENTINEL_INTERVAL"; do
    kill -0 "$BUILD_PID" 2>/dev/null || exit 0
    hits="$(probe_builds "$BUILD_PID" | awk -F'\t' -v tree="$TREE_KEY" \
      'NF > 1 && index($2, tree) > 0 && $2 !~ /-Didea[.]version=/ {print $1}' || true)"
    if [ -n "$hits" ]; then
      kill -TERM "$BUILD_PID" 2>/dev/null || true
      exit 7
    fi
  done
) &
SENTINEL_PID=$!
build_rc=0
wait "$BUILD_PID" || build_rc=$?
sentinel_rc=0
wait "$SENTINEL_PID" || sentinel_rc=$?
if [ "$sentinel_rc" -eq 7 ]; then
  echo "哨兵命中：构建期间同工作树出现另一个 Maven 进程并已终止本次构建，结果不可信" >&2
  echo "（target/ 可能被对方的 clean 清成 NoClassDefFoundError 假红）。请排查该进程后复跑；" >&2
  echo "确属误报可设 SENTINEL=0 关闭哨兵。" >&2
  exit 2
fi
exit "$build_rc"
