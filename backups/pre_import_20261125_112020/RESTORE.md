# 还原说明（导入翻车时用）

备份时间目录：本文件夹

## 方式 A：App 内导入（推荐）
1. 把 `bookkeeping_backup_pre_import.zip` 拷到手机
2. 打开记账 App → 分析页上方导入/导出 → 导入该 ZIP
3. 若导入是「合并」而非「覆盖」，更稳妥用方式 B

## 方式 B：ADB 整库覆盖（最干净）
在 Mac 上执行：

```bash
PKG=com.sym.bookkeeping
DEV=$(adb devices | awk 'NR==2{print $1}')
DIR="$(cd "$(dirname "$0")" && pwd)"
adb -s "$DEV" shell am force-stop "$PKG"
adb -s "$DEV" push "$DIR/raw/databases/bookkeeping.db" /data/local/tmp/bookkeeping.db
adb -s "$DEV" shell "run-as $PKG sh -c 'rm -f databases/bookkeeping.db-wal databases/bookkeeping.db-shm; cp /data/local/tmp/bookkeeping.db databases/bookkeeping.db; chmod 660 databases/bookkeeping.db'"
adb -s "$DEV" shell "run-as $PKG mkdir -p files/trade_charts"
for f in "$DIR"/raw/files/trade_charts/*.jpg; do
  name=$(basename "$f")
  adb -s "$DEV" push "$f" /data/local/tmp/"$name"
  adb -s "$DEV" shell "run-as $PKG sh -c 'cp /data/local/tmp/$name files/trade_charts/$name'"
done
adb -s "$DEV" shell am start -n "$PKG/.MainActivity"
```

桌面也有同名 ZIP 副本：
- `~/Desktop/bookkeeping_backup_pre_import_20261125.zip`（App 导入格式）
- `~/Desktop/bookkeeping_raw_pre_import_20261125.zip`（原始库+图）
