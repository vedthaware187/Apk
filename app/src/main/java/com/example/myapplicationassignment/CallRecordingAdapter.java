package com.example.myapplicationassignment;

import android.media.MediaPlayer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.io.IOException;
import java.util.List;

public class CallRecordingAdapter extends RecyclerView.Adapter<CallRecordingAdapter.ViewHolder> {

    private final List<CallRecording> callRecordings;

    public CallRecordingAdapter(List<CallRecording> callRecordings) {
        this.callRecordings = callRecordings;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.call_recording_item, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CallRecording callRecording = callRecordings.get(position);
        
        // Set call type with emoji
        String callTypeText = getCallTypeWithEmoji(callRecording.getCallType());
        holder.callTypeTextView.setText(callTypeText);
        
        holder.phoneNumberTextView.setText(callRecording.getPhoneNumber());
        holder.startTimeTextView.setText(callRecording.getStartTime());
        holder.endTimeTextView.setText(callRecording.getEndTime());
        holder.durationTextView.setText(callRecording.getDuration());

        // Show play button only if audio recording exists
        if (callRecording.getFilePath() != null && !callRecording.getFilePath().isEmpty()) {
            holder.playButton.setVisibility(View.VISIBLE);
            holder.playButton.setOnClickListener(v -> {
                try {
                    MediaPlayer mediaPlayer = new MediaPlayer();
                    mediaPlayer.setDataSource(callRecording.getFilePath());
                    mediaPlayer.prepare();
                    mediaPlayer.start();
                    
                    // Set up completion listener to release resources
                    mediaPlayer.setOnCompletionListener(mp -> {
                        mp.release();
                    });
                    
                    // Set up error listener
                    mediaPlayer.setOnErrorListener((mp, what, extra) -> {
                        mp.release();
                        android.util.Log.e("CallRecordingAdapter", "MediaPlayer error: " + what + ", " + extra);
                        return true;
                    });
                    
                } catch (IOException e) {
                    android.util.Log.e("CallRecordingAdapter", "Error playing recording: " + e.getMessage());
                    e.printStackTrace();
                } catch (Exception e) {
                    android.util.Log.e("CallRecordingAdapter", "Unexpected error: " + e.getMessage());
                    e.printStackTrace();
                }
            });
        } else {
            holder.playButton.setVisibility(View.GONE);
        }
    }
    
    private String getCallTypeWithEmoji(String callType) {
        switch (callType) {
            case "Incoming":
                return "📞 Incoming";
            case "Outgoing":
                return "📤 Outgoing";
            case "Missed":
                return "❌ Missed";
            default:
                return "📱 " + callType;
        }
    }

    @Override
    public int getItemCount() {
        return callRecordings.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final TextView callTypeTextView;
        public final TextView phoneNumberTextView;
        public final TextView startTimeTextView;
        public final TextView endTimeTextView;
        public final TextView durationTextView;
        public final Button playButton;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            callTypeTextView = itemView.findViewById(R.id.call_type_text_view);
            phoneNumberTextView = itemView.findViewById(R.id.phone_number_text_view);
            startTimeTextView = itemView.findViewById(R.id.call_time_text_view);
            endTimeTextView = itemView.findViewById(R.id.end_time_text_view);
            durationTextView = itemView.findViewById(R.id.call_duration_text_view);
            playButton = itemView.findViewById(R.id.play_button);
        }
    }
}
