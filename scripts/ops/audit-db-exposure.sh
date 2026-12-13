#!/usr/bin/env bash
# =====================================================================
# Q046 / BORY-12-0095 部署面暴露与账号权限只读审计
# 用途: 常态化核验 DB 端口映射 / Redis 认证 / MySQL 账号权限 / 弱口令 /
#       HTTP 网关管理面。全程只读（docker inspect / SELECT / curl GET），
#       不修改任何运行栈、配置或口令；口令仅输出判定不输出明文。
# 退出码: 0=全部通过 1=存在 FAIL 2=环境缺失（docker 不可用等）
# 用法:   DEPLOY_DIR=/path/to/deploy bash scripts/ops/audit-db-exposure.sh [nginx宿主端口，默认 "88 90"]
#         （DEPLOY_DIR 指向仓外部署树，未设置则跳过 A4 的 secrets 文件核验）
# =====================================================================
set -uo pipefail

NGINX_PORTS="${1:-88 90}"
FAIL=0; WARN=0
pass(){ echo "  [PASS] $*"; }
fail(){ echo "  [FAIL] $*"; FAIL=$((FAIL+1)); }
warn(){ echo "  [WARN] $*"; WARN=$((WARN+1)); }

command -v docker >/dev/null 2>&1 || { echo "docker 不可用，跳过运行态审计"; exit 2; }

echo "== A1 端口暴露面：DB/缓存类容器必须仅回环绑定 =="
for c in mysql bory-mysql bory-redis bory-erp-redis; do
  docker inspect "$c" >/dev/null 2>&1 || { warn "$c 不存在，跳过"; continue; }
  bindings=$(docker inspect -f '{{range $p, $b := .HostConfig.PortBindings}}{{range $b}}{{if or (eq .HostIp "") (eq .HostIp "0.0.0.0")}}EXPOSED {{$p}}:{{.HostPort}}{{end}}{{end}}{{end}}' "$c")
  if [ -n "$bindings" ]; then
    fail "$c 对外网卡映射: ${bindings}（应改 127.0.0.1:）"
  else
    pass "$c 仅回环绑定"
  fi
done

echo "== A2 Redis 认证 =="
for c in bory-redis bory-erp-redis; do
  docker inspect "$c" >/dev/null 2>&1 || continue
  rp=$(docker exec "$c" redis-cli config get requirepass 2>/dev/null | tail -1)
  pm=$(docker exec "$c" redis-cli config get protected-mode 2>/dev/null | tail -1)
  [ -n "$rp" ] && pass "$c requirepass 已设置(len=${#rp})" || fail "$c requirepass 为空（免认证）"
  [ "$pm" = "yes" ] && pass "$c protected-mode yes" || warn "$c protected-mode=$pm"
done

