# WorkManager stores worker class names in its persistent database.
# Keep worker classes and their constructors stable across optimized releases.
-keep class * extends androidx.work.ListenableWorker {
    <init>(...);
}
