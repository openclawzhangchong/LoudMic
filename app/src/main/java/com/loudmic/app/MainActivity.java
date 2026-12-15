package com.loudmic.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 随身麦克风：采集手机麦克风 PCM，实时播放到蓝牙音箱（A2DP）或手机扬声器。
 *
 * 音频链路：AudioRecord(MIC, 48k, mono, PCM16) -> 增益/限幅 -> AudioTrack(USAGE_MEDIA, 低延迟) -> 蓝牙音箱
 */
public class MainActivity extends Activity {

    private static final int REQ_RECORD_AUDIO = 1001;
    /** 每次读写的采样点数：960 = 20 ms @ 48 kHz */
    private static final int CHUNK = 960;

    private static final int COLOR_TEAL = 0xFF22D3A6;
    private static final int COLOR_MUTED = 0xFF8CA3C0;
    private static final int COLOR_ERROR = 0xFFF87171;

    private AudioManager audioManager;

    private LevelView levelView;
    private TextView tvDeviceName;
    private TextView tvDeviceHint;
    private TextView tvGainValue;
    private TextView tvStatus;
    private TextView btnMain;
    private SeekBar seekGain;
    private Switch switchBluetooth;
    private View statusDot;

    private volatile boolean running = false;
    private volatile float gain = 1.0f;
    private volatile boolean preferBluetooth = true;

    private AudioRecord audioRecord;
    private AudioTrack audioTrack;
    private AudioFocusRequest focusRequest;

    /** 会话号：每次开始/停止递增，用于丢弃上一轮线程的迟到回调 */
    private final AtomicInteger session = new AtomicInteger(0);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final AudioDeviceCallback deviceCallback = new AudioDeviceCallback() {
        @Override
        public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
            refreshDeviceUi();
        }

