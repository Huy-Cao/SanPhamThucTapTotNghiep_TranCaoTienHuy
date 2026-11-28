package com.example.appchamsocbenhnhan.ui.platform;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import com.example.appchamsocbenhnhan.core.platform.SpeechPort;

import java.util.ArrayList;

public class AndroidSpeechAdapter implements SpeechPort {

    private static final String LANG_VI = "vi-VN";

    private final Context context;
    private SpeechRecognizer recognizer;

    public AndroidSpeechAdapter(Context context) {
        this.context = context;
    }

    @Override
    public boolean isAvailable() {
        return SpeechRecognizer.isRecognitionAvailable(context);
    }

    @Override
    public void listen(Listener listener) {
        if (!isAvailable()) {
            listener.onError("Máy này không có sẵn bộ nhận dạng giọng nói. "
                    + "Bạn vẫn gõ tay được như bình thường.");
            return;
        }
        release();
        recognizer = SpeechRecognizer.createSpeechRecognizer(context);

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANG_VI);

        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);

        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onResults(Bundle results) {
                ArrayList<String> texts =
                        results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                float[] scores =
                        results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
                String best = texts == null || texts.isEmpty() ? null : texts.get(0);
                Float score = scores == null || scores.length == 0 ? null : scores[0];
                listener.onResult(new Result(best, score));
                release();
            }

            @Override
            public void onError(int error) {
                listener.onError(message(error));
                release();
            }

            @Override public void onReadyForSpeech(Bundle params) { }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });
        recognizer.startListening(intent);
    }

    public void release() {
        if (recognizer != null) {
            recognizer.destroy();
            recognizer = null;
        }
    }

    private static String message(int error) {
        switch (error) {
            case SpeechRecognizer.ERROR_AUDIO:
                return "Không thu được âm thanh. Hãy kiểm tra micro rồi thử lại.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                return "Ứng dụng chưa được cấp quyền dùng micro.";
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                return "Bộ nhận dạng cần mạng nhưng không kết nối được. Hãy gõ tay.";
            case SpeechRecognizer.ERROR_NO_MATCH:
                return "Không nghe rõ nội dung. Hãy đọc chậm và rõ hơn, hoặc gõ tay.";
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                return "Không nghe thấy gì. Hãy bấm rồi bắt đầu nói ngay.";
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                return "Bộ nhận dạng đang bận. Chờ một chút rồi thử lại.";
            default:
                return "Không nhận dạng được giọng nói. Bạn vẫn gõ tay được như bình thường.";
        }
    }
}
