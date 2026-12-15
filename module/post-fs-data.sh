#!/system/bin/sh
# 部分机型（如小米）在 ODM/vendor 的高通音频配置里关闭了 concurrent_capture，
# 别的应用录音（如 Google 热词）时，DSP 唤醒（小爱同学）会被暂停。
# 开机时生成改好的副本并 bind mount 覆盖，系统分区本身不改。
# 关闭：在 /data/adb/multiassistant/ 下放一个 mic_share_off 文件（Multi Assistant 界面里的开关就是做这个），重启生效。
MODDIR=${0%/*}
CONF=/data/adb/multiassistant
OUT=$MODDIR/patched
LOG=$MODDIR/log.txt
: > $LOG
[ -f $CONF/mic_share_off ] && { echo "mic_share_off，跳过" >> $LOG; exit 0; }
rm -rf $OUT; mkdir -p $OUT
for F in /odm/etc/audio/*/resourcemanager_*.xml /vendor/etc/audio/*/resourcemanager_*.xml; do
  [ -f "$F" ] || continue
  grep -q 'concurrent_capture="false"' "$F" || continue
  N=$OUT/$(echo "$F" | tr '/' '_')
  sed 's#concurrent_capture="false"#concurrent_capture="true"#' "$F" > "$N"
  chmod 644 "$N"
  chcon "$(ls -Z "$F" | awk '{print $1}')" "$N"
  mount -o bind "$N" "$F" && echo "patched $F" >> $LOG
done
