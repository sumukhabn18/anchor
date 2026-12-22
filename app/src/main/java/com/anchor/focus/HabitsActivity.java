package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Habit tracker: anchored cues, never-miss-twice chains, decaying momentum, identity votes and insights. */
public final class HabitsActivity extends Activity {
    static final String EXTRA_NEW = "com.anchor.focus.NEW_HABIT";
    private static final int BG = 0xFF0A1014, MINT = 0xFF9BEFBC, TEXT = 0xFFEAF6EF, MUTED = 0xFFABBDB7, AMBER = 0xFFF2C46D;
    private static final String[] FREQUENCY = {"Every day", "6× a week", "5× a week", "4× a week", "3× a week", "2× a week", "1× a week"};
    private AmbientMotionView atmosphere;
    private LinearLayout list; private TextView summary; private HabitMapView map;
    private LinearLayout overview; private HabitChartView ring, trend; private TextView today;

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL)); return t;
    }
    private Button button(String title, boolean primary) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false); b.setTextSize(15);
        b.setTextColor(primary ? 0xFF0B1A17 : TEXT); b.setMinHeight(dp(50));
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            primary ? new int[]{0xFFB8F5CF, 0xFF7FDDA9} : new int[]{0xFF27434A, 0xFF182D36});
        gd.setCornerRadius(dp(16)); if (!primary) gd.setStroke(dp(1), 0xFF3D675D);
        b.setBackground(gd); AnchorMotion.touch(b); return b;
    }
    private void space(LinearLayout box, int h) { box.addView(new View(this), new LinearLayout.LayoutParams(1, dp(h))); }
    private LinearLayout vertical() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); return b; }
    private LinearLayout row() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.HORIZONTAL); b.setGravity(Gravity.CENTER_VERTICAL); return b; }
    private GradientDrawable surface() {
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF213B43, 0xFF152A31});
        gd.setCornerRadius(dp(22)); gd.setStroke(dp(1), 0xFF3E5F5B); return gd;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        ScrollView scroller = new ScrollView(this); scroller.setFillViewport(true);
        LinearLayout root = vertical(); root.setBackgroundColor(Color.TRANSPARENT); root.setPadding(dp(20), dp(24), dp(20), dp(34));
        scroller.addView(root);
        FrameLayout frame = new FrameLayout(this);
        atmosphere = new AmbientMotionView(this); atmosphere.setMode(1);
        frame.addView(atmosphere, new FrameLayout.LayoutParams(-1, -1));
        frame.addView(scroller, new FrameLayout.LayoutParams(-1, -1));
        frame.setBackgroundColor(BG); setContentView(frame);

        TextView back = text("‹  Home", 16, MINT, false); back.setPadding(0, dp(10), 0, dp(10));
        root.addView(back); back.setOnClickListener(v -> finish()); space(root, 16);
        root.addView(text("Habits", 32, TEXT, true)); space(root, 8);
        summary = text("", 15, MUTED, false); root.addView(summary); space(root, 18);

        overview = vertical(); overview.setBackground(surface()); overview.setPadding(dp(18), dp(16), dp(18), dp(14));
        LinearLayout head = row(); ring = new HabitChartView(this); head.addView(ring, new LinearLayout.LayoutParams(dp(84), dp(84)));
        today = text("", 15, TEXT, false); today.setPadding(dp(16), 0, 0, 0); head.addView(today, new LinearLayout.LayoutParams(0, -2, 1));
        overview.addView(head); space(overview, 14); overview.addView(text("OVERALL MOMENTUM", 11, MINT, true)); space(overview, 6);
        trend = new HabitChartView(this); overview.addView(trend, new LinearLayout.LayoutParams(-1, dp(160)));
        LinearLayout.LayoutParams overviewParams = new LinearLayout.LayoutParams(-1, -2); overviewParams.bottomMargin = dp(18); root.addView(overview, overviewParams);

        LinearLayout mapCard = vertical(); mapCard.setBackground(surface()); mapCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        mapCard.addView(text("CONSISTENCY  ·  LAST 18 WEEKS", 11, MINT, true)); space(mapCard, 10);
        map = new HabitMapView(this); mapCard.addView(map, new LinearLayout.LayoutParams(-1, dp(150)));
        root.addView(mapCard); space(root, 18);

        Button add = button("+  New habit", true); root.addView(add); add.setOnClickListener(v -> edit(null));
        space(root, 18); list = vertical(); root.addView(list); space(root, 14);
        root.addView(text("Never miss twice: one missed day bends your chain, two in a row break it. "
            + "Momentum rises with every check-in and fades slowly, so one bad day never erases weeks of work. "
            + "Habits done a few times a week only count the gaps you can't afford.", 13, MUTED, false));
        if (getIntent().getBooleanExtra(EXTRA_NEW, false)) root.post(() -> edit(null));
    }
    @Override protected void onResume() { super.onResume(); render(); if (atmosphere != null) atmosphere.resume(); }
    @Override protected void onPause() { if (atmosphere != null) atmosphere.pause(); super.onPause(); }

    private void render() {
        List<HabitStore.Habit> habits = HabitStore.all(this);
        int done = HabitStore.doneToday(habits);
        summary.setText(habits.isEmpty() ? "Anchor a new habit to something you already do every day."
            : done + " of " + habits.size() + " handled today  ·  overall momentum " + HabitStore.overallMomentum(habits));
        overview.setVisibility(habits.isEmpty() ? View.GONE : View.VISIBLE);
        if (!habits.isEmpty()) {
            ring.set(new HabitChartView.Data(HabitChartView.RING, new float[]{done}, habits.size(), null, null, ""), "Handled today");
            int left = habits.size() - done; today.setText(left == 0 ? "Everything is handled today." : left + (left == 1 ? " habit" : " habits") + " left today.");
            trend.set(HabitChartView.momentum(HabitStore.overallSeries(habits, HabitStore.span(habits, 90))), "Overall momentum");
        }
        map.set(HabitStore.map(habits, null, 18), 18);
        list.removeAllViews();
        if (habits.isEmpty()) { starters(); return; }
        for (HabitStore.Habit h : habits) { list.addView(card(h, habits)); space(list, 14); }
    }

    private void starters() {
        list.addView(text("START WITH ONE", 11, MINT, true)); space(list, 8);
        Object[][] ideas = {
            {"💧", "Drink water", 8, "glasses", 7, false, "I wake up", "takes care of my body"},
            {"📖", "Read", 10, "pages", 7, false, "I get into bed", "a reader"},
            {"🧘", "Meditate", 1, "", 7, false, "I pour my morning coffee", "calm under pressure"},
            {"🏃", "Exercise", 1, "", 3, false, "I finish work", "an athlete"},
            {"📵", "No phone in bed", 1, "", 7, true, "I turn off the light", "in control of my attention"}};
        for (Object[] idea : ideas) {
            TextView t = text(idea[0] + "   " + idea[1], 16, TEXT, false); t.setPadding(dp(16), dp(14), dp(16), dp(14));
            t.setBackground(surface()); AnchorMotion.touch(t);
            t.setOnClickListener(v -> { HabitStore.Habit h = new HabitStore.Habit();
                h.icon = (String) idea[0]; h.name = (String) idea[1]; h.target = (int) idea[2]; h.unit = (String) idea[3];
                h.perWeek = (int) idea[4]; h.quit = (boolean) idea[5]; h.cue = (String) idea[6]; h.identity = (String) idea[7];
                edit(h); });
            list.addView(t); space(list, 8);
        }
    }

    private View card(HabitStore.Habit h, List<HabitStore.Habit> all) {
        LinearLayout card = vertical(); card.setBackground(surface()); card.setPadding(dp(18), dp(16), dp(18), dp(16));
        int[] chain = h.chain(); int momentum = h.momentum(), trend = momentum - h.momentumWeekAgo();

        LinearLayout top = row();
        TextView icon = text(h.icon, 28, TEXT, false); top.addView(icon, new LinearLayout.LayoutParams(dp(48), -2));
        LinearLayout names = vertical();
        names.addView(text(h.name, 19, TEXT, true));
        String plan = h.quit ? "Quit · stay clean" : (h.perWeek == 7 ? "Every day" : h.perWeek + "× a week")
            + (h.target > 1 ? "  ·  " + h.target + (h.unit.isEmpty() ? " times" : " " + h.unit) : "");
        names.addView(text(plan, 13, MUTED, false));
        top.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout score = vertical(); score.setGravity(Gravity.END);
        score.addView(text(String.valueOf(momentum), 26, MINT, true));
        score.addView(text("MOMENTUM " + (trend > 0 ? "↑" + trend : trend < 0 ? "↓" + -trend : "→"), 10, MUTED, true));
        top.addView(score); card.addView(top);

        if (!h.cue.isEmpty()) { space(card, 10); card.addView(text("⚓  After " + h.cue + "  →  " + h.name.toLowerCase(Locale.getDefault()), 14, 0xFFCFE3DA, false)); }
        space(card, 10);
        card.addView(text("🔥  " + chain[0] + (h.quit ? "-day clean run" : "-day chain") + "  ·  best " + chain[1], 15, TEXT, false));
        if (chain[2] == 1 && !h.coveredToday()) { space(card, 6);
            card.addView(text(h.quit ? "You slipped yesterday. One slip isn't a relapse — stay clean today." : "Missed yesterday. Never miss twice — today saves the chain.", 13, AMBER, true)); }
        space(card, 6);
        card.addView(text("🗳  " + h.votes() + (h.identity.isEmpty() ? (h.quit ? " clean days" : " check-ins") : " votes for: I am " + h.identity), 13, MUTED, false));
        StringBuilder insight = new StringBuilder();
        int typical = HabitMath.typicalMinute(h.minutes); if (typical >= 0) insight.append("Usually around ").append(HabitStore.time(typical));
        DayOfWeek weak = HabitMath.weakDay(h.log, h.start, java.time.LocalDate.now(), h.target, h.perWeek, h.quit);
        if (weak != null) insight.append(insight.length() > 0 ? "  ·  " : "").append(weak.getDisplayName(TextStyle.FULL, Locale.getDefault())).append("s are your weak spot");
        if (insight.length() > 0) { space(card, 6); card.addView(text("✦  " + insight, 13, MUTED, false)); }

        space(card, 12); HabitMapView mini = new HabitMapView(this); mini.set(HabitStore.map(all, h, 12), 12);
        card.addView(mini, new LinearLayout.LayoutParams(-1, dp(78))); space(card, 12);

        LinearLayout actions = row();
        if (h.quit) {
            int slips = h.today();
            TextView status = text(slips == 0 ? "✓  Clean today" : "Slipped today" + (slips > 1 ? " (" + slips + ")" : ""), 15, slips == 0 ? MINT : AMBER, true);
            actions.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
            Button slip = button(slips == 0 ? "I slipped" : "Undo slip", false); actions.addView(slip);
            slip.setOnClickListener(v -> { if (slips > 0) { HabitStore.adjust(this, h.id, -1); render(); return; }
                new AlertDialog.Builder(this).setTitle("Log a slip?").setMessage("Honest tracking beats a perfect-looking streak. One slip only bends the chain.")
                    .setNegativeButton("Cancel", null).setPositiveButton("Log slip", (d, w) -> { HabitStore.adjust(this, h.id, 1); render(); }).show(); });
        } else {
            int n = h.today(); boolean done = n >= h.target;
            Button check = button(done ? "✓  Done today" : h.target > 1 ? "+1   " + n + " / " + h.target + (h.unit.isEmpty() ? "" : " " + h.unit) : "✓  Check in", !done);
            actions.addView(check, new LinearLayout.LayoutParams(0, -2, 1));
            check.setContentDescription(done ? h.name + " done today. Tap to clear today." : "Check in " + h.name);
            check.setOnClickListener(v -> AnchorMotion.success(check, () -> { HabitStore.tap(this, h.id); render(); }));
            if (n > 0 && h.target > 1) { Button minus = button("−", false); minus.setContentDescription("Remove one");
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(58), -2); lp.leftMargin = dp(8); actions.addView(minus, lp);
                minus.setOnClickListener(v -> { HabitStore.adjust(this, h.id, -1); render(); }); }
        }
        card.addView(actions);
        card.setOnLongClickListener(v -> { options(h); return true; });
        Runnable graphs = () -> startActivity(new android.content.Intent(this, HabitDetailActivity.class).putExtra(HabitDetailActivity.EXTRA_ID, h.id));
        card.setOnClickListener(v -> graphs.run());
        LinearLayout links = row();
        TextView see = text("See graphs  ›", 14, MINT, true); see.setGravity(Gravity.CENTER_VERTICAL); see.setMinHeight(dp(48)); see.setOnClickListener(v -> graphs.run());
        links.addView(see, new LinearLayout.LayoutParams(0, -2, 1));
        TextView more = text("Edit · delete  ›", 12, MUTED, false); more.setMinHeight(dp(48)); more.setGravity(Gravity.CENTER_VERTICAL);
        more.setOnClickListener(v -> options(h)); links.addView(more); card.addView(links);
        return card;
    }

    private void options(HabitStore.Habit h) {
        new AlertDialog.Builder(this).setTitle(h.name).setItems(new String[]{"Edit habit", "Delete habit"}, (d, i) -> {
            if (i == 0) edit(h);
            else new AlertDialog.Builder(this).setTitle("Delete " + h.name + "?").setMessage("Its whole history goes with it. This cannot be undone.")
                .setNegativeButton("Cancel", null).setPositiveButton("Delete", (x, y) -> { HabitStore.delete(this, h.id); render(); }).show();
        }).show();
    }

    private EditText field(LinearLayout box, String label, String value, String hint) {
        box.addView(text(label, 12, MINT, true));
        EditText e = new EditText(this); e.setText(value); e.setHint(hint); e.setTextColor(TEXT); e.setHintTextColor(0xFF6F8580);
        box.addView(e); space(box, 8); return e;
    }
    private void edit(HabitStore.Habit existing) {
        boolean isNew = existing == null || HabitStore.find(this, existing.id) == null;
        HabitStore.Habit h = existing == null ? new HabitStore.Habit() : existing;
        LinearLayout box = vertical(); box.setPadding(dp(22), dp(12), dp(22), 0);
        Spinner kind = new Spinner(this);
        kind.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Build a habit", "Quit a habit"}));
        kind.setSelection(h.quit ? 1 : 0); box.addView(kind); space(box, 8);
        EditText name = field(box, "HABIT", h.name, "Read, Drink water, No sugar…");
        EditText icon = field(box, "ICON (ONE EMOJI)", h.icon, "◎");
        EditText cue = field(box, "ANCHOR CUE · AFTER…", h.cue, "I pour my morning coffee");
        EditText identity = field(box, "IDENTITY · I AM…", h.identity, "a reader");
        EditText target = field(box, "DAILY TARGET", String.valueOf(h.target), "1"); target.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText unit = field(box, "UNIT (OPTIONAL)", h.unit, "pages, glasses, minutes");
        box.addView(text("HOW OFTEN", 12, MINT, true));
        Spinner often = new Spinner(this);
        often.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, FREQUENCY));
        often.setSelection(7 - h.perWeek); box.addView(often);
        ScrollView scroll = new ScrollView(this); scroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(isNew ? "New habit" : "Edit habit").setView(scroll)
            .setNegativeButton("Cancel", null).setPositiveButton("Save", null).create();
        dialog.setOnShowListener(x -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { name.setError("Name the habit"); return; }
            int t; try { t = Integer.parseInt(target.getText().toString().trim()); } catch (NumberFormatException e) { t = 1; }
            h.name = n.length() > 60 ? n.substring(0, 60) : n;
            String ic = icon.getText().toString().trim(); h.icon = ic.isEmpty() ? "◎" : ic.substring(0, Math.min(ic.length(), 4));
            h.cue = cue.getText().toString().trim(); h.identity = identity.getText().toString().trim();
            h.quit = kind.getSelectedItemPosition() == 1; h.target = h.quit ? 1 : Math.max(1, Math.min(999, t));
            h.unit = h.quit ? "" : unit.getText().toString().trim(); h.perWeek = h.quit ? 7 : 7 - often.getSelectedItemPosition();
            HabitStore.put(this, h); dialog.dismiss(); render();
        }));
        dialog.show();
    }
}
