package com.example.myapplicationassignment;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Environment;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class CallStateAccessibilityService extends AccessibilityService {

    private static final String TAG = "CallStateAccessibility";
    private static final String LOG_FILE_NAME = "call_logs.txt";
    private TelephonyManager telephonyManager;
    private PhoneStateListener phoneStateListener;
    private SharedPreferences sharedPreferences;

    private int lastState = TelephonyManager.CALL_STATE_IDLE;
    private long callStartTime;
    private boolean isCallActive = false;
    private String phoneNumber;
    private String callType;
    private String recordingFilePath;
    private BroadcastReceiver callStateRequestReceiver;
    private android.os.Handler callStateCheckHandler;
    private Runnable callStateCheckRunnable;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            String packageName = event.getPackageName() != null ? event.getPackageName().toString() : "";
            String className = event.getClassName() != null ? event.getClassName().toString() : "";
            
            Log.d(TAG, "Window changed: " + packageName + " - " + className);
            
            if (packageName.contains("com.android.incallui") || 
                packageName.contains("com.android.phone") ||
                className.contains("InCallActivity") ||
                className.contains("CallActivity")) {
                
                Log.d(TAG, "Call UI detected: " + packageName + " - " + className);
                
                try {
                    if (telephonyManager != null && phoneStateListener != null) {
                        int currentState = telephonyManager.getCallState();
                        Log.d(TAG, "Force checking state due to UI change: " + currentState);
                        if (currentState != lastState) {
                            phoneStateListener.onCallStateChanged(currentState, phoneNumber);
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in UI state check: " + e.getMessage());
                }
            }
        }
    }
    

    @Override
    public void onInterrupt() {
        if (telephonyManager != null && phoneStateListener != null) {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (telephonyManager != null && phoneStateListener != null) {
            telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE);
        }
        if (callStateRequestReceiver != null) {
            try {
                unregisterReceiver(callStateRequestReceiver);
            } catch (Exception e) {
                Log.e(TAG, "Error code:unregistering broadcast receiver", e);
            }
        }
        
        if (callStateCheckHandler != null && callStateCheckRunnable != null) {
            callStateCheckHandler.removeCallbacks(callStateCheckRunnable);
            callStateCheckHandler = null;
            callStateCheckRunnable = null;
        }
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.d(TAG, "Accessibility Service Connected");
        sharedPreferences = getSharedPreferences("settings", MODE_PRIVATE);
        telephonyManager = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);

        if (telephonyManager == null) {
            Log.e(TAG, "TelephonyManager is not available");
            return;
        }
        
        int currentState = telephonyManager.getCallState();
        Log.d(TAG, "Initial call state: " + currentState);
        lastState = currentState;
        sendCallStateBroadcast(currentState);

        phoneStateListener = new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String number) {
                super.onCallStateChanged(state, number);
                
                Log.d(TAG, "Call state changed from " + lastState + " to " + state + ", number: " + number);
                
                sendCallStateBroadcast(state);
                // Send notification for call state changes
                try {
                    sendNotification(getStateString(state), phoneNumber, callType);
                } catch (Exception e) {
                    Log.e(TAG, "Notification error: " + e.getMessage());
                }
                boolean shouldRecordAudio = sharedPreferences.getBoolean("record_calls", false);

                switch (state) {
                    case TelephonyManager.CALL_STATE_RINGING:
                        isCallActive = false;
                        phoneNumber = number;
                        callType = "Incoming";
                        Log.d(TAG, "Incoming call from: " + phoneNumber);
                        break;
                        
                    case TelephonyManager.CALL_STATE_OFFHOOK:
                        if (!isCallActive) {
                            isCallActive = true;
                            callStartTime = System.currentTimeMillis();
                            if (lastState == TelephonyManager.CALL_STATE_RINGING) {
                                callType = "Incoming";
                            } else {
                                callType = "Outgoing";
                                phoneNumber = sharedPreferences.getString("outgoing_number", "Unknown");
                            }
                            Log.d(TAG, callType + " call started. Number: " + phoneNumber);
                            if (shouldRecordAudio) {
                                Log.d(TAG, "Recording is enabled, starting recording...");
                                startRecording();
                            } else {
                                Log.d(TAG, "Recording is disabled, skipping audio recording");
                            }
                        }
                        break;
                        
                    case TelephonyManager.CALL_STATE_IDLE:
                        if (isCallActive) {
                            isCallActive = false;
                            long callEndTime = System.currentTimeMillis();
                            long duration = (callEndTime - callStartTime) / 1000;
                            String loggedFilePath = shouldRecordAudio ? recordingFilePath : "";
                            logCall(callStartTime, callEndTime, duration, phoneNumber, callType, loggedFilePath);
                            Log.d(TAG, "Call ended. Duration: " + duration + "s");
                            if (shouldRecordAudio) {
                                stopService(new Intent(getApplicationContext(), CallRecordingService.class));
                                recordingFilePath = null;
                            }
                            phoneNumber = null;
                            callType = null;
                            sharedPreferences.edit().remove("outgoing_number").apply();
                        } else if (lastState == TelephonyManager.CALL_STATE_RINGING) {
                            long missedCallTime = System.currentTimeMillis();
                            logCall(missedCallTime, missedCallTime, 0, phoneNumber, "Missed", "");
                            Log.d(TAG, "Missed/Rejected call from: " + phoneNumber);
                        }
                        break;
                }
                
                lastState = state;
            }
        };
        telephonyManager.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE);
        
        callStateRequestReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if ("com.example.myapplicationassignment.REQUEST_CALL_STATE".equals(intent.getAction())) {
                    Log.d(TAG, "Received call state request, sending current state");
                    sendCallStateBroadcast(lastState);
                }
            }
        };
        
        IntentFilter filter = new IntentFilter("com.example.myapplicationassignment.REQUEST_CALL_STATE");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            registerReceiver(callStateRequestReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(callStateRequestReceiver, filter);
        }
        
        // Start periodic call state check
        startPeriodicCallStateCheck();
    }
    
    private void startPeriodicCallStateCheck() {
        try {
            callStateCheckHandler = new android.os.Handler(android.os.Looper.getMainLooper());
            callStateCheckRunnable = new Runnable() {
                @Override
                public void run() {
                    try {
                        if (telephonyManager != null && phoneStateListener != null) {
                            int currentState = telephonyManager.getCallState();
                            if (currentState != lastState) {
                                Log.d(TAG, "Periodic check detected state change: " + lastState + " -> " + currentState);
                                phoneStateListener.onCallStateChanged(currentState, phoneNumber);
                            }
                        }
                        
                        if (callStateCheckHandler != null) {
                            callStateCheckHandler.postDelayed(this, 5000); 
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error in periodic check: " + e.getMessage());
                    }
                }
            };
            callStateCheckHandler.post(callStateCheckRunnable);
        } catch (Exception e) {
            Log.e(TAG, "Error starting periodic check: " + e.getMessage());
        }
    }

    private void startRecording() {
        Log.d(TAG, "startRecording() called");
        try {
            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            Log.d(TAG, "Recording timestamp: " + timeStamp);
            
            File storageDir = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
            Log.d(TAG, "Storage directory: " + (storageDir != null ? storageDir.getAbsolutePath() : "null"));
            
            if (storageDir != null) {
                if (!storageDir.exists()) {
                    boolean created = storageDir.mkdirs();
                    Log.d(TAG, "Directory created: " + created);
                    if (!created) {
                        Log.e(TAG, "Failed to create storage directory");
                        recordingFilePath = null;
                        return;
                    }
                }
                
                recordingFilePath = storageDir.getAbsolutePath() + File.separator + "REC-" + timeStamp + ".mp4";
                Log.d(TAG, "Recording file path: " + recordingFilePath);
                
                Intent intent = new Intent(getApplicationContext(), CallRecordingService.class);
                intent.putExtra("output_file_path", recordingFilePath);
                startService(intent);
                Log.d(TAG, "Recording service started. File: " + recordingFilePath);
            } else {
                Log.d(TAG, "External storage not available, using internal storage");
                File internalDir = new File(getFilesDir(), "recordings");
                if (!internalDir.exists()) {
                    boolean created = internalDir.mkdirs();
                    Log.d(TAG, "Internal directory created: " + created);
                }
                recordingFilePath = internalDir.getAbsolutePath() + File.separator + "REC-" + timeStamp + ".mp4";
                Log.d(TAG, "Internal recording file path: " + recordingFilePath);
                
                Intent intent = new Intent(getApplicationContext(), CallRecordingService.class);
                intent.putExtra("output_file_path", recordingFilePath);
                startService(intent);
                Log.d(TAG, "Recording service started with internal storage. File: " + recordingFilePath);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to start recording", e);
            recordingFilePath = null;
        }
    }

    private void logCall(long startTime, long endTime, long duration, String number, String type, String filePath) {
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm:ss a", Locale.getDefault());
        String finalFilePath = (filePath == null) ? "" : filePath;
        String logEntry = sdf.format(new Date(startTime)) + "|" + sdf.format(new Date(endTime)) + "|" + duration + "s|" + (number != null ? number : "Unknown") + "|" + (type != null ? type : "Unknown") + "|" + finalFilePath + "\n";
        File logFile = new File(getFilesDir(), LOG_FILE_NAME);
        try (FileWriter writer = new FileWriter(logFile, true)) {
            writer.append(logEntry);
        } catch (IOException e) {
            Log.e(TAG, "Failed to write to log file", e);
        }
    }

    private String getStateString(int callState) {
        switch (callState) {
            case TelephonyManager.CALL_STATE_OFFHOOK:
                return "CALL_STATE_ACTIVE";
            case TelephonyManager.CALL_STATE_IDLE:
                return "CALL_STATE_IDLE";
            case TelephonyManager.CALL_STATE_RINGING:
                return "CALL_STATE_RINGING";
            default:
                return "UNKNOWN";
        }
    }

    private void sendNotification(String state, String number, String type) {
        // TODO: Implement notification logic
        Log.d(TAG, "Notification: " + state + " - " + number + " - " + type);
    }

    private void sendCallStateBroadcast(int callState) {
        String stateString = getStateString(callState);
        if (stateString.equals("UNKNOWN")) {
            return; // Don't broadcast unknown states
        }
        Intent intent = new Intent("com.example.myapplicationassignment.CALL_STATE");
        intent.putExtra("state", stateString);
        sendBroadcast(intent);
        Log.d(TAG, "Broadcast sent with state: " + stateString);
    }
}
