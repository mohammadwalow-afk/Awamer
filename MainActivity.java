package com.walow.awamer;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int VOICE = 1;
    private final List<Matcher.App> all = new ArrayList<Matcher.App>();
    private final List<Matcher.App> shown = new ArrayList<Matcher.App>();
    private SharedPreferences prefs, nicks;
    private BaseAdapter adapter;
    private TextView msg;
    private EditText box;
    private Button overlay;
    private boolean listening;

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setBackground(shape(0x33FFFFFF, 14));
        return b;
    }

    private void add(LinearLayout parent, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        parent.addView(v, p);
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); t.setGravity(Gravity.CENTER);
        return t;
    }

    private CheckBox check(String label, final String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label); c.setTextColor(Color.WHITE); c.setChecked(prefs.getBoolean(key, def));
        c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                prefs.edit().putBoolean(key, on).apply();
                if (key.equals("unlock")) { WatchService.apply(MainActivity.this); refreshOverlay(); }
            }
        });
        return c;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("s", 0);
        nicks = getSharedPreferences("nicks", 0);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(0, dp(12), 0, dp(8));
        add(head, text("الأوامر", 30));
        add(head, text("اضغط وقل اسم التطبيق", 14));

        Button mic = button("🎤");
        mic.setTextSize(48);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFFF5F9E, 0xFF5B3CDC});
        circle.setShape(GradientDrawable.OVAL);
        mic.setBackground(circle);
        mic.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { listen(); } });
        LinearLayout.LayoutParams round = new LinearLayout.LayoutParams(dp(140), dp(140));
        round.gravity = Gravity.CENTER_HORIZONTAL; round.topMargin = dp(14);
        head.addView(mic, round);

        msg = text("", 15);
        add(head, msg);
        box = new EditText(this);
        box.setHint("أو اكتب اسم التطبيق"); box.setTextColor(Color.WHITE); box.setHintTextColor(0x99FFFFFF);
        box.setSingleLine(true); box.setImeOptions(EditorInfo.IME_ACTION_GO);
        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { filter(); }
        });
        box.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            public boolean onEditorAction(TextView v, int a, KeyEvent e) {
                run(Collections.singletonList(box.getText().toString()));
                return true;
            }
        });
        add(head, box);

        add(head, check("يظهر عند فتح القفل", "unlock", true));
        add(head, check("يستمع فور ظهوره", "autoListen", false));
        add(head, check("Speak English", "english", false));
        overlay = button("⚠️ اسمح له بالظهور فوق التطبيقات (مهم)");
        overlay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            }
        });
        add(head, overlay);
        Button battery = button("🔋 لا توقفه لتوفير البطارية");
        battery.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); }
        });
        add(head, battery);
        add(head, text("اضغط على تطبيق لفتحه، واضغط مطولا لتعطيه اسما تنطقه", 12));

        adapter = new BaseAdapter() {
            public int getCount() { return shown.size(); }
            public Object getItem(int i) { return shown.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                TextView t = old instanceof TextView ? (TextView) old : text("", 17);
                Matcher.App a = shown.get(i);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setPadding(dp(8), dp(10), dp(8), dp(10));
                t.setText(a.nick.length() > 0 ? a.label + "  🎙 " + a.nick : a.label);
                Drawable icon = null;
                try { icon = getPackageManager().getActivityIcon(new ComponentName(a.pkg, a.cls)); }
                catch (Exception e) { android.util.Log.w("awamer", e); }
                if (icon != null) icon.setBounds(0, 0, dp(40), dp(40));
                t.setCompoundDrawablesRelative(icon, null, null, null);
                t.setCompoundDrawablePadding(dp(12));
                return t;
            }
        };

        ListView list = new ListView(this);
        list.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF0D0B1F, 0xFF3B1E6D, 0xFF6A1B5A}));
        list.setPadding(dp(16), 0, dp(16), dp(16));
        list.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list.addHeaderView(head, null, false);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                Matcher.App a = (Matcher.App) p.getItemAtPosition(pos);
                if (a != null) launch(a);
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                Matcher.App a = (Matcher.App) p.getItemAtPosition(pos);
                if (a != null) rename(a);
                return true;
            }
        });
        setContentView(list);
        load();
        WatchService.apply(this);
        autoListen(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        listening = false;
        box.setText("");
        msg.setText("");
        load();
        autoListen(i);
    }

    @Override protected void onResume() { super.onResume(); refreshOverlay(); }

    private void refreshOverlay() {
        boolean need = Build.VERSION.SDK_INT >= 23 && prefs.getBoolean("unlock", true) && !Settings.canDrawOverlays(this);
        overlay.setVisibility(need ? View.VISIBLE : View.GONE);
    }

    private void autoListen(Intent i) {
        if (i.getBooleanExtra("auto", false) && prefs.getBoolean("autoListen", false)) listen();
    }

    private void open(Intent i) {
        try { startActivity(i); }
        catch (Exception e) { msg.setText("لم أستطع فتح الإعدادات، افتحها يدويا"); }
    }

    private void load() {
        PackageManager pm = getPackageManager();
        all.clear();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            all.add(new Matcher.App(r.loadLabel(pm).toString(), pkg, r.activityInfo.name, nicks.getString(pkg, "")));
        }
        Collections.sort(all, new Comparator<Matcher.App>() {
            public int compare(Matcher.App a, Matcher.App b) { return a.label.compareToIgnoreCase(b.label); }
        });
        filter();
    }

    private void filter() {
        String q = Matcher.norm(box.getText().toString());
        shown.clear();
        for (Matcher.App a : all)
            if (q.length() == 0 || Matcher.score(q, a) > .5 || Matcher.norm(a.label + " " + a.nick).contains(q))
                shown.add(a);
        adapter.notifyDataSetChanged();
    }

    private void listen() {
        if (listening) return;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.getBoolean("english", false) ? "en-US" : "ar-IQ")
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "قل اسم التطبيق");
        try { startActivityForResult(i, VOICE); listening = true; }
        catch (ActivityNotFoundException e) { msg.setText("لا يوجد في الموبايل خدمة تعرف على الصوت (تطبيق Google)"); }
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        if (req != VOICE) return;
        listening = false;
        if (result != RESULT_OK || data == null) return;
        ArrayList<String> heard = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (heard != null && !heard.isEmpty()) run(heard);
    }

    private void run(List<String> heard) {
        Matcher.App a = Matcher.find(heard, all);
        if (a != null) launch(a);
        else msg.setText("سمعت: " + heard.get(0) + "\nلم أجد تطبيقا بهذا الاسم");
    }

    private void launch(Matcher.App a) {
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(new ComponentName(a.pkg, a.cls))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            finish();
        } catch (Exception e) { msg.setText("تعذر فتح " + a.label); }
    }

    private void rename(final Matcher.App a) {
        final EditText e = new EditText(this);
        e.setText(a.nick);
        new AlertDialog.Builder(this).setTitle("الاسم الذي تنطقه لـ " + a.label).setView(e)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        nicks.edit().putString(a.pkg, e.getText().toString().trim()).apply();
                        load();
                    }
                }).setNegativeButton("إلغاء", null).show();
    }
}
