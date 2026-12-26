# Keep zero-argument ActionCallback implementations invoked via reflection by Glance.
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
-keep class com.attendx.nova.widget.** { *; }
