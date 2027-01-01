package com.mediamis.messenger;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class MessagingService extends FirebaseMessagingService {
    private static final String CHANNEL_ID = "mediamis_calls";
    private static final int CALL_NOTIFICATION_ID = 8401;

    @Override public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        MainActivity.onNewFcmToken(this, token);
    }

    @Override public void onMessageReceived(@NonNull RemoteMessage message) {
        super.onMessageReceived(message);
        String type = message.getData().get("type");
        if (!"incoming_call".equals(type)) return;
        String callId = message.getData().get("call_id");
        if (callId == null || !callId.matches("[a-f0-9]{32}")) return;
        String caller = message.getData().getOrDefault("body", "Входящий звонок");
        boolean video = "video".equals(message.getData().get("kind"));
        showIncomingCall(callId, caller, video);
    }

    private void showIncomingCall(String callId, String caller, boolean video) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Входящие звонки", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Уведомления о входящих аудио- и видеозвонках MediaMIS");
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }

        Intent fullIntent = new Intent(this, IncomingCallActivity.class);
        fullIntent.putExtra("call_id", callId);
        fullIntent.putExtra("caller", caller);
        fullIntent.putExtra("video", video);
        fullIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent fullPending = PendingIntent.getActivity(this, callId.hashCode(), fullIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.putExtra("call_id", callId);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent openPending = PendingIntent.getActivity(this, callId.hashCode() + 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Входящий звонок MediaMIS")
            .setContentText(caller)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(true)
            .setFullScreenIntent(fullPending, true)
            .setContentIntent(openPending)
            .setVibrate(new long[]{0, 450, 250, 450})
            .setTimeoutAfter(60_000)
            .build();
        manager.notify(CALL_NOTIFICATION_ID, notification);
    }
}
