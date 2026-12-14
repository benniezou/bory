#!/usr/bin/env bash
# 门禁 G3（Q031 / BORY-12-0073）：TOKEN_SECRET 配置卫生检查
# 背景：JWT 签名密钥一旦被硬编码进版本库（或带占位符默认值），源码可见者即可
# 离线签发合法 token，等同身份伪造。运行时强度由 TokenService.validateSecret
# 在启动时 fail-fast 校验（长度 >=32 且非常见弱值），本门禁把「配置形态」错误
# 前置到 CI：
#   A) application*.yml 中 token 段的 secret 行按作用域判形态：
#      - 主/生产配置：必须写作无默认值的 `${TOKEN_SECRET}` 占位符，不得硬编码字面量、
#        不得出现 `${TOKEN_SECRET:xxx}` 兜底默认值（有默认值即允许弱值静默生效）。
#      - src/test/resources 下的隔离 profile：允许自带命名空间的占位符（如
#        `${T0_TOKEN_SECRET}`），刻意不与生产变量同名，避免测试期拿到真实签名密钥；
#        但形态仍须是「无默认值的 ${大写变量名}」，硬编码与带默认值同样硬拦。
#   B) `.env.example` 的 TOKEN_SECRET= 必须留空（模板只示范形态，不携带可用密钥）。
# 依赖：bash 3.2+ / grep / sed；不读真实 .env、不连数据库、输出不含密钥内容。
# 用法：
#   ./scripts/quality-gates/check-token-secret.sh              # 校验当前仓库
#   ./scripts/quality-gates/check-token-secret.sh --root DIR   # 演练/隔离副本树校验
# 退出码：0 通过 / 1 违规 / 2 环境或参数错误
set -euo pipefail

GATE_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="$(git -C "$GATE_DIR" rev-parse --show-toplevel 2>/dev/null || true)"
if [ -z "$REPO_ROOT" ]; then
  REPO_ROOT="$(cd "$GATE_DIR/../.." && pwd)"   # 无 git 时按 <root>/scripts/quality-gates 反推
fi

ROOT="$REPO_ROOT"
while [ $# -gt 0 ]; do
  case "$1" in
    --root) ROOT="$2"; shift 2 ;;
    -h|--help) sed -n '2,18p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
done
[ -d "$ROOT" ] || { echo "目录不存在：$ROOT" >&2; exit 2; }
ROOT="$(cd "$ROOT" && pwd)"

rc=0
viol=0
fail() { rc=1; viol=$((viol + 1)); }

# ---- 检查 A：application*.yml 的 secret 行形态 ----
# 只取「token:」顶层段内的 secret 行：从 token: 行起，取后续 10 行窗口内首个
# 两空格缩进的 secret: 行（各模块 yml 中 token 段均为文件顶层、紧随 header 之后）。
# 扫描面限定为 git 跟踪的 yml（仓外审计归档如 deploy/ 下 CRLF 副本不属版本库配置，
# 排除误报）；无 git 环境回退整树 find，但容忍 CRLF（比较前剥 \r）。
YML_HITS=0
TEST_SCOPED=0
BAD_YML=""
yml_files() {
  if git -C "$ROOT" rev-parse --git-dir >/dev/null 2>&1; then
    (cd "$ROOT" && git ls-files -z '*.yml') \
      | while IFS= read -r -d '' rel; do printf '%s/%s\0' "$ROOT" "$rel"; done
  else
    find "$ROOT" \( -name node_modules -o -name .git -o -name target \) -prune -o \
      -type f -name 'application*.yml' -print0 2>/dev/null
  fi
}
while IFS= read -r -d '' f; do
  case "$(basename "$f")" in application*.yml) ;; *) continue ;; esac
  [ -f "$f" ] || continue
  line="$(grep -nE '^  secret:[[:space:]]' "$f" | head -1 | sed 's/^[0-9]*://' | tr -d '\r' || :)"
  [ -n "$line" ] || continue
  YML_HITS=$((YML_HITS + 1))
  val="$(printf '%s' "${line#  secret: }" | sed 's/[[:space:]]*$//')"
  rel="${f#"$ROOT"/}"
  case "$rel" in
    */src/test/resources/*)
      # 测试作用域：允许自带命名空间的占位符，但 ${NAME} 必须整串且无默认值
      TEST_SCOPED=$((TEST_SCOPED + 1))
      if [ "$val" != '${TOKEN_SECRET}' ] && ! printf '%s' "$val" | grep -qE '^\$\{[A-Z][A-Z0-9_]*\}$'; then
        BAD_YML="$BAD_YML  - $rel"
      fi ;;
    *)
      [ "$val" = '${TOKEN_SECRET}' ] || BAD_YML="$BAD_YML  - $rel" ;;
  esac
done < <(yml_files)

if [ "$YML_HITS" -eq 0 ]; then
  echo "[VIOLATION] 未在任何 application*.yml 中找到 token.secret 配置行（配置丢失？）："
  fail
elif [ -n "$BAD_YML" ]; then
  echo "[VIOLATION] token.secret 非无默认值占位符形态（主配置须严格为 secret: \${TOKEN_SECRET}，测试配置须为无默认值的 \${大写变量名}）："
  printf '%s\n' "$BAD_YML"
  echo "  ↑ 硬编码字面量或占位符默认值都允许弱密钥静默生效，删除后由环境变量注入"
  fail
fi

# ---- 检查 B：.env.example 模板不得携带密钥值 ----
ENV_TEMPLATE="$ROOT/.env.example"
if [ -f "$ENV_TEMPLATE" ]; then
  BAD_LINE="$(grep -E '^TOKEN_SECRET=..*' "$ENV_TEMPLATE" || :)"
  if [ -n "$BAD_LINE" ]; then
    echo "[VIOLATION] .env.example 的 TOKEN_SECRET 携带了非空示例值（模板不得含可用密钥）："
    grep -nE '^TOKEN_SECRET=' "$ENV_TEMPLATE" | sed 's/=.*/=<已留空整改>/' | sed 's/^/  - /'
    fail
  fi
else
  echo "[VIOLATION] 缺少 .env.example 模板文件"
  fail
fi

if [ "$rc" -eq 0 ]; then
  echo "通过：token.secret 均为无默认值占位符（扫描 $YML_HITS 处，其中测试作用域 $TEST_SCOPED 处），.env.example 模板未携带密钥"
else
  echo "结果：违规 $viol 类（退出码 1）"
fi
exit "$rc"
