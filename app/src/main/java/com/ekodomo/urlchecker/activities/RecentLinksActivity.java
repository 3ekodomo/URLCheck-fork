package com.ekodomo.urlchecker.activities;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.utilities.AndroidSettings;
import com.ekodomo.urlchecker.utilities.DialogCustomization;
import com.ekodomo.urlchecker.utilities.RecentLinksStore;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.LocaleUtils;
import com.ekodomo.urlchecker.utilities.methods.PackageUtils;
import com.ekodomo.urlchecker.utilities.wrappers.DefaultTextWatcher;

import java.util.List;
import java.util.Locale;

/**
 * Displays recently inspected links and starred bookmarks with search, filter, and quick actions.
 */
public class RecentLinksActivity extends Activity {

    private EditText searchBox;
    private Button btnAll;
    private Button btnStarred;
    private TextView emptyView;
    private LinearLayout listContainer;

    private boolean starredOnly = false;
    private String query = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidSettings.setTheme(this, false);
        LocaleUtils.setLocale(this);
        setContentView(R.layout.activity_recent_links);
        DialogCustomization.applyActivityBackground(this);
        setTitle(R.string.a_recentLinks);
        AndroidUtils.configureUp(this);

        searchBox = findViewById(R.id.recent_search);
        btnAll = findViewById(R.id.btn_filter_all);
        btnStarred = findViewById(R.id.btn_filter_starred);
        emptyView = findViewById(R.id.recent_empty);
        listContainer = findViewById(R.id.recent_list);

        searchBox.addTextChangedListener(new DefaultTextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                renderList();
            }
        });

        btnAll.setOnClickListener(v -> {
            starredOnly = false;
            updateFilterButtons();
            renderList();
        });

        btnStarred.setOnClickListener(v -> {
            starredOnly = true;
            updateFilterButtons();
            renderList();
        });

        findViewById(R.id.btn_clear_recent).setOnClickListener(v -> confirmClear());

        updateFilterButtons();
        renderList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderList();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void updateFilterButtons() {
        btnAll.setTypeface(null, starredOnly ? Typeface.NORMAL : Typeface.BOLD);
        btnStarred.setTypeface(null, starredOnly ? Typeface.BOLD : Typeface.NORMAL);
        btnAll.setAlpha(starredOnly ? 0.65f : 1f);
        btnStarred.setAlpha(starredOnly ? 1f : 0.65f);
    }

    private void renderList() {
        listContainer.removeAllViews();
        List<RecentLinksStore.Entry> entries = RecentLinksStore.getAll(this);

        int pad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 10, getResources().getDisplayMetrics()));
        int gap = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 8, getResources().getDisplayMetrics()));
        int minTouch = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 48, getResources().getDisplayMetrics()));

        int shown = 0;
        for (RecentLinksStore.Entry entry : entries) {
            if (starredOnly && !entry.starred()) continue;
            if (!query.isEmpty() && !entry.url().toLowerCase(Locale.ROOT).contains(query)) continue;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardLp.bottomMargin = gap;
            card.setLayoutParams(cardLp);
            DialogCustomization.applyModuleCard(card, this);
            DialogCustomization.attachLiquidPressFeedback(card);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView urlTv = new TextView(this);
            urlTv.setText(entry.url());
            urlTv.setMaxLines(2);
            urlTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            urlTv.setTypeface(null, Typeface.BOLD);
            textCol.addView(urlTv);

            TextView timeTv = new TextView(this);
            timeTv.setText(AndroidUtils.formatMillis(entry.timestamp(), this));
            timeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            timeTv.setAlpha(0.75f);
            textCol.addView(timeTv);

            card.addView(textCol);

            Button starBtn = new Button(this, null, android.R.attr.buttonBarButtonStyle);
            starBtn.setText(entry.starred() ? "★" : "☆");
            starBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
            starBtn.setMinWidth(minTouch);
            starBtn.setMinimumWidth(minTouch);
            starBtn.setMinHeight(minTouch);
            starBtn.setMinimumHeight(minTouch);
            starBtn.setContentDescription(getString(entry.starred() ? R.string.recent_unstar : R.string.recent_star));
            starBtn.setOnClickListener(v -> {
                RecentLinksStore.toggleStar(this, entry.url());
                renderList();
            });
            card.addView(starBtn);

            card.setOnClickListener(v -> openInDialog(entry.url()));
            card.setOnLongClickListener(v -> {
                showEntryActions(entry);
                return true;
            });

            listContainer.addView(card);
            shown++;
        }

        emptyView.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
    }

    private void openInDialog(String url) {
        PackageUtils.startActivity(
                new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(getPackageName()),
                R.string.toast_noApp,
                this
        );
    }

    private void showEntryActions(RecentLinksStore.Entry entry) {
        String[] actions = {
                getString(R.string.recent_actionInspect),
                getString(entry.starred() ? R.string.recent_unstar : R.string.recent_star),
                getString(R.string.mOpen_copyUrl),
                getString(R.string.recent_delete)
        };
        new AlertDialog.Builder(this)
                .setTitle(entry.url())
                .setItems(actions, (d, which) -> {
                    switch (which) {
                        case 0 -> openInDialog(entry.url());
                        case 1 -> {
                            RecentLinksStore.toggleStar(this, entry.url());
                            renderList();
                        }
                        case 2 -> AndroidUtils.copyToClipboard(this, R.string.toast_copied, entry.url());
                        case 3 -> {
                            RecentLinksStore.remove(this, entry.url());
                            renderList();
                        }
                    }
                })
                .show();
    }

    private void confirmClear() {
        String[] options = {
                getString(R.string.recent_clearUnstarred),
                getString(R.string.recent_clearAll)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.recent_clear)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        RecentLinksStore.clearUnstarred(this);
                    } else {
                        RecentLinksStore.clearAll(this);
                    }
                    Toast.makeText(this, R.string.recent_cleared, Toast.LENGTH_SHORT).show();
                    renderList();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
