// SPDX-License-Identifier: Apache-2.0

package com.android.pluskey;

import static android.view.WindowManager.ScreenshotSource.SCREENSHOT_KEY_OTHER;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.view.KeyEvent;

import com.android.internal.os.DeviceKeyHandler;
import com.android.internal.util.ScreenshotHelper;

/** Loaded into system_server by PhoneWindowManager via config_deviceKeyHandlerClasses. */
public class KeyHandler implements DeviceKeyHandler {

    static final String KEY_ACTION = "pluskey_action";
    static final String KEY_APP = "pluskey_app";
    static final String ACTION_APP = "app";

    private static final int SCANCODE_PLUSKEY = 735;

    private final Context mContext;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final AudioManager mAudioManager;
    private final ScreenshotHelper mScreenshotHelper;

    public KeyHandler(Context context) {
        mContext = context;
        mAudioManager = context.getSystemService(AudioManager.class);
        mScreenshotHelper = new ScreenshotHelper(context);
    }

    @Override
    public KeyEvent handleKeyEvent(KeyEvent event) {
        if (event.getScanCode() != SCANCODE_PLUSKEY) return event;
        String action = Settings.Secure.getString(mContext.getContentResolver(), KEY_ACTION);
        if (action == null || action.equals("default")) return event;
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            mHandler.post(() -> run(action));
        }
        return null;
    }

    private void run(String action) {
        switch (action) {
            case "ringer" -> // NORMAL(2) -> VIBRATE(1) -> SILENT(0) -> NORMAL(2)
                    mAudioManager.setRingerModeInternal(
                            (mAudioManager.getRingerModeInternal() + 2) % 3);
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
