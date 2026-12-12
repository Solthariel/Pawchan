# mpv/libmpvkt JNI rules are supplied by video-ffmpeg/consumer-rules.pro.

# WorkManager persists this name; keep it stable across release updates.
-keepnames class com.solthariel.pawchan.ArchiveMediaWorker

# Номера строк в стеках отчётов о сбоях; читаются mapping.txt того же релиза (его сохраняет package-release).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
