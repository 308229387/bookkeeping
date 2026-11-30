#!/bin/sh
# Pull the bookkeeping app database from the connected phone and write a
# checkpointed snapshot under backups/YYYYMMDD_HHMM/.
set -eu

PKG=com.sym.bookkeeping
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
STAMP="$(TZ=Asia/Shanghai date +%Y%m%d_%H%M)"
DAY="$(TZ=Asia/Shanghai date +%Y-%m-%d)"
DEST="$ROOT/backups/$STAMP"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

DEV="${1:-}"
if [ -z "$DEV" ]; then
  DEV="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
fi
if [ -z "$DEV" ]; then
  echo "没有连上手机，本次未备份" >&2
  exit 1
fi

mkdir -p "$DEST/files"
adb -s "$DEV" exec-out run-as "$PKG" cat databases/bookkeeping.db > "$TMP/bookkeeping.db"
adb -s "$DEV" exec-out run-as "$PKG" cat databases/bookkeeping.db-wal > "$TMP/bookkeeping.db-wal" 2>/dev/null || true
adb -s "$DEV" exec-out run-as "$PKG" cat databases/bookkeeping.db-shm > "$TMP/bookkeeping.db-shm" 2>/dev/null || true
if [ ! -s "$TMP/bookkeeping.db-wal" ]; then
  rm -f "$TMP/bookkeeping.db-wal" "$TMP/bookkeeping.db-shm"
fi
sqlite3 "$TMP/bookkeeping.db" "PRAGMA wal_checkpoint(TRUNCATE);"
cp "$TMP/bookkeeping.db" "$DEST/bookkeeping.db"
rm -f "$DEST/bookkeeping.db-wal" "$DEST/bookkeeping.db-shm"

adb -s "$DEV" exec-out run-as "$PKG" tar -c -C files trade_charts > "$TMP/charts.tar" 2>/dev/null || true
if [ -s "$TMP/charts.tar" ]; then
  tar -xf "$TMP/charts.tar" -C "$DEST/files"
fi

printf '%s\n%s\n' "$DAY" "$DEST" > "$ROOT/backups/LAST_BACKUP.txt"
echo "已备份 $DEST"
sqlite3 "$DEST/bookkeeping.db" "PRAGMA user_version; SELECT 'trades', COUNT(*) FROM trade_records; SELECT 'dragons', COUNT(*) FROM dragon_leader_days; SELECT 'reviews', COUNT(*) FROM review_logs;"
rm -f "$DEST/bookkeeping.db-wal" "$DEST/bookkeeping.db-shm"
