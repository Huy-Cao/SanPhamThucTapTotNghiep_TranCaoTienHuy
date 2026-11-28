package com.example.appchamsocbenhnhan.core.platform;

public interface SpeechPort {

    boolean isAvailable();

    final class Result {

        public final String rawText;

        public final Float confidence;

        public Result(String rawText, Float confidence) {
            this.rawText = rawText;
            this.confidence = confidence;
        }

        public boolean hasText() {
            return rawText != null && !rawText.trim().isEmpty();
        }

        public boolean lowConfidence() {
            return confidence != null && confidence < 0.6f;
        }
    }

    void listen(Listener listener);

    interface Listener {
        void onResult(Result result);

        void onError(String reason);
    }
}
