#!/usr/bin/env bash
# =====================================================================
# Q043 / BORY-12-0092 binlog 异地归档就绪度只读审计
# 用途: 常态化核验 binlog 开关/保留策略、是否与库同盘、容量与增速、
#       PITR 锚点是否仍可重放、异地/归档面是否就绪。
#       全程只读（docker inspect / SELECT / SHOW / stat / sha256sum 读取 /
#       crontab -l / 文件存在性），不 FLUSH、不 PURGE、不写任何运行栈。
# 退出码: 0=全部通过 1=存在 FAIL 2=环境缺失（docker 不可用等）
# 用法:   DEPLOY_DIR=/path/to/deploy bash scripts/ops/audit-binlog-posture.sh
#         （DEPLOY_DIR 指向仓外部署树，未设置则跳过 B5 备份产物核验）
# =====================================================================
set -uo pipefail

CONTAINERS="${BINLOG_AUDIT_CONTAINERS:-mysql bory-mysql}"
DEPLOY_DIR="${DEPLOY_DIR:-}"
FAIL=0; WARN=0
pass(){ echo "  [PASS] $*"; }
fail(){ echo "  [FAIL] $*"; FAIL=$((FAIL+1)); }
warn(){ echo "  [WARN] $*"; WARN=$((WARN+1)); }

command -v docker >/dev/null 2>&1 || { echo "docker 不可用，跳过运行态审计"; exit 2; }

