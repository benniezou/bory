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
# 退出码：0 通过 / 1 构建或门禁失败 / 2 环境错误（含检出并发构建）
set -euo pipefail

GATE_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(git -C "$GATE_DIR" rev-parse --show-toplevel 2>/dev/null || true)"
if [ -z "$REPO_ROOT" ]; then
  REPO_ROOT="$(cd "$GATE_DIR/../.." && pwd)"
fi

# JDK：优先沿用调用方的 JAVA_HOME；macOS 上按 pom 的 <java.version>25</java.version> 择版本；
# 其它平台无 java_home 工具时保持环境现状，交给 mvn 自行解析。
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home 2>/dev/null || true)"
  [ -n "$JAVA_HOME" ] && export JAVA_HOME
fi
MVN_FLAGS="${MVN_FLAGS--o}"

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
# 分级：命令行 mvn / surefire 视为冲突（硬拦）；IDE 常驻 Maven Server（带 -Didea.version）
#      只提示不阻断，否则开着 IDE 就永远无法构建（本机实测 pid 累计 CPU 不足 1 分钟）。
pattern='classwor[l]ds|surefireboot[e]r'
probe="$(ps -eo pid,command | awk -v re="$pattern" -v self="$$" -v parent="$PPID" \
  '{ p = $1; $1 = ""; if (p != self && p != parent && $0 ~ re) printf "%s\t%s\n", p, $0 }' || true)"
busy="$(printf '%s\n' "$probe" | awk -F'\t' 'NF > 1 && $2 !~ /-Didea[.]version=/ {print $1}')"
ideserver="$(printf '%s\n' "$probe" | awk -F'\t' 'NF > 1 && $2 ~ /-Didea[.]version=/ {print $1}')"
if [ -n "$ideserver" ]; then
  echo "提示：检出 IDE 常驻 Maven Server（pid $(echo "$ideserver" | tr '\n' ' ')），未视为构建冲突。" >&2
  echo "      若此刻从 IDE 触发构建会争用同一 target/；需要一并硬拦请设 STRICT_SERIAL=1。" >&2
  [[ "${STRICT_SERIAL:-0}" == "1" ]] && busy="$busy $ideserver"
fi
if [ -n "$busy" ] && [[ "${ALLOW_CONCURRENT_BUILD:-0}" != "1" ]]; then
  echo "检出其它 Maven/surefire 进程在跑：$(echo "$busy" | tr '\n' ' ')" >&2
  echo "本仓库口径为构建串行（同一时间只允许一个 Maven/前端构建）；等其结束后复跑，" >&2
  echo "或明确 ALLOW_CONCURRENT_BUILD=1 承担并发风险。" >&2
  exit 2
fi

echo "==> Maven clean verify（JDK: ${JAVA_HOME:-PATH 默认}，参数：${MVN_FLAGS:-无} $*）"
cd "$REPO_ROOT"
# shellcheck disable=SC2086
mvn ${MVN_FLAGS} clean verify "$@"
