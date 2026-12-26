# R8 rules for Cloudflare Analytics Widget.
#
# Glance and WorkManager ship their own consumer rules. These rules cover the
# classes in this app that Android, Glance or WorkManager create by name.

# Glance stores the class name of each tap callback in the PendingIntent and
# creates the callback again with reflection when the card is tapped.
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    <init>();
}

# WorkManager creates RefreshWorker by class name from its database. The
# periodic 12-hour job and the one-shot jobs are both this class.
-keep class dev.parthsoni.cfwidget.data.RefreshWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# The app widget receiver is created by Android from the manifest.
-keep class dev.parthsoni.cfwidget.widget.CloudflareWidgetReceiver {
    <init>();
}
