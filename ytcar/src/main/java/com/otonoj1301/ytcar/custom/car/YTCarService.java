package com.otonoj1301.ytcar.custom.car;

import com.google.android.apps.auto.sdk.CarActivity;
import com.google.android.apps.auto.sdk.CarActivityService;

/** Legacy OEM projection service mirrored from the reference APK's public integration shape. */
public final class YTCarService extends CarActivityService {
    @Override
    public Class<? extends CarActivity> getCarActivity() {
        return YTCarActivity.class;
    }
}
