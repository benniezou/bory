#!/usr/bin/env bash
# 门禁 G1（0193）：源码卫生检查 —— 副本命名残留 + 公有类型名一致性
# 两项检查（均为阻断级，命中即退出码 1）：
#   A) 副本命名残留：文件名形如 "<原名> <数字>.<扩展名>"（Finder/编辑器复制产物，
#      如 "IProductionOrderService 2.java"）。源树内这类副本会让 javac 因「文件名与
#      公有类型名不匹配」直接失败，而增量构建不暴露；target 内的同类副本会在不带
#      clean 的 package 里被打进 jar。
#   B) 公有类型名一致性：每个 .java 文件的顶层 public 类型（class/interface/enum/
#      record/@interface）必须恰好一个，且类型名等于文件名——把 javac 的报错前置到构建之前。
#      仅覆盖模块源码（路径含 /src/<源集>/java/）；审计 harness 走 java 单文件模式，豁免。
# 依赖：bash 3.2+ / find / grep / sed / awk / git（git 缺失时降级为「非版本库」标注，不影响判定）
# 排除：node_modules/.git/.m2（第三方缓存不受本仓库管控）
# 用法：
#   ./scripts/quality-gates/check-source-hygiene.sh              # 校验当前仓库
#   ./scripts/quality-gates/check-source-hygiene.sh --root DIR   # 演练/隔离副本树校验
#   ./scripts/quality-gates/check-source-hygiene.sh --java-only  # 只跑检查 B
#   ./scripts/quality-gates/check-source-hygiene.sh --allow-build-copies
#       # target 内副本降级为提示（仅限随后必定执行 mvn clean 的入口，如 build-verify.sh）
# 退出码：0 通过 / 1 违规 / 2 环境或参数错误
set -euo pipefail

GATE_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(git -C "$GATE_DIR" rev-parse --show-toplevel 2>/dev/null || true)"
if [ -z "$REPO_ROOT" ]; then
  REPO_ROOT="$(cd "$GATE_DIR/../.." && pwd)"   # 无 git 时按 <root>/scripts/quality-gates 反推
fi

ROOT="$REPO_ROOT"
JAVA_ONLY=0
ALLOW_BUILD_COPIES=0
while [ $# -gt 0 ]; do
  case "$1" in
    --root) ROOT="$2"; shift 2 ;;
    --java-only) JAVA_ONLY=1; shift ;;
    --allow-build-copies) ALLOW_BUILD_COPIES=1; shift ;;
    -h|--help) sed -n '2,17p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
done
[ -d "$ROOT" ] || { echo "目录不存在：$ROOT" >&2; exit 2; }
ROOT="$(cd "$ROOT" && pwd)"

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

find "$ROOT" \
  \( -name node_modules -o -name .git -o -name .m2 -o -name dist \) -prune -o \
  -type f -print 2>/dev/null | sed "s|^$ROOT/||" | sort > "$tmp/files"
TOTAL="$(wc -l < "$tmp/files" | tr -d ' ')"
[ "$TOTAL" -gt 0 ] || { echo "未扫描到文件：$ROOT" >&2; exit 2; }

rc=0
viol=0
fail() { rc=1; viol=$((viol + 1)); }

# ---- 检查 A：副本命名残留 ----
grep -E '(^|/)[^/]* [0-9]+\.(java|kt|groovy|xml|vue|ts|tsx|js|jsx|sql|yml|yaml|properties|json|class)$' \
  "$tmp/files" > "$tmp/copies" || :
COPIES="$(wc -l < "$tmp/copies" | tr -d ' ')"
SRC_COPIES="$(grep -vE '(^|/)target/' "$tmp/copies" || :)"
SRC_N="$(printf '%s\n' "$SRC_COPIES" | grep -c . || true)"
BUILD_N=$((COPIES - SRC_N))

HAS_GIT=0
if [ "$COPIES" -gt 0 ] && git -C "$ROOT" rev-parse --git-dir >/dev/null 2>&1; then
  HAS_GIT=1
  git -C "$ROOT" status --porcelain --untracked-files=all 2>/dev/null \
    | sed -n 's/^?? //p' > "$tmp/untracked" || :
else
  : > "$tmp/untracked"
fi

SRC_BLOCKING="$SRC_N"
if [ "$ALLOW_BUILD_COPIES" = "1" ] && [ "$SRC_N" = "0" ]; then
  if [ "$BUILD_N" -gt 0 ]; then
    echo "[NOTICE] 仅构建产物内存在副本命名文件（$BUILD_N 个），本次调用允许（随后 mvn clean 会消解）："
    head -5 "$tmp/copies" | grep -E '(^|/)target/' | sed 's/^/  - /'
    [ "$BUILD_N" -gt 5 ] && echo "  …（共 $BUILD_N 个，仅列 5 个）"
  fi
