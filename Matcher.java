package com.walow.awamer;

import java.util.*;

/** يطابق الكلام المسموع مع اسم تطبيق. لا يعتمد على أندرويد. */
public class Matcher {
    public static class App {
        public final String label, pkg, cls, nick;
        public App(String label, String pkg, String cls, String nick) {
            this.label = label; this.pkg = pkg; this.cls = cls; this.nick = nick;
        }
    }

    public static String norm(String s) {
        if (s == null) return "";
        s = s.toLowerCase(Locale.ROOT)
             .replaceAll("[\\u064B-\\u065F\\u0670\\u0640]", "")
             .replaceAll("[أإآ]", "ا").replace('ة', 'ه').replace('ى', 'ي')
             .replaceAll("[_\\-.،,!?؟]", " ").replaceAll("\\s+", " ").trim();
        return s;
    }

    /** يحذف كلمات مثل "افتح" و"تطبيق" و"ال" التعريف */
    static String clean(String s) {
        List<String> drop = Arrays.asList("افتح", "افتحي", "شغل", "اريد", "روح", "الي", "علي", "لي", "تطبيق", "برنامج", "open", "launch", "start", "app", "the");
        StringBuilder out = new StringBuilder();
        for (String w : norm(s).split(" ")) {
            if (drop.contains(w)) continue;
            if (w.startsWith("ال") && w.length() > 3) w = w.substring(2);
            if (out.length() > 0) out.append(' ');
            out.append(w);
        }
        return out.toString();
    }

    /* الاسم العربي ثم ما يدل على التطبيق في اسمه أو حزمته */
    private static final String[][] ALIASES = {
        {"كلود|كلاود|كلوود|cloud|clod|claud", "com.anthropic.claude"},
        {"واتساب|واتس اب|واتس|وتساب|واتسب", "com.whatsapp"},
        {"فيسبوك|فيس بوك|فيس", "com.facebook.katana|com.facebook.lite"},
        {"ماسنجر|مسنجر|ميسنجر", "com.facebook.orca"},
        {"انستغرام|انستكرام|انستقرام|انستا|انستجرام", "com.instagram"},
        {"يوتيوب|يوتوب", "com.google.android.youtube"},
        {"تيك توك|تكتوك|تيكتوك", "musically|trill|tiktok"},
        {"تلغرام|تلكرام|تليجرام|تلجرام", "telegram"},
        {"كروم|كوكل كروم|جوجل كروم", "com.android.chrome"},
        {"جيميني|جمناي|جيمني", "apps.bard"},
        {"خرائط|خارطه|مابس", "apps.maps"},
        {"كاميرا|كامره|camera", "camera"},
        {"معرض|صور|استوديو", "gallery|apps.photos"},
        {"اعدادات|ضبط", "com.android.settings"},
        {"هاتف|اتصال|تلفون", "dialer"},
        {"رسائل|مسجات", "apps.messaging|.mms"},
        {"حاسبه", "calculator"},
        {"ساعه|منبه", "deskclock|.clock"},
        {"متجر|بلاي ستور|سوق بلاي", "com.android.vending"},
    };

    private static double similar(String a, String b) {
        a = a.replace(" ", ""); b = b.replace(" ", "");
        if (a.length() < 2 || b.length() < 2) return 0;
        List<String> x = new ArrayList<String>();
        for (int i = 0; i < b.length() - 1; i++) x.add(b.substring(i, i + 2));
        int total = a.length() - 1 + x.size(), hit = 0;
        for (int i = 0; i < a.length() - 1; i++) if (x.remove(a.substring(i, i + 2))) hit++;
        return 2.0 * hit / total;
    }

    private static double nameScore(String q, String name) {
        if (name.length() == 0) return 0;
        if (q.equals(name) || q.replace(" ", "").equals(name.replace(" ", ""))) return 1;
        if ((" " + name + " ").contains(" " + q + " ")) return .9;
        if (q.length() > 2 && name.startsWith(q)) return .85;
        return .75 * similar(q, name);
    }

    public static double score(String said, App app) {
        String q = clean(said);
        if (q.length() == 0) return 0;
        double best = nameScore(q, clean(app.label));
        if (app.nick.length() > 0 && nameScore(q, clean(app.nick)) >= .85) best = Math.max(best, 1.1);
        for (String[] a : ALIASES) {
            for (String word : a[0].split("\\|")) {
                if (!q.equals(clean(word))) continue;
                for (String key : a[1].split("\\|"))
                    if (app.pkg.toLowerCase(Locale.ROOT).contains(key)) best = Math.max(best, .95);
            }
        }
        return best;
    }

    /** أفضل تطبيق لكل احتمالات ما سُمع، أو null */
    public static App find(List<String> heard, List<App> apps) {
        App found = null;
        double top = .5;
        for (int i = 0; i < heard.size(); i++)
            for (App a : apps) {
                double v = score(heard.get(i), a) - i * .01;
                if (v > top) { top = v; found = a; }
            }
        return found;
    }
}