for C in $CONTAINERS; do
  case "$C" in
    mysql) DB_TAG="aerps" ;;
    bory-mysql) DB_TAG="bory" ;;
    *)     DB_TAG="$C" ;;
  esac
  docker inspect "$C" >/dev/null 2>&1 || { warn "$C 不存在，跳过"; continue; }
  echo "== [$C] B1 binlog 开关与保留策略 =="
  mysql_q(){ docker exec "$1" sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -e "'"$2"'"' 2>/dev/null; }
  vars=$(mysql_q "$C" "SHOW VARIABLES WHERE Variable_name IN ('log_bin','binlog_format','binlog_expire_logs_seconds','binlog_expire_logs_auto_purge','max_binlog_size','binlog_checksum','log_bin_basename','datadir','gtid_mode')")
  [ -n "$vars" ] || { fail "$C 无法读取 binlog 变量（容器未起或口令不可用）"; continue; }
  v(){ printf '%s\n' "$vars" | awk -F'\t' -v k="$1" '$1==k{print $2}'; }
  LB=$(v log_bin); EXPIRE=$(v binlog_expire_logs_seconds); PURGE=$(v binlog_expire_logs_auto_purge)
  [ "$LB" = "ON" ] && pass "log_bin=ON ($(v binlog_format), checksum=$(v binlog_checksum), gtid=$(v gtid_mode))" \
                    || fail "log_bin=$LB — PITR 前提不成立"
  if [ -n "$EXPIRE" ]; then
    DAYS=$(( EXPIRE / 86400 ))
    pass "过期窗口 ${EXPIRE}s ≈ ${DAYS} 天 (auto_purge=$PURGE)"
    [ "$DAYS" -lt 7 ] && warn "过期窗口 ${DAYS} 天 < 备份保留 7 天，锚点可能先于备份到期的重放需求被清"
  else
    fail "binlog_expire_logs_seconds 未设置且无自动清理证据"
  fi
  echo "  max_binlog_size=$(v max_binlog_size)"

  echo "== [$C] B2 binlog 是否与库同盘 =="
  BASE_DIR=$(dirname "$(v log_bin_basename)"); DATA_DIR=$(v datadir)
  if [ "$BASE_DIR" = "${DATA_DIR%/}" ]; then
    warn "$C binlog 与 datadir 同目录（${BASE_DIR}）→ 与库同卷同生共死，异地归档必要性成立（本单整改项）"
  else
    pass "$C log_bin_basename 目录($BASE_DIR) ≠ datadir($DATA_DIR)，可独立处置"
  fi

  echo "== [$C] B3 binlog 容量与增速 =="
  inv=$(mysql_q "$C" "SHOW BINARY LOGS")
  TOTAL=$(printf '%s\n' "$inv" | awk '{s+=$2; n++} END{printf "%.0f %d", s, n}')
  BYTES=${TOTAL%% *}; FILES=${TOTAL##* }
  MB=$(( BYTES / 1048576 ))
  pass "现存 ${FILES} 个文件 / ${MB} MB"
  [ "$MB" -gt 10240 ] && warn "binlog 总量 ${MB} MB > 10G，评估缩短过期窗口或加快归档外送"
  NEWEST=$(printf '%s\n' "$inv" | tail -1 | awk '{print $1}')
  OLDEST=$(printf '%s\n' "$inv" | head -1 | awk '{print $1}')
  echo "  序列: $OLDEST .. ${NEWEST}（序号差 ≈ $((${NEWEST##*.} - ${OLDEST##*.})) 个轮转窗口）"
  docker exec "$C" df -P /var/lib/mysql | awk 'NR==2{print "  卷内使用: "$3" used / "$4" avail / "$5" 使用率"}'

  echo "== [$C] B4 PITR 锚点在位性（最新备份起点文件是否未被 purge） =="
  if [ -n "$DEPLOY_DIR" ] && [ -d "$DEPLOY_DIR/backups" ]; then
    LATEST_POS=$(ls -t "$DEPLOY_DIR"/backups/"${DB_TAG}"-*.binlog-position 2>/dev/null | head -1)
    if [ -n "$LATEST_POS" ]; then
      ANCHOR=$(sed -n "s/.*LOG_FILE='\([^']*\)'.*/\1/p" "$LATEST_POS" | head -1)
      if printf '%s\n' "$inv" | awk '{print $1}' | grep -qx "$ANCHOR"; then
        pass "锚点 ${ANCHOR}（$(basename "$LATEST_POS")）仍在 SHOW BINARY LOGS 中，可重放"
      else
        fail "锚点 $ANCHOR 已被 purge：$(basename "$LATEST_POS") 的备份无法再 PITR，需重做备份或从归档重建"
      fi
      AGE_S=$(( $(date +%s) - $(stat -f %m "$LATEST_POS" 2>/dev/null || stat -c %Y "$LATEST_POS") ))
      AGE_D=$(( AGE_S / 86400 ))
      [ "$AGE_D" -ge 2 ] && warn "最新带位点备份已 ${AGE_D} 天前（RPO 恶化；检查备份 cron 是否在跑）"
    else
      warn "$DEPLOY_DIR/backups 下无 *.binlog-position 旁路文件"
    fi
  else
    warn "未设 DEPLOY_DIR 或 backups 目录不存在，跳过 B4/B5 产物核验"
  fi
done

echo "== B5 归档/异地面就绪度 =="
# crontab 中是否存在备份/异地/归档调度（只读 crontab -l）
if crontab -l 2>/dev/null | grep -qE "backup\.sh|backup-offsite\.sh|binlog-archive"; then
  pass "crontab 存在备份/异地调度行"
else
  fail "crontab 无 backup.sh / backup-offsite.sh / binlog-archive 调度行——备份与归档均未自动化"
fi
if [ -n "$DEPLOY_DIR" ]; then
  [ -f "$DEPLOY_DIR/secrets/offsite.env" ] \
    && pass "secrets/offsite.env 存在（异地目标已配置）" \
    || fail "secrets/offsite.env 缺失——异地目标未配置（阻塞项，属外部资源）"
  if ls "$DEPLOY_DIR"/backups/binlog-archive/*.binlog.gz >/dev/null 2>&1; then
    N=$(ls "$DEPLOY_DIR"/backups/binlog-archive/*.binlog.gz | wc -l | tr -d ' ')
    pass "本地 binlog 归档目录已有 ${N} 个 .binlog.gz"
  else
    fail "无本地 binlog 归档（backups/binlog-archive/ 不存在或为空）——binlog 副本为 0"
  fi
  OFF=$(ls "$DEPLOY_DIR"/backups/offsite-staging/*.age "$DEPLOY_DIR"/backups/offsite-staging/*.enc 2>/dev/null | wc -l | tr -d ' ')
  [ "${OFF:-0}" -gt 0 ] && warn "offsite-staging 遗留 $OFF 个未清理密文（KEEP_STAGE=1 演练残留？）"
fi

echo; echo "== 汇总: FAIL=$FAIL WARN=$WARN =="
[ "$FAIL" -gt 0 ] && exit 1 || exit 0
