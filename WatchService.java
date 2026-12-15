package com.walow.awamer;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.os.*;

/** خدمة صغيرة تنتظر فتح القفل ثم تعرض التطبيق */
public class WatchService extends Service {
    private long last;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction()) && km.isKeyguardLocked()) return;
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am.getMode() != AudioManager.MODE_NORMAL) return; // لا نقاطع المكالمات
            long now = SystemClock.elapsedRealtime();
            if (now - last < 1500) return;
            last = now;
            startActivity(new Intent(c, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("auto", true));
        }
    };

    static void apply(Context c) {
        Intent i = new Intent(c, WatchService.class);
        if (!c.getSharedPreferences("s", 0).getBoolean("unlock", true)) { c.stopService(i); return; }
        if (Build.VERSION.SDK_INT >= 26) {
            try { Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); }
            catch (Exception e) { c.startService(i); }
        } else c.startService(i);
    }

    @Override public void onCreate() {
        super.onCreate();
        Notification.Builder b = new Notification.Builder(this);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> ch = Class.forName("android.app.NotificationChannel");
                Object channel = ch.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance("watch", "انتظار فتح القفل", 1);
                NotificationManager.class.getMethod("createNotificationChannel", ch)
                        .invoke(getSystemService(NOTIFICATION_SERVICE), channel);
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, "watch");
            } catch (Exception e) { android.util.Log.e("awamer", "channel", e); }
        }
        b.setSmallIcon(R.drawable.icon).setContentTitle("الأوامر جاهز")
         .setContentText("يظهر عند فتح القفل")
         .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), 0));
        startForeground(1, b.build());
        IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { return START_STICKY; }
    @Override public void onDestroy() { unregisterReceiver(screen); super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
