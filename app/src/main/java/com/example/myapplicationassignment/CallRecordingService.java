package com.example.myapplicationassignment;

import android.app.Service;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.IBinder;
import android.util.Log;

import java.io.IOException;

public class CallRecordingService extends Service {

    private static final String TAG = "CallRecordingService";
    private MediaRecorder mediaRecorder;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand called");
        if (intent != null) {
            String outputFilePath = intent.getStringExtra("output_file_path");
            Log.d(TAG, "Output file path: " + outputFilePath);
            if (outputFilePath != null) {
                startRecording(outputFilePath);
            } else {
                Log.e(TAG, "Output file path is null. Cannot start recording.");
            }
        } else {
            Log.e(TAG, "Intent is null. Cannot start recording.");
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopRecording();
    }

    private void startRecording(String outputFilePath) {
        Log.d(TAG, "startRecording() called with path: " + outputFilePath);
        try {
            mediaRecorder = new MediaRecorder();
            Log.d(TAG, "MediaRecorder created");
            
            // Try different audio sources in order of preference
            boolean audioSourceSet = false;
            
            // Try VOICE_CALL first (for actual call recording)
            try {
                mediaRecorder.setAudioSource(MediaRecorder.AudioSource.VOICE_CALL);
                Log.d(TAG, "Using VOICE_CALL audio source");
                audioSourceSet = true;
            } catch (Exception e) {
                Log.d(TAG, "VOICE_CALL not available: " + e.getMessage());
            }
            
            // Fallback to VOICE_DOWNLINK (call audio)
            if (!audioSourceSet) {
                try {
                    mediaRecorder.setAudioSource(MediaRecorder.AudioSource.VOICE_DOWNLINK);
                    Log.d(TAG, "Using VOICE_DOWNLINK audio source");
                    audioSourceSet = true;
                } catch (Exception e) {
                    Log.d(TAG, "VOICE_DOWNLINK not available: " + e.getMessage());
                }
            }
            
            // Final fallback to MIC
            if (!audioSourceSet) {
                mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                Log.d(TAG, "Using MIC audio source as final fallback");
            }
            
            // Use MP4 format for better compatibility
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            Log.d(TAG, "Output format set to MPEG_4");
            
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            Log.d(TAG, "Audio encoder set to AAC");
            
            mediaRecorder.setOutputFile(outputFilePath);
            Log.d(TAG, "Output file set to: " + outputFilePath);
            
            // Set reasonable audio settings
            mediaRecorder.setAudioEncodingBitRate(64000); // 64 kbps
            mediaRecorder.setAudioSamplingRate(16000);    // 16 kHz
            Log.d(TAG, "Audio settings configured");
            
            Log.d(TAG, "Preparing MediaRecorder...");
            mediaRecorder.prepare();
            Log.d(TAG, "MediaRecorder prepared successfully");
            
            Log.d(TAG, "Starting recording...");
            mediaRecorder.start();
            Log.d(TAG, "Recording started successfully at: " + outputFilePath);
            
        } catch (IOException e) {
            Log.e(TAG, "Failed to prepare or start recording", e);
        } catch (IllegalStateException e) {
            Log.e(TAG, "Illegal state while starting recording", e);
        } catch (Exception e) {
            Log.e(TAG, "Unexpected error while starting recording", e);
        }
    }

    private void stopRecording() {
        Log.d(TAG, "stopRecording() called");
        if (mediaRecorder != null) {
            try {
                Log.d(TAG, "Stopping MediaRecorder...");
                mediaRecorder.stop();
                Log.d(TAG, "MediaRecorder stopped successfully");
                
                Log.d(TAG, "Releasing MediaRecorder...");
                mediaRecorder.release();
                Log.d(TAG, "MediaRecorder released successfully");
                
                mediaRecorder = null;
                Log.d(TAG, "Recording stopped and resources released");
            } catch (RuntimeException e) {
                // Catches exceptions on stop, which can happen if the recording is too short
                Log.w(TAG, "RuntimeException while stopping recording. Might be normal.", e);
                mediaRecorder.release();
                mediaRecorder = null;
            }
        } else {
            Log.d(TAG, "MediaRecorder is null, nothing to stop");
        }
    }
}
