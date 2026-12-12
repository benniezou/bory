#!/usr/bin/env bash
# =====================================================================
# Q043 / BORY-12-0092 binlog 本地归档 + 异地外送（幂等草案）
# 状态: 草案——未装 crontab、未接生产调度；经运维授权后建议复制到
#       $DEPLOY_DIR/scripts/binlog-archive.sh 落地（deploy 树不在 git 内）。
# 用途: 把 mysql 容器 datadir 内的 binlog 整文件增量归档到
#       $DEPLOY_DIR/backups/binlog-archive/（gzip + 双 sha256 + manifest），
#       再复用 backup-offsite.sh 同款密钥/通道把密文送异地。
#       目标是让 PITR 链在"主机损坏"场景下仍可重建：
#       异地 dump(.sql.gz) + 异地 binlog 归档(.binlog.gz) + 锚点(.binlog-position)。
# 对生产实例: 只读（SELECT/SHOW + cat/stat/sha256sum 读文件）。
#       不 FLUSH、不 PURGE、不改任何 mysqld 变量；DO_FLUSH=1 分支默认关闭，
#       且 FLUSH BINARY LOGS 属写操作（轮转），仅在维护窗口授权后使用。
# 幂等: manifest 已记录且本地 .gz+sha 复核通过的文件直接跳过；
#       半途文件走 *.part → mv 原子落盘；重复执行无副作用。
# 退出码: 0=本轮归档全部成功 1=存在失败 2=前置缺失（docker/目录/密钥）
# 用法:   DEPLOY_DIR=/Users/xxx/bory/deploy bash binlog-archive.sh
#         环境变量: CONTAINER(mysql) ARCHIVE_RETAIN_DAYS(35) UPLOAD(1)
#                   DO_FLUSH(0) KEEP_PART(0) ONLY(regex，演练用)
#                   ARCHIVE_DIR(默认 $DEPLOY_DIR/backups/binlog-archive)
# =====================================================================
set -uo pipefail

DEPLOY_DIR="${DEPLOY_DIR:?需要 DEPLOY_DIR（指向部署树根，含 backups/ 与 secrets/）}"
CONTAINER="${CONTAINER:-mysql}"
OUT_DIR="$DEPLOY_DIR/backups"
ARCHIVE_DIR="${ARCHIVE_DIR:-$OUT_DIR/binlog-archive}"
MANIFEST="$ARCHIVE_DIR/manifest.tsv"
RETAIN_DAYS="${ARCHIVE_RETAIN_DAYS:-35}"   # 覆盖 binlog 30d 过期窗口 + 5d 余量
UPLOAD="${UPLOAD:-1}"
DO_FLUSH="${DO_FLUSH:-0}"
CONF="$DEPLOY_DIR/secrets/offsite.env"
KEY_DEFAULT="$DEPLOY_DIR/secrets/offsite.key"
[ -d "$OUT_DIR" ] || { echo "backups 目录不存在：$OUT_DIR"; exit 2; }
mkdir -p "$ARCHIVE_DIR"; chmod 700 "$ARCHIVE_DIR"
command -v docker >/dev/null 2>&1 || { echo "docker 不可用"; exit 2; }
docker inspect "$CONTAINER" >/dev/null 2>&1 || { echo "容器 $CONTAINER 不存在"; exit 2; }

