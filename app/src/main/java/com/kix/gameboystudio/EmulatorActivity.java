package com.kix.gameboystudio;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class EmulatorActivity extends Activity {
    private static final int SCREEN_WIDTH = 160;
    private static final int SCREEN_HEIGHT = 144;
    private static final int AUDIO_SAMPLE_RATE = 44100;
    private static final int AUDIO_SAMPLES_PER_FRAME = 1476;
    private static final long FRAME_PERIOD_NANOS = 16_742_706L;

    private static final int JOY_A = 0x01;
    private static final int JOY_B = 0x02;
    private static final int JOY_SELECT = 0x04;
    private static final int JOY_START = 0x08;
    private static final int JOY_RIGHT = 0x10;
    private static final int JOY_LEFT = 0x20;
    private static final int JOY_UP = 0x40;
    private static final int JOY_DOWN = 0x80;

    private static final boolean NATIVE_AVAILABLE;
    static {
        boolean loaded;
        try {
            System.loadLibrary("kixgb");
            loaded = true;
        } catch (Throwable error) {
            loaded = false;
        }
        NATIVE_AVAILABLE = loaded;
    }

    private static native int nativeLoad(byte[] rom);
    private static native boolean nativeRunFrame(int[] pixels, short[] audioSamples);
    private static native void nativeSetJoypad(int pressed);
    private static native void nativeReset();
    private static native String nativeTitle();
    private static native String nativeError();
    private static native byte[] nativeExportSave();
    private static native void nativeImportSave(byte[] save);
    private static native void nativeShutdown();

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int[] pixels = new int[SCREEN_WIDTH * SCREEN_HEIGHT];
    private Bitmap bitmap;
    private ScreenView screenView;
    private TextView titleText;
    private TextView stateText;
    private TextView soundButton;
    private AudioTrack audioTrack;
    private final short[] audioFrame = new short[AUDIO_SAMPLES_PER_FRAME];
    private boolean soundEnabled = true;
    private long nextFrameNanos;
    private boolean running = false;
    private boolean loaded = false;
    private boolean destroyed = false;
    private int pressedButtons = 0;
    private String romTitle = "Game Boy";

    private final Runnable frameLoop = new Runnable() {
        @Override public void run() {
            if (!running || !loaded || destroyed) return;
            short[] pcm = audioFrame;
            if (nativeRunFrame(pixels, pcm)) {
                if (soundEnabled && audioTrack != null) writeAudioFrame(pcm);
                bitmap.setPixels(pixels, 0, SCREEN_WIDTH, 0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
                screenView.postInvalidateOnAnimation();
                long now = System.nanoTime();
                long nextDeadline = nextFrameNanos + FRAME_PERIOD_NANOS;
                long delayNanos = nextDeadline - now;
                if (delayNanos < 0) {
                    nextFrameNanos = now;
                    delayNanos = FRAME_PERIOD_NANOS;
                } else {
                    nextFrameNanos = nextDeadline;
                }
                handler.postDelayed(this, delayNanos / 1000000L);
            } else {
                running = false;
                stateText.setText(nativeError());
                Toast.makeText(EmulatorActivity.this, "Emulation stopped", Toast.LENGTH_LONG).show();
            }
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window window = getWindow();
        window.setStatusBarColor(0xFF080B10);
        window.setNavigationBarColor(0xFF080B10);
        window.getDecorView().setSystemUiVisibility(0);

        bitmap = Bitmap.createBitmap(SCREEN_WIDTH, SCREEN_HEIGHT, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFFE0F8D0);

        if (!NATIVE_AVAILABLE) {
            showFatal("The embedded Game Boy engine could not be loaded. This APK may be missing the native library for this CPU architecture.");
            return;
        }

        Uri romUri = getIntent().getData();
        String romPath = getIntent().getStringExtra("rom_path");
        if (romUri == null && (romPath == null || romPath.isEmpty())) {
            showFatal("No ROM file was provided.");
            return;
        }

        try {
            byte[] rom = romPath != null && !romPath.isEmpty()
                    ? readFile(new File(romPath))
                    : readUri(romUri);
            int result = nativeLoad(rom);
            if (result != 0) {
                showFatal(nativeError());
                nativeShutdown();
                return;
            }
            loaded = true;
            initializeAudio();
            romTitle = nativeTitle();
            if (romTitle == null || romTitle.trim().isEmpty()) romTitle = "Game Boy";
            importBatteryRam();
            buildInterface();
        } catch (Exception error) {
            showFatal("Unable to open ROM: " + error.getMessage());
        }
    }

    private void buildInterface() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF10141D);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(7), dp(12), dp(7));
        top.setBackgroundColor(0xFF080B10);

        TextView back = text("‹", 30, 0xFFE8ECF5, true);
        back.setGravity(Gravity.CENTER);
        top.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));
        back.setOnClickListener(v -> finish());

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(8), 0, 0, 0);
        titleText = text(romTitle, 14, 0xFFFFFFFF, true);
        stateText = text("PEANUT-GB  ·  DMG", 10, 0xFF8CA2B8, false);
        labels.addView(titleText);
        labels.addView(stateText);
        top.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));

        TextView reset = text("RESET", 11, 0xFF9BE7BD, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(dp(10), dp(8), dp(10), dp(8));
        top.addView(reset);
        reset.setOnClickListener(v -> {
            nativeReset();
            stateText.setText("RESET");
        });
        root.addView(top);

        screenView = new ScreenView();
        root.addView(screenView, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(dp(10), dp(10), dp(10), dp(12));
        controls.setBackgroundColor(0xFF0B0F16);

        LinearLayout dpad = new LinearLayout(this);
        dpad.setOrientation(LinearLayout.VERTICAL);
        dpad.setGravity(Gravity.CENTER);
        dpad.addView(makeButton("▲", JOY_UP, 52));
        LinearLayout horizontal = new LinearLayout(this);
        horizontal.setGravity(Gravity.CENTER);
        horizontal.addView(makeButton("◀", JOY_LEFT, 52));
        View gap = new View(this);
        horizontal.addView(gap, new LinearLayout.LayoutParams(dp(8), dp(8)));
        horizontal.addView(makeButton("▶", JOY_RIGHT, 52));
        dpad.addView(horizontal);
        dpad.addView(makeButton("▼", JOY_DOWN, 52));
        controls.addView(dpad, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout actionControls = new LinearLayout(this);
        actionControls.setOrientation(LinearLayout.VERTICAL);
        actionControls.setGravity(Gravity.CENTER);
        LinearLayout ab = new LinearLayout(this);
        ab.setGravity(Gravity.CENTER);
        ab.addView(makeButton("B", JOY_B, 62));
        View abGap = new View(this);
        ab.addView(abGap, new LinearLayout.LayoutParams(dp(12), dp(10)));
        ab.addView(makeButton("A", JOY_A, 62));
        actionControls.addView(ab);

        LinearLayout startSelect = new LinearLayout(this);
        startSelect.setGravity(Gravity.CENTER);
        TextView select = makeSmallButton("SELECT", JOY_SELECT);
        TextView start = makeSmallButton("START", JOY_START);
        startSelect.addView(select);
        View ssGap = new View(this);
        startSelect.addView(ssGap, new LinearLayout.LayoutParams(dp(8), dp(8)));
        startSelect.addView(start);
        actionControls.addView(startSelect);
        controls.addView(actionControls, new LinearLayout.LayoutParams(0, -2, 1));

        root.addView(controls, new LinearLayout.LayoutParams(-1, dp(174)));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setPadding(dp(8), dp(5), dp(8), dp(7));
        bottom.setBackgroundColor(0xFF080B10);
        TextView pause = text("PAUSE", 10, 0xFFB7C5D7, true);
        pause.setGravity(Gravity.CENTER);
        pause.setPadding(dp(16), dp(8), dp(16), dp(8));
        bottom.addView(pause);
        pause.setOnClickListener(v -> {
            running = !running;
            pause.setText(running ? "PAUSE" : "RESUME");
            stateText.setText(running ? "RUNNING  ·  DMG + APU" : "PAUSED");
            if (running) scheduleFrames();
            else handler.removeCallbacks(frameLoop);
        });

        soundButton = text(soundEnabled ? "SOUND ON" : "SOUND OFF", 10,
                soundEnabled ? 0xFF9BE7BD : 0xFFB7C5D7, true);
        soundButton.setGravity(Gravity.CENTER);
        soundButton.setPadding(dp(10), dp(8), dp(10), dp(8));
        bottom.addView(soundButton);
        soundButton.setOnClickListener(v -> toggleSound());

        TextView about = text("KIX GAME BOY STUDIO", 9, 0xFF536477, true);
        about.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams aboutParams = new LinearLayout.LayoutParams(0, -2, 1);
        bottom.addView(about, aboutParams);
        root.addView(bottom);

        setContentView(root);
    }

    private TextView makeButton(String caption, int button, int size) {
        TextView view = text(caption, 20, 0xFFE8F4E1, true);
        view.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        shape.setColor(0xFF263342);
        shape.setStroke(dp(1), 0xFF53677C);
        view.setBackground(shape);
        view.setElevation(dp(2));
        view.setOnTouchListener((v, event) -> handleButtonTouch(button, event));
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return view;
    }

    private TextView makeSmallButton(String caption, int button) {
        TextView view = text(caption, 9, 0xFFCCD7E4, true);
        view.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(0xFF263342);
        shape.setCornerRadius(dp(12));
        shape.setStroke(dp(1), 0xFF53677C);
        view.setBackground(shape);
        view.setPadding(dp(12), dp(9), dp(12), dp(9));
        view.setOnTouchListener((v, event) -> handleButtonTouch(button, event));
        return view;
    }

    private boolean handleButtonTouch(int button, MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            pressedButtons |= button;
            nativeSetJoypad(pressedButtons);
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
            pressedButtons &= ~button;
            nativeSetJoypad(pressedButtons);
            return true;
        }
        return true;
    }

    private void initializeAudio() {
        try {
            int minimum = AudioTrack.getMinBufferSize(AUDIO_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
            if (minimum <= 0) throw new IllegalStateException("Android rejected 44.1 kHz stereo audio");
            int bufferBytes = Math.max(minimum, audioFrame.length * 2 * 4);
            AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setSampleRate(AUDIO_SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build();
            audioTrack = new AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(bufferBytes)
                    .build();
            if (audioTrack.getState() != AudioTrack.STATE_INITIALIZED)
                throw new IllegalStateException("AudioTrack initialization failed");
            audioTrack.setVolume(0.78f);
            audioTrack.play();
            soundEnabled = true;
        } catch (Throwable error) {
            soundEnabled = false;
            if (audioTrack != null) {
                try { audioTrack.release(); } catch (Exception ignored) { }
                audioTrack = null;
            }
            Toast.makeText(this, "Game Boy sound unavailable: " + error.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
        updateSoundButton();
    }

    private void writeAudioFrame(short[] samples) {
        if (audioTrack == null || !soundEnabled) return;
        int offset = 0;
        int attempts = 0;
        while (offset < samples.length && attempts++ < 4) {
            int written = audioTrack.write(samples, offset, samples.length - offset,
                    AudioTrack.WRITE_NON_BLOCKING);
            if (written <= 0) break;
            offset += written;
        }
    }

    private void toggleSound() {
        if (audioTrack == null) {
            Toast.makeText(this, "Audio output is unavailable on this device", Toast.LENGTH_SHORT).show();
            return;
        }
        soundEnabled = !soundEnabled;
        try {
            if (soundEnabled) audioTrack.play();
            else {
                audioTrack.pause();
                audioTrack.flush();
            }
        } catch (IllegalStateException error) {
            soundEnabled = false;
        }
        updateSoundButton();
    }

    private void updateSoundButton() {
        if (soundButton == null) return;
        soundButton.setText(soundEnabled ? "SOUND ON" : "SOUND OFF");
        soundButton.setTextColor(soundEnabled ? 0xFF9BE7BD : 0xFFB7C5D7);
    }

    private void scheduleFrames() {
        handler.removeCallbacks(frameLoop);
        nextFrameNanos = System.nanoTime();
        running = true;
        handler.post(frameLoop);
    }

    private void importBatteryRam() {
        try {
            File file = saveFile();
            if (!file.exists()) return;
            byte[] bytes = readFile(file);
            nativeImportSave(bytes);
            stateText.setText("SAVE DATA LOADED  ·  DMG");
        } catch (Exception error) {
            stateText.setText("SAVE DATA NOT LOADED");
        }
    }

    private void exportBatteryRam() {
        if (!loaded || !NATIVE_AVAILABLE) return;
        try {
            byte[] save = nativeExportSave();
            if (save == null || save.length == 0) return;
            File file = saveFile();
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (FileOutputStream output = new FileOutputStream(file)) {
                output.write(save);
            }
        } catch (Exception ignored) { }
    }

    private File saveFile() {
        String safe = romTitle.replaceAll("[^A-Za-z0-9_-]", "_");
        if (safe.isEmpty()) safe = "Game_Boy";
        return new File(new File(getFilesDir(), "saves"), safe + ".sav");
    }

    private byte[] readUri(Uri uri) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Cannot read ROM");
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) {
                output.write(buffer, 0, count);
                if (output.size() > 16 * 1024 * 1024) throw new IllegalArgumentException("ROM is too large");
            }
            return output.toByteArray();
        }
    }

    private byte[] readFile(File file) throws Exception {
        try (InputStream input = new FileInputStream(file);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return output.toByteArray();
        }
    }

    private void showFatal(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Game Boy Emulator")
                .setMessage(message)
                .setPositiveButton("Back", (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish())
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (audioTrack != null && soundEnabled) {
            try { audioTrack.play(); } catch (IllegalStateException ignored) { }
        }
        if (loaded && !destroyed) scheduleFrames();
    }

    @Override
    protected void onPause() {
        running = false;
        handler.removeCallbacks(frameLoop);
        exportBatteryRam();
        if (audioTrack != null) {
            try { audioTrack.pause(); } catch (IllegalStateException ignored) { }
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        running = false;
        handler.removeCallbacks(frameLoop);
        exportBatteryRam();
        if (NATIVE_AVAILABLE) nativeShutdown();
        if (audioTrack != null) {
            try { audioTrack.stop(); } catch (IllegalStateException ignored) { }
            audioTrack.release();
            audioTrack = null;
        }
        loaded = false;
        super.onDestroy();
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        return view;
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private final class ScreenView extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);

        ScreenView() {
            super(EmulatorActivity.this);
            setBackgroundColor(0xFF10141D);
            border.setColor(0xFF273D35);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(dp(2));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(0xFF10141D);
            float margin = dp(18);
            float availableWidth = Math.max(1, getWidth() - margin * 2);
            float availableHeight = Math.max(1, getHeight() - margin * 2);
            float scale = Math.min(availableWidth / SCREEN_WIDTH, availableHeight / SCREEN_HEIGHT);
            float width = SCREEN_WIDTH * scale;
            float height = SCREEN_HEIGHT * scale;
            float left = (getWidth() - width) / 2f;
            float top = (getHeight() - height) / 2f;
            RectF rect = new RectF(left, top, left + width, top + height);
            canvas.drawRect(rect, border);
            canvas.drawBitmap(bitmap, null, rect, paint);
        }
    }
}
