package com.walow.awamer;

import android.content.*;

/** يعيد تشغيل الانتظار بعد إعادة تشغيل الموبايل أو تحديث التطبيق */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { WatchService.apply(c); }
}