FAIL=0
log(){ printf '[%s] %s\n' "$(date '+%F %T')" "$*"; }
q(){ docker exec "$CONTAINER" sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -e "'"$1"'"' 2>/dev/null; }

# ---- 0.（可选，默认关闭）维护窗口内轮转，切断"当前正在写的文件"依赖 ----
if [ "$DO_FLUSH" = "1" ]; then
  log "DO_FLUSH=1：执行 FLUSH BINARY LOGS（写操作，仅维护窗口授权后使用）"
  q "FLUSH BINARY LOGS;" || { log "FLUSH 失败"; exit 1; }
fi

# ---- 1. 枚举现存 binlog（只读 SHOW）----
BINLOG_DIR="$(q "SELECT @@log_bin_basename;" | sed 's|/[^/]*$||')"
[ -n "$BINLOG_DIR" ] || { log "取不到 @@log_bin_basename"; exit 2; }
FILES=()
while IFS= read -r line; do FILES+=("$line"); done < <(q "SHOW BINARY LOGS;" | awk '{print $1}')
ALL_FILES=(${FILES[@]+"${FILES[@]}"})
# ONLY=<regex>：演练/排障时只处理匹配的文件（如 ONLY='binlog\.000036$'）
if [ -n "${ONLY:-}" ]; then
  FILTERED=(); for f in ${FILES[@]+"${FILES[@]}"}; do [[ "$f" =~ $ONLY ]] && FILTERED+=("$f"); done
  FILES=(${FILTERED[@]+"${FILTERED[@]}"})
fi
[ "${#FILES[@]}" -gt 0 ] || { log "无 binlog 文件（log_bin 关闭？）"; exit 1; }
log "现存 ${#FILES[@]} 个文件，目录 $BINLOG_DIR"

# ---- 2. 锚点连续性检查：归档集必须能接上最新备份起点 ----
LATEST_POS="$(ls -t "$OUT_DIR"/*.binlog-position 2>/dev/null | head -1 || true)"
if [ -n "$LATEST_POS" ]; then
  ANCHOR="$(sed -n "s/.*LOG_FILE='\([^']*\)'.*/\1/p" "$LATEST_POS" | head -1)"
  if ! printf '%s\n' ${ALL_FILES[@]+"${ALL_FILES[@]}"} | grep -qx "$ANCHOR"; then
    log "WARN: 最新备份锚点 $ANCHOR 已被 purge；本次归档只能覆盖现存文件，PITR 需先重做备份"
  fi