else
if [ "$COPIES" -gt 0 ] && [ "$JAVA_ONLY" != "1" ]; then
  echo "[VIOLATION] 副本命名文件（$COPIES 个，形如 \"<原名> <数字>.<扩展名>\"）："
  while IFS= read -r f; do
    case "$f" in
      *target/*) tag="构建产物" ;;
      *) if [ "$HAS_GIT" != "1" ]; then tag="非版本库"
         elif grep -Fxq "$f" "$tmp/untracked"; then tag="未跟踪"
         else tag="已跟踪"; fi ;;
    esac
    echo "  - [$tag] $f"
  done < "$tmp/copies"
  fail
  [ "$SRC_N" -gt 0 ] && echo "  ↑ 源树内副本使 clean/全量编译必失败：先经用户确认隔离或删除"
  [ "$BUILD_N" -gt 0 ] && echo "  ↑ 构建产物副本随 mvn clean 消解；不带 clean 的 package 会把它打进 jar"
fi
fi

# ---- 检查 B：公有类型名与文件名一致性 ----
find "$ROOT" \
  \( -path '*/node_modules/*' -o -path '*/.git/*' -o -path '*/target/*' \) -prune -o \
  -type f -name '*.java' -print 2>/dev/null \
  | awk '/\/src\/[A-Za-z0-9_-]+\/java\// {print}' | sort > "$tmp/java_abs"
JAVA_N="$(wc -l < "$tmp/java_abs" | tr -d ' ')"

awk '
  {
    path = $0
    base = path
    sub(/.*\//, "", base); sub(/\.java$/, "", base)
    cnt = 0; names = ""
    while ((getline line < path) > 0) {
      if (line !~ /^public[ \t]/) continue
      if (match(line, /[ \t](class|interface|enum|record|@interface)[ \t]+[A-Za-z_$][A-Za-z0-9_$]*/)) {
        seg = substr(line, RSTART, RLENGTH)
        sub(/^[ \t]+/, "", seg)
        sub(/^(class|interface|enum|record|@interface)[ \t]+/, "", seg)
        cnt++
        names = names (cnt > 1 ? "," : "") seg
      }
    }
    close(path)
    if (cnt == 0) next
    if (cnt > 1) { printf "MULTI\t%s\t%s\n", path, names; next }
    if (names != base) printf "MISMATCH\t%s\t%s\t%s\n", path, names, base
  }
' "$tmp/java_abs" > "$tmp/typecheck"

MISMATCH="$(grep -c '^MISMATCH' "$tmp/typecheck" || true)"
MULTI="$(grep -c '^MULTI' "$tmp/typecheck" || true)"
MISMATCH="${MISMATCH:-0}"
MULTI="${MULTI:-0}"

strip="$ROOT/"
if [ "$MISMATCH" -gt 0 ]; then
  echo "[VIOLATION] 公有类型名与文件名不一致（$MISMATCH 个）："
  grep '^MISMATCH' "$tmp/typecheck" | sed "s|^MISMATCH	$strip||" \
    | awk -F'\t' '{print "  - " $1 "  (类型 " $2 " ≠ 文件 " $3 ")"}'
  fail
fi
if [ "$MULTI" -gt 0 ]; then
  echo "[VIOLATION] 单文件声明多个顶层 public 类型（$MULTI 个）："
  grep '^MULTI' "$tmp/typecheck" | sed "s|^MULTI	$strip||" \
    | awk -F'\t' '{print "  - " $1 "  (" $2 ")"}'
  fail
fi

# 变量紧邻全角标点时必须加花括号：/bin/bash 3.2 在 UTF-8 locale 下会把后一个多字节字符并入变量名，set -u 直接报 unbound
if [ "$JAVA_ONLY" = "1" ]; then
  echo "扫描：java $JAVA_N 个（检查 B）"
else
  echo "扫描：文件 $TOTAL 个 / java $JAVA_N 个 / 副本 $COPIES 个（源树 ${SRC_N}、构建产物 ${BUILD_N}）"
fi

if [ "$rc" -eq 0 ]; then
  if [ "$ALLOW_BUILD_COPIES" = "1" ] && [ "$BUILD_N" -gt 0 ] && [ "$JAVA_ONLY" != "1" ]; then
    echo "通过：源树无副本、公有类型名与文件名一致（构建产物副本 $BUILD_N 个已按 --allow-build-copies 降级）"
  else
    echo "通过：无副本命名残留、公有类型名与文件名一致（0 违规）"
  fi
else
  echo "结果：违规 $viol 类（退出码 1）"
fi
exit "$rc"
