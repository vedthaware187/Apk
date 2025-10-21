package com.example.myapplicationassignment;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class CallStateNotificationService extends Service {
    
    private static final String TAG = "CallStateNotification";
    private static final String CHANNEL_ID = "call_state_channel";
    private static final int NOTIFICATION_ID = 1;
    
    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (intent != null) {
                String callState = intent.getStringExtra("call_state");
                String phoneNumber = intent.getStringExtra("phone_number");
                String callType = intent.getStringExtra("call_type");
                
                if (callState != null) {
                    showCallStateNotification(callState, phoneNumber, callType);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onStartCommand: " + e.getMessage());
        }
        return START_NOT_STICKY; // Changed from START_STICKY to prevent crashes
    }
    
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
    
    private void createNotificationChannel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Call State Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                );
                channel.setDescription("Notifications for call state changes");
                channel.enableVibration(false);
                
                NotificationManager notificationManager = getSystemService(NotificationManager.class);
                if (notificationManager != null) {
                    notificationManager.createNotificationChannel(channel);
                    Log.d(TAG, "Notification channel created");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error creating notification channel: " + e.getMessage());
        }
    }
    
    private void showCallStateNotification(String callState, String phoneNumber, String callType) {
        try {
            String title;
            String content;
            int icon;
            
            switch (callState) {
                case "CALL_STATE_ACTIVE":
                    title = "Call Active";
                    content = "Call in progress with " + (phoneNumber != null ? phoneNumber : "Unknown");
                    icon = android.R.drawable.ic_menu_call;
                    break;
                case "CALL_STATE_RINGING":
                    title = "Incoming Call";
                    content = "Incoming call from " + (phoneNumber != null ? phoneNumber : "Unknown");
                    icon = android.R.drawable.ic_menu_call;
                    break;
                case "CALL_STATE_IDLE":
                    title = "Call Ended";
                    content = "Call has ended";
                    icon = android.R.drawable.ic_menu_call;
                    break;
                default:
                    title = "Call Status";
                    content = "Call state: " + callState;
                    icon = android.R.drawable.ic_menu_call;
                    break;
            }
            
            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(icon)
                    .setContentTitle(title)
                    .setContentText(content)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true);
            
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (notificationManager != null) {
                notificationManager.notify(NOTIFICATION_ID, builder.build());
                Log.d(TAG, "Notification shown: " + title + " - " + content);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error showing notification: " + e.getMessage());
        }
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        // Cancel notification when service is destroyed
        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancel(NOTIFICATION_ID);
    }
}
