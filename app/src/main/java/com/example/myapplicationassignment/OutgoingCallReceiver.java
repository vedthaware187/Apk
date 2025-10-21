package com.example.myapplicationassignment;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public class OutgoingCallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_NEW_OUTGOING_CALL.equals(intent.getAction())) {
            String phoneNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER);
            SharedPreferences prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE);
            prefs.edit().putString("outgoing_number", phoneNumber).apply();
        }
    }
}
