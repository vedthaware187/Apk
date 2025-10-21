package com.example.myapplicationassignment;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private static final int PERMISSIONS_REQUEST_CODE = 123;
    private static final String TAG = "MainActivity";
    private static final String LOG_FILE_NAME = "call_logs.txt";
    private Button openSettingsButton;
    private TextView serviceStatusText;
    private RecyclerView callHistoryRecyclerView;
    private CallRecordingAdapter callRecordingAdapter;
    private final List<CallRecording> callRecordings = new ArrayList<>();
    private Switch recordCallsSwitch;
    private TextView noLogsText;
    private TextView callStateIndicator;
    private SharedPreferences sharedPreferences;
    private CallStateReceiver callStateReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        openSettingsButton = findViewById(R.id.open_settings_button);
        serviceStatusText = findViewById(R.id.service_status_text);
        callHistoryRecyclerView = findViewById(R.id.call_history_recycler_view);
        recordCallsSwitch = findViewById(R.id.record_calls_switch);
        noLogsText = findViewById(R.id.no_logs_text);
        callStateIndicator = findViewById(R.id.call_state_indicator);
        Button testCallStateButton = findViewById(R.id.test_call_state_button);

        sharedPreferences = getSharedPreferences("settings", MODE_PRIVATE);

        openSettingsButton.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(intent);
        });

        testCallStateButton.setOnClickListener(v -> {
            Log.d(TAG, "Test call state button clicked");
            checkCurrentCallState();
            Toast.makeText(this, "Call state checked", Toast.LENGTH_SHORT).show();
        });

        setupPermissions();
        setupRecyclerView();
        setupCallStateReceiver();
    }

    private void setupPermissions() {
        recordCallsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && !arePermissionsGranted()) {
                requestPermissions();
            }
            sharedPreferences.edit().putBoolean("record_calls", isChecked).apply();
        });

        if (!arePermissionsGranted()) {
            requestPermissions();
        }
    }

    private void setupRecyclerView() {
        callRecordingAdapter = new CallRecordingAdapter(callRecordings);
        callHistoryRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        callHistoryRecyclerView.setAdapter(callRecordingAdapter);
    }

    private void setupCallStateReceiver() {
        callStateReceiver = new CallStateReceiver();
        IntentFilter intentFilter = new IntentFilter("com.example.myapplicationassignment.CALL_STATE");
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                ContextCompat.registerReceiver(this, callStateReceiver, intentFilter, ContextCompat.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(callStateReceiver, intentFilter);
            }
            Log.d(TAG, "Call state receiver registered successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error registering call state receiver: " + e.getMessage());
        }
    }

    private void loadCallRecordings() {
        callRecordings.clear();
        File logFile = new File(getFilesDir(), LOG_FILE_NAME);
        if (logFile.exists()) {
            try (BufferedReader reader = new BufferedReader(new FileReader(logFile))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] parts = line.split(Pattern.quote("|"));
                    if (parts.length >= 6) { // Now includes optional file path
                        String filePath = (parts.length > 5) ? parts[5] : "";
                        callRecordings.add(new CallRecording(parts[0], parts[1], parts[2], parts[3], parts[4], filePath));
                    }
                }
                Collections.reverse(callRecordings); // Show most recent calls first
            } catch (IOException e) {
                Log.e(TAG, "Failed to read log file", e);
            }
        }
        callRecordingAdapter.notifyDataSetChanged();
        updateLogVisibility();
    }

    private void updateLogVisibility() {
        if (noLogsText == null) return;
        if (callRecordings.isEmpty()) {
            noLogsText.setVisibility(View.VISIBLE);
            callHistoryRecyclerView.setVisibility(View.GONE);
        } else {
            noLogsText.setVisibility(View.GONE);
            callHistoryRecyclerView.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI();
        loadCallRecordings();
        checkCurrentCallState();
    }
    
    private void checkCurrentCallState() {
        try {
            // Request current call state from the accessibility service
            Intent intent = new Intent("com.example.myapplicationassignment.REQUEST_CALL_STATE");
            sendBroadcast(intent);
            Log.d(TAG, "Requested current call state from accessibility service");
            
            // Also check directly using TelephonyManager as backup
            android.telephony.TelephonyManager telephonyManager = (android.telephony.TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (telephonyManager != null) {
                int currentState = telephonyManager.getCallState();
                Log.d(TAG, "Direct call state check: " + currentState);
                
                // Update UI directly if accessibility service doesn't respond
                String displayState = getDisplayState(getStateString(currentState));
                callStateIndicator.setText(displayState);
                
                int color;
                if (currentState == android.telephony.TelephonyManager.CALL_STATE_IDLE) {
                    color = android.R.color.holo_green_dark;
                } else if (currentState == android.telephony.TelephonyManager.CALL_STATE_RINGING) {
                    color = android.R.color.holo_orange_dark;
                } else { // CALL_STATE_OFFHOOK
                    color = android.R.color.holo_red_dark;
                }
                callStateIndicator.setTextColor(ContextCompat.getColor(this, color));
            }
        } catch (Exception e) {
            Log.e(TAG, "Error checking call state: " + e.getMessage());
        }
    }
    
    private String getStateString(int callState) {
        switch (callState) {
            case android.telephony.TelephonyManager.CALL_STATE_OFFHOOK:
                return "CALL_STATE_ACTIVE";
            case android.telephony.TelephonyManager.CALL_STATE_IDLE:
                return "CALL_STATE_IDLE";
            case android.telephony.TelephonyManager.CALL_STATE_RINGING:
                return "CALL_STATE_RINGING";
            default:
                return "UNKNOWN";
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (callStateReceiver != null) {
            unregisterReceiver(callStateReceiver);
        }
    }

    private void updateUI() {
        boolean serviceEnabled = isAccessibilityServiceEnabled();
        openSettingsButton.setVisibility(serviceEnabled ? View.GONE : View.VISIBLE);
        serviceStatusText.setVisibility(serviceEnabled ? View.VISIBLE : View.GONE);
        recordCallsSwitch.setVisibility(serviceEnabled ? View.VISIBLE : View.GONE);

        if (serviceEnabled) {
            boolean shouldRecord = sharedPreferences.getBoolean("record_calls", false);
            recordCallsSwitch.setChecked(shouldRecord);
        }
    }

    private boolean isAccessibilityServiceEnabled() {
        ComponentName serviceComponent = new ComponentName(this, CallStateAccessibilityService.class);
        String enabledServices = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return enabledServices != null && enabledServices.contains(serviceComponent.flattenToString());
    }

    private boolean arePermissionsGranted() {
        boolean basicPermissions = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.PROCESS_OUTGOING_CALLS) == PackageManager.PERMISSION_GRANTED;
        
        // For Android 13+ (API 33+), WRITE_EXTERNAL_STORAGE is not needed
        boolean storagePermission = true;
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.S_V2) {
            storagePermission = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
        
        // Check notification permission for Android 13+
        boolean notificationPermission = true;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        
        return basicPermissions && storagePermission && notificationPermission;
    }

    private void requestPermissions() {
        java.util.List<String> permissionsToRequest = new java.util.ArrayList<>();
        permissionsToRequest.add(Manifest.permission.READ_PHONE_STATE);
        permissionsToRequest.add(Manifest.permission.RECORD_AUDIO);
        permissionsToRequest.add(Manifest.permission.PROCESS_OUTGOING_CALLS);
        
        // Only request storage permission for older Android versions
        if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.S_V2) {
            permissionsToRequest.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        
        // Request notification permission for Android 13+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        
        ActivityCompat.requestPermissions(this, permissionsToRequest.toArray(new String[0]), PERMISSIONS_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            if (!arePermissionsGranted()) {
                Toast.makeText(this, "Permissions are required for full functionality.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private class CallStateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String state = intent.getStringExtra("state");
            Log.d(TAG, "Received broadcast with state: " + state);
            if (state != null) {
                String displayState = getDisplayState(state);
                callStateIndicator.setText(displayState);
                Log.d(TAG, "Updated UI to show state: " + displayState);
                
                int color;
                if (state.equals("CALL_STATE_IDLE")) {
                    color = android.R.color.holo_green_dark;
                    loadCallRecordings(); // Refresh logs when call ends
                } else if (state.equals("CALL_STATE_RINGING")) {
                    color = android.R.color.holo_orange_dark;
                } else { // CALL_STATE_ACTIVE
                    color = android.R.color.holo_red_dark;
                }
                callStateIndicator.setTextColor(ContextCompat.getColor(context, color));
            }
        }
    }
    
    private String getDisplayState(String state) {
        switch (state) {
            case "CALL_STATE_IDLE":
                return "IDLE";
            case "CALL_STATE_RINGING":
                return "RINGING";
            case "CALL_STATE_ACTIVE":
                return "ACTIVE";
            default:
                return state;
        }
    }
}
