// SPDX-License-Identifier: Apache-2.0

package com.android.pluskey;

import static android.view.WindowManager.ScreenshotSource.SCREENSHOT_KEY_OTHER;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.view.KeyEvent;

import com.android.internal.os.DeviceKeyHandler;
import com.android.internal.util.ScreenshotHelper;

/** Loaded into system_server by PhoneWindowManager via config_deviceKeyHandlerClasses. */
public class KeyHandler implements DeviceKeyHandler {

    static final String KEY_ACTION = "pluskey_action";
    static final String KEY_APP = "pluskey_app";
    static final String ACTION_RINGER = "ringer";
    static final String ACTION_APP = "app";

    private static final int SCANCODE_PLUSKEY = 735;
    private static final long RINGER_HOLD_DELAY_MS = 400;

    private final Context mContext;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final AudioManager mAudioManager;
    private final ScreenshotHelper mScreenshotHelper;
    private final Vibrator mVibrator;
    private final Runnable mRingerRunnable = this::cycleRingerMode;

    public KeyHandler(Context context) {
        mContext = context;
        mAudioManager = context.getSystemService(AudioManager.class);
        mScreenshotHelper = new ScreenshotHelper(context);
        mVibrator = context.getSystemService(Vibrator.class);
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        if (event.getScanCode() != SCANCODE_PLUSKEY) return event;
        if (event.getAction() == KeyEvent.ACTION_UP) {
            mHandler.removeCallbacks(mRingerRunnable);
        }
        String action = Settings.Secure.getString(mContext.getContentResolver(), KEY_ACTION);
        if (action == null || action.equals("default")) return event;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            if (ACTION_RINGER.equals(action)) {
                mHandler.removeCallbacks(mRingerRunnable);
                mHandler.postDelayed(mRingerRunnable, RINGER_HOLD_DELAY_MS);
            } else {
                mHandler.post(() -> run(action));
            }
        }
        return null;
    }

    private void cycleRingerMode() {
        if (mAudioManager == null) return;
        // NORMAL(2) -> VIBRATE(1) -> SILENT(0) -> NORMAL(2)
        int nextMode = (mAudioManager.getRingerModeInternal() + 2) % 3;
        mAudioManager.setRingerModeInternal(nextMode);
        performRingerModeHaptic(nextMode);
    }

    private void performRingerModeHaptic(int mode) {
        if (mVibrator == null || !mVibrator.hasVibrator()) return;

        VibrationEffect effect = null;
        VibrationAttributes attributes = VibrationAttributes.createForUsage(
                VibrationAttributes.USAGE_HARDWARE_FEEDBACK);

        switch (mode) {
            case AudioManager.RINGER_MODE_NORMAL -> {
                // Ring mode: 245ms high-power continuous decaying chime (255 -> 120)
                long[] timings = new long[] { 35, 35, 35, 35, 35, 35, 35 };
                int[] amplitudes = new int[] { 255, 240, 220, 195, 170, 145, 120 };
                effect = VibrationEffect.createWaveform(timings, amplitudes, -1);
            }
            case AudioManager.RINGER_MODE_VIBRATE -> {
                // Vibrate mode: 2 strong, high-power taps at 255 amplitude with a 100ms silent gap
                long[] timings = new long[] { 40, 100, 40 };
                int[] amplitudes = new int[] { 255, 0, 255 };
                effect = VibrationEffect.createWaveform(timings, amplitudes, -1);
            }
            case AudioManager.RINGER_MODE_SILENT ->
                // Silent mode: 1 strong, punchy thud at max amplitude (255) for 35ms
                effect = VibrationEffect.createOneShot(35, 255);
        }

        if (effect != null) {
            mVibrator.vibrate(effect, attributes);
        }
    }

    private void run(String action) {
        switch (action) {
            case "screenshot" ->
                    mScreenshotHelper.takeScreenshot(SCREENSHOT_KEY_OTHER, mHandler, null);
            case ACTION_APP -> {
                String pkg = Settings.Secure.getString(mContext.getContentResolver(), KEY_APP);
                Intent intent = pkg == null ? null
                        : mContext.getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent != null) {
                    mContext.startActivityAsUser(
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), UserHandle.CURRENT);
                }
            }
        }
    }

    @Override
    public void onPocketStateChanged(boolean inPocket) {
    }
}