        @Override
        public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
            refreshDeviceUi();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);

        levelView = findViewById(R.id.levelView);
        tvDeviceName = findViewById(R.id.tvDeviceName);
        tvDeviceHint = findViewById(R.id.tvDeviceHint);
        tvGainValue = findViewById(R.id.tvGainValue);
        tvStatus = findViewById(R.id.tvStatus);
        btnMain = findViewById(R.id.btnMain);
        seekGain = findViewById(R.id.seekGain);
        switchBluetooth = findViewById(R.id.switchBluetooth);
        statusDot = findViewById(R.id.statusDot);

        gain = 1.0f + seekGain.getProgress() / 100f;
        tvGainValue.setText(String.format(Locale.US, "%.1f×", gain));

        seekGain.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                gain = 1.0f + progress / 100f;
                tvGainValue.setText(String.format(Locale.US, "%.1f×", gain));
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) { }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) { }
        });

        preferBluetooth = switchBluetooth.isChecked();
        switchBluetooth.setOnCheckedChangeListener((buttonView, isChecked) -> {
            preferBluetooth = isChecked;
            refreshDeviceUi();
        });

        btnMain.setOnClickListener(v -> {
            if (running) stopBroadcast();
            else startBroadcast();
        });

        setStatus("未开始", COLOR_MUTED);
        refreshDeviceUi();
        updateButton();
    }

    @Override
    protected void onResume() {
        super.onResume();
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler);
        refreshDeviceUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        audioManager.unregisterAudioDeviceCallback(deviceCallback);
    }

    @Override
    protected void onDestroy() {
        session.incrementAndGet();
        running = false;
        AudioRecord r = audioRecord;
        AudioTrack t = audioTrack;
        audioRecord = null;
        audioTrack = null;
        try { if (r != null) r.stop(); } catch (Throwable ignored) { }
        try { if (t != null) t.stop(); } catch (Throwable ignored) { }
        releaseQuietly(r);
        releaseQuietly(t);
        abandonFocus();
        super.onDestroy();
    }

    // ---------------------------------------------------------------- 设备检测

    private static boolean isBluetoothOutput(AudioDeviceInfo d) {
        int type = d.getType();
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                || type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                || type == AudioDeviceInfo.TYPE_BLE_HEADSET;
    }

    /** 优先 A2DP，其次 BLE，最后 SCO */
    private AudioDeviceInfo findBluetoothOutput() {
        AudioDeviceInfo a2dp = null;
        AudioDeviceInfo ble = null;
        AudioDeviceInfo sco = null;
        for (AudioDeviceInfo d : audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int type = d.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) {
                a2dp = d;
            } else if (type == AudioDeviceInfo.TYPE_BLE_SPEAKER || type == AudioDeviceInfo.TYPE_BLE_HEADSET) {
                if (ble == null) ble = d;
            } else if (type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                if (sco == null) sco = d;
            }
        }
        if (a2dp != null) return a2dp;
        if (ble != null) return ble;
        return sco;
    }

    private AudioDeviceInfo findBuiltinSpeaker() {
        for (AudioDeviceInfo d : audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) return d;
        }
        return null;
    }

    private static String deviceName(AudioDeviceInfo d) {
        if (d == null) return "";
        CharSequence n = d.getProductName();
        if (n == null) return "";
        String s = n.toString().trim();
        if (s.isEmpty() || "unknown".equalsIgnoreCase(s)) return "";
        return s;
    }

    private void refreshDeviceUi() {
        AudioDeviceInfo bt = findBluetoothOutput();
        if (bt != null) {
            String name = deviceName(bt);
            tvDeviceName.setText(name.isEmpty() ? "蓝牙音箱" : name);
            tvDeviceHint.setText(preferBluetooth
                    ? "已连接 · 开始后声音将从这里播放"
                    : "已连接（当前设置优先使用手机扬声器）");
            statusDot.setBackgroundResource(R.drawable.bg_dot_on);
        } else {
            tvDeviceName.setText("未发现蓝牙音箱");
            tvDeviceHint.setText(preferBluetooth
                    ? "请先在系统设置中连接蓝牙音箱；未连接时将从手机扬声器输出"
                    : "将从手机扬声器输出");
            statusDot.setBackgroundResource(R.drawable.bg_dot_off);
        }
    }

    // ---------------------------------------------------------------- 启动 / 停止

    private void startBroadcast() {
        if (running) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            return;
        }

        final AudioRecord rec;
        final AudioTrack trk;
        final int rate;
        try {
            AudioRecord r = null;
            int sr = 0;
            for (int candidate : new int[]{48000, 44100, 16000}) {
                r = tryCreateRecord(candidate);
                if (r != null) {
                    sr = candidate;
                    break;
                }
            }
            if (r == null) throw new IllegalStateException("无法打开麦克风");

            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build();
            AudioTrack t = tryCreateTrack(sr, attrs);
            if (t == null) {
                releaseQuietly(r);
                throw new IllegalStateException("无法创建音频输出");
            }

            AudioDeviceInfo bt = findBluetoothOutput();
            boolean wantBt = preferBluetooth && bt != null;
            AudioDeviceInfo target = wantBt ? bt : findBuiltinSpeaker();
            if (target != null) {
                try { t.setPreferredDevice(target); } catch (Throwable ignored) { }
            }

            rec = r;
            trk = t;
            rate = sr;
            audioRecord = r;
            audioTrack = t;

            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(focus -> { })
                    .build();
            try { audioManager.requestAudioFocus(focusRequest); } catch (Throwable ignored) { }

            final int mySession = session.incrementAndGet();
            final boolean btRequested = wantBt;
            running = true;
            updateButton();
            setStatus("正在启动…", COLOR_MUTED);

            Thread th = new Thread(() -> audioLoop(mySession, rec, trk, rate, btRequested), "loudmic-audio");
            th.setPriority(Thread.MAX_PRIORITY);
            th.start();
        } catch (Throwable ex) {
            releaseQuietly(audioRecord);
            releaseQuietly(audioTrack);
            audioRecord = null;
            audioTrack = null;
            running = false;
            updateButton();
            abandonFocus();
            setStatus("启动失败：" + ex.getMessage(), COLOR_ERROR);
            Toast.makeText(this, "启动失败：" + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void stopBroadcast() {
        if (!running) return;
        session.incrementAndGet();
        running = false;
        final AudioRecord r = audioRecord;
        final AudioTrack t = audioTrack;
        audioRecord = null;
        audioTrack = null;
        // 让阻塞中的 read / write 立即返回
        try { if (r != null) r.stop(); } catch (Throwable ignored) { }
        try { if (t != null) t.stop(); } catch (Throwable ignored) { }
        new Thread(() -> {
            releaseQuietly(r);
            releaseQuietly(t);
            abandonFocus();
        }, "loudmic-release").start();

        levelView.setLevel(0f);
        updateButton();
        setStatus("未开始", COLOR_MUTED);
    }

    // ---------------------------------------------------------------- 音频线程

    private void audioLoop(int mySession, AudioRecord rec, AudioTrack trk, int rate, boolean btRequested) {
        final short[] buf = new short[CHUNK];
        String error = null;
        try {
            rec.startRecording();
            if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new IllegalStateException("麦克风被占用或被系统拦截");
            }
            trk.play();

            // 给路由一点时间稳定，然后报告真实输出设备
            try { Thread.sleep(300); } catch (InterruptedException ignored) { }
            AudioDeviceInfo routed = null;
            try { routed = trk.getRoutedDevice(); } catch (Throwable ignored) { }
            final String outName;
            final boolean outBt;
            if (routed != null) {
                outBt = isBluetoothOutput(routed);
                String n = deviceName(routed);
                outName = outBt ? (n.isEmpty() ? "蓝牙音箱" : n) : "手机扬声器";
            } else {
                outBt = btRequested;
                outName = btRequested ? "蓝牙音箱" : "手机扬声器";
            }
            mainHandler.post(() -> {
                if (running && session.get() == mySession) {
                    setStatus("正在扩音 · " + rate / 1000 + " kHz · 输出至 " + outName, COLOR_TEAL);
                    if (!outBt) {
                        Toast.makeText(MainActivity.this,
                                "未检测到蓝牙音箱输出，当前从手机扬声器发声", Toast.LENGTH_LONG).show();
                    }
                }
            });

            int iter = 0;
            while (running && session.get() == mySession) {
                int n = rec.read(buf, 0, CHUNK);
                if (n < 0) {
                    if (running && session.get() == mySession) {
                        throw new IllegalStateException("录音中断（错误码 " + n + "）");
                    }
                    break;
                }
                if (n == 0) continue;

                float g = gain;
                if (g != 1f) {
                    for (int i = 0; i < n; i++) {
                        int v = Math.round(buf[i] * g);
                        if (v > 32767) v = 32767;
                        else if (v < -32768) v = -32768;
                        buf[i] = (short) v;
                    }
                }

                if ((iter++ & 1) == 0) postLevel(mySession, buf, n);

                int off = 0;
                while (off < n) {
                    int w = trk.write(buf, off, n - off);
                    if (w <= 0) {
                        if (running && session.get() == mySession) {
                            throw new IllegalStateException("音频输出中断（错误码 " + w + "）");
                        }
                        break;
                    }
                    off += w;
                }
            }
        } catch (Throwable t) {
            if (running && session.get() == mySession) {
                error = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
            }
        } finally {
            releaseQuietly(rec);
            releaseQuietly(trk);
            final String err = error;
            mainHandler.post(() -> {
                if (session.get() != mySession) return; // 已被用户停止，界面已更新
                session.incrementAndGet();
                running = false;
                if (audioRecord == rec) audioRecord = null;
                if (audioTrack == trk) audioTrack = null;
                abandonFocus();
                updateButton();
                levelView.setLevel(0f);
                if (err != null) {
                    setStatus("已停止：" + err, COLOR_ERROR);
                } else {
                    setStatus("未开始", COLOR_MUTED);
                }
            });
        }
    }

    private void postLevel(int mySession, short[] buf, int n) {
        long sum = 0;
        for (int i = 0; i < n; i++) {
            int v = buf[i];
            sum += (long) v * v;
        }
        double rms = Math.sqrt(sum / (double) n) / 32768.0;
        final float lvl = (float) Math.min(1.0, rms * 7.0);
        mainHandler.post(() -> {
            if (running && session.get() == mySession) levelView.setLevel(lvl);
        });
    }

    // ---------------------------------------------------------------- 音频对象创建与释放

    private AudioRecord tryCreateRecord(int rate) {
        int min;
        try {
            min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        } catch (Throwable t) {
            return null;
        }
        if (min <= 0) return null;
        AudioRecord r = null;
        try {
            r = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min * 2, 4096));
        } catch (Throwable ignored) { }
        if (r == null) return null;
        if (r.getState() != AudioRecord.STATE_INITIALIZED) {
            releaseQuietly(r);
            return null;
        }
        return r;
    }

    private AudioTrack tryCreateTrack(int rate, AudioAttributes attrs) {
        int min;
        try {
            min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        } catch (Throwable t) {
            return null;
        }
        if (min <= 0) return null;
        AudioTrack t = null;
        try {
            AudioFormat fmt = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            t = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(Math.max(min * 2, 8192))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .build();
        } catch (Throwable ignored) { }
        if (t == null) return null;
        if (t.getState() != AudioTrack.STATE_INITIALIZED) {
            releaseQuietly(t);
            return null;
        }
        return t;
    }

    private static void releaseQuietly(AudioRecord r) {
        if (r == null) return;
        try {
            if (r.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) r.stop();
        } catch (Throwable ignored) { }
        try { r.release(); } catch (Throwable ignored) { }
    }

    private static void releaseQuietly(AudioTrack t) {
        if (t == null) return;
        try {
            if (t.getPlayState() != AudioTrack.PLAYSTATE_STOPPED) t.stop();
        } catch (Throwable ignored) { }
        try { t.release(); } catch (Throwable ignored) { }
    }

    private synchronized void abandonFocus() {
        try {
            if (focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
                focusRequest = null;
            }
        } catch (Throwable ignored) { }
    }

    // ---------------------------------------------------------------- 界面

    private void updateButton() {
        btnMain.setText(running ? "停止扩音" : "开始扩音");
        btnMain.setBackgroundResource(running ? R.drawable.bg_btn_stop : R.drawable.bg_btn_start);
        switchBluetooth.setEnabled(!running);
    }

    private void setStatus(String text, int color) {
        tvStatus.setText(text);
        tvStatus.setTextColor(color);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_RECORD_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startBroadcast();
            } else {
                setStatus("未授予麦克风权限，无法扩音", COLOR_ERROR);
                Toast.makeText(this, "需要麦克风权限才能把手机当麦克风使用", Toast.LENGTH_LONG).show();
            }
        }
    }
}
