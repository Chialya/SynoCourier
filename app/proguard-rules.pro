# WorkManager references worker classes by their stored class names.
# Keep the worker constructor and class name stable in R8-optimized releases.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keepnames class * extends androidx.work.ListenableWorker
