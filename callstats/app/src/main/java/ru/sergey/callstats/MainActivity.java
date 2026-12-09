package ru.sergey.callstats;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.CallLog;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BLUE = 0xFF2563EB, INK = 0xFF17233A, MUTED = 0xFF60708A;
    private static final String PERMISSION = Manifest.permission.READ_CALL_LOG;
    private static final Locale RU = Locale.forLanguageTag("ru");
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int period = Statistics.DAY;
    private LocalDate anchor = LocalDate.now();
    private int generation = 0;
    private LinearLayout body;
    private boolean observing = false;
    private final Runnable changed = () -> refresh();
    private final ContentObserver observer = new ContentObserver(handler) {
        @Override public void onChange(boolean selfChange) {
            handler.removeCallbacks(changed);
            handler.postDelayed(changed, 350);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            period = state.getInt("period", Statistics.DAY);
            try { anchor = LocalDate.parse(state.getString("anchor", LocalDate.now().toString())); }
            catch (RuntimeException ignored) { anchor = LocalDate.now(); }
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFFF3F6FB);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            int left, top, right, bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                left = bars.left; top = bars.top; right = bars.right; bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft(); top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight(); bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(left, top, right, bottom);
            return insets;
        });
        body = column();
        body.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(body);
        setContentView(scroll);
        scroll.requestApplyInsets();
    }

    @Override public void onResume() {
        super.onResume();
        observe();
        refresh();
    }

    @Override public void onStop() {
        if (observing) { getContentResolver().unregisterContentObserver(observer); observing = false; }
        handler.removeCallbacks(changed);
        super.onStop();
    }

    @Override public void onDestroy() {
        generation++;
        handler.removeCallbacks(changed);
        worker.shutdownNow();
        super.onDestroy();
    }

    @Override public void onSaveInstanceState(Bundle state) {
        state.putInt("period", period);
        state.putString("anchor", anchor.toString());
        super.onSaveInstanceState(state);
    }

    private boolean permitted() { return checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED; }

    private void observe() {
        if (!observing && permitted()) {
            try { getContentResolver().registerContentObserver(CallLog.Calls.CONTENT_URI, true, observer); observing = true; }
            catch (SecurityException ignored) { observing = false; }
        }
    }

    private void refresh() {
        final int request = ++generation;
        body.removeAllViews();
        header();
        if (!permitted()) { permissionScreen(false); return; }
        selector();
        final LocalDate first = Statistics.start(anchor, period);
        final long[] range = Statistics.bounds(first, period, ZoneId.systemDefault());
        final long upper = Math.min(range[1], System.currentTimeMillis() + 1);
        text(body, "Читаю журнал звонков…", 15, MUTED);
        worker.execute(() -> {
            Statistics result = new Statistics();
            String error = null;
            boolean denied = false;
            try (Cursor cursor = getContentResolver().query(CallLog.Calls.CONTENT_URI,
                    new String[] {CallLog.Calls.TYPE, CallLog.Calls.DURATION},
                    CallLog.Calls.DATE + " >= ? AND " + CallLog.Calls.DATE + " < ?",
                    new String[] {Long.toString(range[0]), Long.toString(upper)}, null)) {
                if (cursor == null) error = "Телефон не вернул журнал звонков. Попробуй обновить.";
                else while (cursor.moveToNext()) {
                    if (Thread.currentThread().isInterrupted()) return;
                    result.add(cursor.getInt(0), cursor.isNull(1) ? 0L : cursor.getLong(1));
                }
            } catch (SecurityException e) {
                denied = true;
            } catch (RuntimeException e) {
                error = "Не удалось прочитать журнал звонков. Попробуй обновить.";
            }
            final String message = error;
            final boolean permissionDenied = denied;
            runOnUiThread(() -> {
                if (request != generation || isDestroyed()) return;
                body.removeAllViews(); header();
                if (permissionDenied || !permitted()) { permissionScreen(true); return; }
                selector();
                if (message != null) { text(body, message, 16, INK); button(body, "Обновить", v -> refresh()); }
                else render(result);
            });
        });
    }

    private void header() {
        text(body, "МОИ ЗВОНКИ", 12, BLUE).setLetterSpacing(0.16f);
        TextView title = text(body, "Статистика звонков", 28, INK);
        title.setTypeface(null, Typeface.BOLD);
        TextView caption = text(body, "Количество и время разговоров", 15, MUTED);
        caption.setPadding(0, dp(5), 0, dp(22));
    }

    private void selector() {
        LinearLayout tabs = row();
        tabs.setBackground(background(Color.WHITE, 14));
        String[] names = {"День", "Неделя", "Месяц"};
        for (int i = 0; i < names.length; i++) {
            final int choice = i;
            Button tab = new Button(this);
            tab.setText(names[i]); tab.setTextSize(15); tab.setAllCaps(false);
            tab.setTextColor(period == i ? Color.WHITE : MUTED);
            tab.setBackground(background(period == i ? BLUE : Color.WHITE, 12));
            tab.setMinWidth(0); tab.setMinimumWidth(0); tab.setPadding(dp(4), dp(8), dp(4), dp(8));
            tab.setOnClickListener(v -> { period = choice; anchor = LocalDate.now(); refresh(); });
            tabs.addView(tab, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        body.addView(tabs);
        LinearLayout navigation = row();
        navigation.setGravity(Gravity.CENTER_VERTICAL);
        Button previous = arrow("‹", "Предыдущий период", v -> shift(-1));
        navigation.addView(previous, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LocalDate first = Statistics.start(anchor, period);
        LocalDate last = Statistics.next(first, period, 1).minusDays(1);
        String label = period == Statistics.DAY ? first.format(DateTimeFormatter.ofPattern("d MMMM yyyy", RU))
                : first.format(DateTimeFormatter.ofPattern("dd.MM", RU)) + " — "
                + last.format(DateTimeFormatter.ofPattern("dd.MM.yyyy", RU));
        TextView dates = new TextView(this);
        dates.setText(label); dates.setTextColor(INK); dates.setTextSize(15); dates.setGravity(Gravity.CENTER);
        dates.setTypeface(null, Typeface.BOLD);
        navigation.addView(dates, new LinearLayout.LayoutParams(0, dp(62), 1));
        Button next = arrow("›", "Следующий период", v -> shift(1));
        next.setEnabled(Statistics.next(first, period, 1).compareTo(LocalDate.now()) <= 0);
        next.setAlpha(next.isEnabled() ? 1f : 0.25f);
        navigation.addView(next, new LinearLayout.LayoutParams(dp(48), dp(48)));
        body.addView(navigation);
        if (!first.equals(Statistics.start(LocalDate.now(), period)))
            button(body, "К текущему периоду", v -> { anchor = LocalDate.now(); refresh(); });
    }

    private void shift(int direction) {
        anchor = Statistics.next(Statistics.start(anchor, period), period, direction);
        refresh();
    }

    private void render(Statistics stats) {
        LinearLayout hero = card(BLUE);
        text(hero, "ОБЩЕЕ ВРЕМЯ РАЗГОВОРОВ", 12, 0xFFDCE8FF).setLetterSpacing(0.06f);
        TextView duration = text(hero, Statistics.duration(stats.seconds()), 27, Color.WHITE);
        duration.setTypeface(null, Typeface.BOLD); duration.setPadding(0, dp(12), 0, dp(8));
        text(hero, "Всего звонков: " + stats.total, 18, Color.WHITE);
        body.addView(hero);
        space(14);
        LinearLayout counts = card(Color.WHITE);
        stat(counts, "Входящих всего", stats.incoming, 0xFF15803D);
        stat(counts, "Исходящих", stats.outgoing, BLUE);
        stat(counts, "Пропущенных", stats.missed, 0xFFDC2626);
        stat(counts, "Отвеченных входящих", stats.answered, INK);
        if (stats.rejected != 0) stat(counts, "Отклонённых", stats.rejected, MUTED);
        if (stats.blocked != 0) stat(counts, "Заблокированных", stats.blocked, MUTED);
        if (stats.external != 0) stat(counts, "Принятых другим устройством", stats.external, MUTED);
        body.addView(counts);
        space(14);
        LinearLayout times = card(Color.WHITE);
        text(times, "Время по направлениям", 17, INK).setTypeface(null, Typeface.BOLD);
        text(times, "Входящие: " + Statistics.duration(stats.incomingSeconds), 16, INK).setPadding(0, dp(14), 0, dp(10));
        text(times, "Исходящие: " + Statistics.duration(stats.outgoingSeconds), 16, INK);
        body.addView(times);
        space(16);
        if (stats.total == 0) text(body, "За выбранный период звонков в журнале нет.", 15, MUTED);
        TextView explanation = text(body,
                "Пропущенные входят в число входящих. Исходящие включают попытки без ответа. "
                + "Время — длительность разговоров, указанная телефоном, без ожидания ответа.", 13, MUTED);
        explanation.setPadding(0, dp(10), 0, dp(8));
        button(body, "Обновить", v -> refresh());
        text(body, "Данные остаются на телефоне. История доступна только в пределах сохранённого журнала. "
                + "Звонки мессенджеров учитываются лишь тогда, когда они есть в системном журнале.", 12, MUTED);
    }

    private void permissionScreen(boolean denied) {
        LinearLayout card = card(Color.WHITE);
        text(card, denied ? "Нет доступа к журналу" : "Подключи журнал звонков", 21, INK).setTypeface(null, Typeface.BOLD);
        TextView message = text(card, "Для подсчёта нужны только тип звонка, дата и длительность. "
                + "Номера телефонов и имена приложение не считывает. Интернет, контакты и микрофон не запрашиваются.", 16, MUTED);
        message.setPadding(0, dp(14), 0, dp(14));
        button(card, "Разрешить чтение журнала", v -> new AlertDialog.Builder(this)
                .setTitle("Доступ к журналу звонков")
                .setMessage("Android запросит разрешение на журнал звонков. Это нужно для подсчёта количества и времени разговоров. Данные не отправляются в интернет.")
                .setPositiveButton("Продолжить", (dialog, which) -> requestPermissions(new String[]{PERMISSION}, 41))
                .setNegativeButton("Отмена", null).show());
        if (denied) {
            text(card, "Если Android не предлагает разрешение, проверь настройки приложения. "
                    + "На некоторых устройствах доступ зависит от способа установки APK; одних настроек может быть недостаточно.", 14, MUTED);
            button(card, "Настройки приложения", v -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()))));
        }
        body.addView(card);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(requestCode, permissions, grants);
        if (requestCode == 41) {
            if (permitted()) { observe(); refresh(); }
            else { generation++; body.removeAllViews(); header(); permissionScreen(true); }
        }
    }

    private void stat(LinearLayout parent, String label, long number, int color) {
        LinearLayout row = row(); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(10), 0, dp(10));
        TextView name = new TextView(this); name.setText(label); name.setTextSize(16); name.setTextColor(INK);
        row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView value = new TextView(this); value.setText(Long.toString(number)); value.setTextSize(25); value.setTextColor(color);
        value.setTypeface(null, Typeface.BOLD); value.setPadding(dp(12), 0, 0, 0); row.addView(value);
        parent.addView(row);
    }

    private TextView text(LinearLayout parent, String value, int size, int color) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(color);
        view.setLineSpacing(dp(2), 1f); parent.addView(view); return view;
    }
    private Button button(LinearLayout parent, String label, View.OnClickListener action) {
        Button button = new Button(this); button.setText(label); button.setTextSize(15); button.setAllCaps(false);
        button.setTextColor(BLUE); button.setOnClickListener(action); parent.addView(button); return button;
    }
    private Button arrow(String label, String description, View.OnClickListener action) {
        Button button = new Button(this); button.setText(label); button.setContentDescription(description);
        button.setTextSize(30); button.setTextColor(BLUE); button.setAllCaps(false); button.setPadding(0, 0, 0, 0);
        button.setMinWidth(0); button.setMinimumWidth(0); button.setBackground(background(Color.TRANSPARENT, 12));
        button.setOnClickListener(action); return button;
    }
    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private LinearLayout row() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.HORIZONTAL); return view; }
    private LinearLayout card(int color) {
        LinearLayout view = column(); view.setPadding(dp(18), dp(18), dp(18), dp(18)); view.setBackground(background(color, 18)); return view;
    }
    private GradientDrawable background(int color, int radius) {
        GradientDrawable value = new GradientDrawable(); value.setColor(color); value.setCornerRadius(dp(radius)); return value;
    }
    private void space(int height) { View view = new View(this); body.addView(view, new LinearLayout.LayoutParams(1, dp(height))); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