echo "== A3 MySQL 账号权限 =="
mysql_q(){ docker exec "$1" sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -e "'"$2"'"' 2>/dev/null; }
for c in mysql bory-mysql; do
  docker inspect "$c" >/dev/null 2>&1 || continue
  if mysql_q "$c" "SELECT user FROM mysql.user WHERE user='root' AND host='%'" | grep -q root; then
    fail "$c 存在 root@'%'（应删除或限 localhost）"
  else
    pass "$c 无 root@'%'"
  fi
  bad=$(mysql_q "$c" "SELECT CONCAT(user,'@',host) FROM mysql.user WHERE user NOT LIKE 'mysql.%' AND (Super_priv='Y' OR File_priv='Y' OR Grant_priv='Y' OR Create_user_priv='Y') AND NOT (user='root' AND host='localhost')")
  if [ -n "$bad" ]; then
    fail "$c 业务账号持危险全局权限(SUPER/FILE/GRANT/CREATE USER): $(echo "$bad" | tr '\n' ' ')"
  else
    pass "$c 业务账号无危险全局权限"
  fi
  empty=$(mysql_q "$c" "SELECT CONCAT(user,'@',host) FROM mysql.user WHERE (authentication_string='' OR authentication_string IS NULL) AND user NOT LIKE 'mysql.%' AND user<>'root'")
  [ -n "$empty" ] && fail "$c 存在空口令账号: $empty" || pass "$c 无空口令业务账号"
done

echo "== A4 弱口令核验（只输出判定，不打印明文；仓库与 deploy 双侧） =="
# 弱口令字典可按团队策略扩充；判定: 命中字典 / len<12 / 字符类<=1 视为 WEAK
WEAK_LIST='123456 password admin root qwerty abc123 test123 changeme bory bory123 admin123 root123'
check_strength(){ # $1=来源描述 $2=值
  local src="$1" v="$2" cls=0 lv
  [ -z "$v" ] && { fail "$src 口令为空"; return; }
  lv=$(echo "$v" | tr 'A-Z' 'a-z')
  if echo " $WEAK_LIST " | grep -qF " $lv "; then fail "$src 命中弱口令字典"; return; fi
  echo "$v" | grep -q '[a-z]' && cls=$((cls+1)); echo "$v" | grep -q '[A-Z]' && cls=$((cls+1))
  echo "$v" | grep -q '[0-9]' && cls=$((cls+1)); echo "$v" | grep -q '[^a-zA-Z0-9]' && cls=$((cls+1))
  if [ ${#v} -lt 12 ] || [ "$cls" -le 1 ]; then fail "$src 弱（len=${#v} classes=${cls}）"
  else pass "$src 强度合格（len=${#v} classes=${cls}）"; fi
}
for f in "$DEPLOY_DIR"'/secrets/mysql_accounts.env' "$DEPLOY_DIR${DEPLOY_DIR:+/}.env"; do
  [ -n "${DEPLOY_DIR:-}" ] && [ -f "$f" ] || continue
  perms=$(stat -f '%Lp' "$f" 2>/dev/null || stat -c '%a' "$f" 2>/dev/null)
  [ "$perms" = "600" ] || [ "$perms" = "400" ] || warn "$f 权限 ${perms}（建议 600）"
  while IFS='=' read -r k v; do
    case "$k" in *PASSWORD*|*SECRET*) v=$(echo "$v" | tr -d '"'"'"' \r'); check_strength "$f:$(basename "$k")" "$v";; esac
  done < <(grep -vE '^\s*(#|$)' "$f")
done
# 仓内配置应全为占位符，不得出现明文口令字面量
repo_plain=$(grep -rn -iE '^[[:space:]]*password:[[:space:]]*[^$[:space:]{"'"'"']' --include='application*.yml' "${PWD}/bory-admin/src/main/resources" 2>/dev/null | grep -vE ':[[:space:]]*#' | head -5)
[ -n "$repo_plain" ] && fail "仓内配置疑似明文口令: $(echo "$repo_plain" | cut -d: -f1-2 | tr '\n' ' ')" || pass "仓内配置无明文口令字面量"

echo "== A5 HTTP 网关管理面探测（GET，只读） =="
for port in $NGINX_PORTS; do
  curl -s -o /dev/null --max-time 3 "http://127.0.0.1:$port/" 2>/dev/null || { warn "127.0.0.1:$port 未监听（可能已下线）"; continue; }
  for p in /prod-api/actuator/health /prod-api/druid/index.html /prod-api/swagger-ui/index.html /prod-api/v3/api-docs; do
    body=$(curl -s --max-time 3 "http://127.0.0.1:$port$p" | head -c 120)
    if echo "$body" | grep -qE '"code":(401|404)'; then pass ":$port$p 已被拦截"
    elif echo "$body" | grep -qiE '<!doctype html|<html'; then warn ":$port$p 返回 SPA 兜底页（无管理面数据；该端口本身需确认是否为应收敛的实例）"
    elif echo "$body" | grep -qiE 'status.*UP|druid-login|swagger|openapi|paths'; then fail ":$port$p 管理面泄露疑似: $(echo "$body" | head -c 60)"
    else warn ":$port$p 未识别响应，需人工复核"; fi
  done
done

echo; echo "结果: FAIL=$FAIL WARN=$WARN"
[ "$FAIL" -eq 0 ] && exit 0 || exit 1