fi
# manifest 中最大序号与现存最小序号之间若有缺口，说明有文件在归档前就被清了
if [ -f "$MANIFEST" ]; then
  LAST_DONE="$(awk -F'\t' '$1!~/^#/{m=$1} END{print m}' "$MANIFEST")"
  if [ -n "$LAST_DONE" ]; then
    n_last="${LAST_DONE##*.}"; n_first="${ALL_FILES[0]##*.}"
    [ "$n_first" -gt $((10#$n_last + 1)) ] && \
      log "WARN: 归档缺口 binlog.$((n_last+1)) .. $((n_first-1))（purge 早于归档，链已断）"
  fi
fi

# ---- 3. 增量归档：未入 manifest 的文件逐个 cat → 校验 → gzip ----
touch "$MANIFEST"; chmod 600 "$MANIFEST"
for f in "${FILES[@]}"; do
  # 已归档且本地复核通过 → 跳过（幂等）
  if awk -F'\t' -v k="$f" '$1==k && $2=="OK"{found=1} END{exit !found}' "$MANIFEST"; then
    if [ -f "$ARCHIVE_DIR/$f.binlog.gz" ] && \
       [ "$(sha256sum "$ARCHIVE_DIR/$f.binlog.gz" | awk '{print $1}')" = \
         "$(awk -F'\t' -v k="$f" '$1==k{print $6}' "$MANIFEST" | head -1)" ]; then
      continue
    fi
    log "WARN: $f 在 manifest 但本地 .gz 缺失/失配，重新归档"
  fi
  SRC="$BINLOG_DIR/$f"
  RAW_SHA="$(docker exec "$CONTAINER" sha256sum "$SRC" 2>/dev/null | awk '{print $1}')"
  RAW_SIZE="$(docker exec "$CONTAINER" stat -c %s "$SRC" 2>/dev/null)"
  [ -n "$RAW_SHA" ] || { log "FAIL: 读不到 $SRC"; FAIL=1; continue; }
  TMP="$ARCHIVE_DIR/$f.binlog.gz.part"
  if ! docker exec "$CONTAINER" cat "$SRC" 2>/dev/null | tee >(sha256sum | awk '{print $1}' > "$TMP.sha") | gzip -6 > "$TMP"; then
    log "FAIL: 传输 $f 中断"; rm -f "$TMP" "$TMP.sha"; FAIL=1; continue
  fi
  GOT_SHA="$(cat "$TMP.sha"; rm -f "$TMP.sha")"
  [ "$GOT_SHA" = "$RAW_SHA" ] || { log "FAIL: $f 传输 sha256 不匹配（源端在写？稍后重试）"; rm -f "$TMP"; FAIL=1; continue; }
  mv "$TMP" "$ARCHIVE_DIR/$f.binlog.gz"; chmod 600 "$ARCHIVE_DIR/$f.binlog.gz"
  GZ_SHA="$(sha256sum "$ARCHIVE_DIR/$f.binlog.gz" | awk '{print $1}')"
  GZ_SIZE="$(stat -c %s "$ARCHIVE_DIR/$f.binlog.gz" 2>/dev/null || stat -f %z "$ARCHIVE_DIR/$f.binlog.gz")"
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$f" "OK" "$RAW_SIZE" "$RAW_SHA" "$GZ_SIZE" "$GZ_SHA" "$(date '+%F %T')" >> "$MANIFEST"
  log "归档 $f：$((RAW_SIZE/1024))KB → $((GZ_SIZE/1024))KB"
done

# ---- 4.（可选）异地上传：与 backup-offsite.sh 同款 age/openssl + rclone/rsync ----
if [ "$UPLOAD" = "1" ]; then
  # shellcheck disable=SC1090
  [ -f "$CONF" ] && . "$CONF"
  CRYPT=""; KEY="${OPENSSL_KEY_FILE:-$KEY_DEFAULT}"
  if command -v age >/dev/null 2>&1 && [ -n "${AGE_RECIPIENTS_FILE:-}" ] && [ -f "${AGE_RECIPIENTS_FILE:-/nonexistent}" ]; then CRYPT="age"
  elif [ -f "$KEY" ]; then CRYPT="openssl"
  else log "SKIP 上传：既无 age 收件人也无 openssl 密钥（先跑 backup-offsite.sh --init-key）"; FAIL=1
  fi
  for gz in "$ARCHIVE_DIR"/*.binlog.gz; do
    [ -e "$gz" ] || continue
    b="$(basename "$gz")"
    case "$CRYPT" in
      age)     CIPHER="$ARCHIVE_DIR/$b.age"     ;;
      openssl) CIPHER="$ARCHIVE_DIR/$b.enc"     ;;
    esac
    if [ ! -f "$CIPHER" ]; then
      if [ "$CRYPT" = age ]; then age --encrypt -R "$AGE_RECIPIENTS_FILE" -o "$CIPHER" "$gz"
      else openssl enc -aes-256-cbc -pbkdf2 -iter 200000 -pass "file:$KEY" -in "$gz" -out "$CIPHER"; fi
      chmod 600 "$CIPHER"
    fi
    if [ -n "${OFFSITE_RCLONE_REMOTE:-}" ] && command -v rclone >/dev/null 2>&1; then
      rclone copyto "$CIPHER" "$OFFSITE_RCLONE_REMOTE/binlogs/$b.$CRYPT" && \
      rclone copyto "$MANIFEST" "$OFFSITE_RCLONE_REMOTE/binlogs/manifest.tsv" || { log "FAIL: rclone $b"; FAIL=1; }
    elif [ -n "${OFFSITE_RSYNC_TARGET:-}" ]; then
      rsync -a --partial "$CIPHER" "$MANIFEST" "$OFFSITE_RSYNC_TARGET/binlogs/" || { log "FAIL: rsync $b"; FAIL=1; }
    else
      log "SKIP 上传：OFFSITE_RCLONE_REMOTE / OFFSITE_RSYNC_TARGET 均未配置（阻塞项）"; FAIL=1
    fi
  done
fi

# ---- 5. 本地归档保留：仅清理"已成功外送"的旧文件（有密文在盘即视为已外送）----
find "$ARCHIVE_DIR" -name "*.binlog.gz" -type f -mtime +"$RETAIN_DAYS" | while read -r old; do
  b="$(basename "$old")"
  if ls "$ARCHIVE_DIR/$b".{age,enc} >/dev/null 2>&1; then
    rm -f "$old" "$ARCHIVE_DIR/$b".age "$ARCHIVE_DIR/$b".enc
    log "清理过期已外送归档 $b"
  else
    log "保留 $b：未见外送密文，不删"
  fi
done

log "本轮结束 FAIL=$FAIL"
[ "$FAIL" -gt 0 ] && exit 1 || exit 0
