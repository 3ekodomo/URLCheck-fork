package com.ekodomo.urlchecker.modules.list;

import android.content.Context;
import android.view.View;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.ModulesActivity;
import com.ekodomo.urlchecker.dialogs.MainDialog;
import com.ekodomo.urlchecker.modules.AModuleConfig;
import com.ekodomo.urlchecker.modules.AModuleData;
import com.ekodomo.urlchecker.modules.AModuleDialog;
import com.ekodomo.urlchecker.url.UrlData;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.BoolPref;
import com.ekodomo.urlchecker.utilities.generics.GenericPref.StringPref;
import com.ekodomo.urlchecker.utilities.methods.JavaUtils.Function;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public class BlockerModule extends AModuleData {

    public static BoolPref ASK_BEFORE_CLOSE_PREF(Context cntx) {
        return new BoolPref("blocker_ask", false, cntx);
    }

    @Override
    public String getId() {
        return "blocker";
    }

    @Override
    public int getName() {
        return R.string.mBlocker_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new BlockerDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new BlockerConfig(cntx);
    }
}

class BlockerConfig extends AModuleConfig {

    public BlockerConfig(ModulesActivity activity) {
        super(activity);
    }

    @Override
    public int getLayoutId() {
        return R.layout.config_blocker;
    }

    @Override
    public void onInitialize(View views) {
        new StringPref("blocker_rules", "", getActivity()).attachToEditText(views.findViewById(R.id.rules));
        BlockerModule.ASK_BEFORE_CLOSE_PREF(getActivity()).attachToSwitch(views.findViewById(R.id.blocker_ask));
    }
}

class BlockerDialog extends AModuleDialog {

    private final StringPref rulesPref;
    private final BoolPref askPref;
    private View blockedBanner;
    private View blockerActions;
    private String bypassedUrl;

    public BlockerDialog(MainDialog dialog) {
        super(dialog);
        rulesPref = new StringPref("blocker_rules", "", dialog);
        askPref = BlockerModule.ASK_BEFORE_CLOSE_PREF(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_blocker;
    }

    @Override
    public void onInitialize(View views) {
        blockedBanner = views.findViewById(R.id.text);
        blockerActions = views.findViewById(R.id.blocker_actions);
        if (blockedBanner != null) blockedBanner.setVisibility(View.GONE);
        if (blockerActions != null) blockerActions.setVisibility(View.GONE);
        views.findViewById(R.id.btn_blocker_close).setOnClickListener(v -> getActivity().finish());
        views.findViewById(R.id.btn_blocker_allow).setOnClickListener(v -> {
            bypassedUrl = getUrl();
            if (blockedBanner != null) blockedBanner.setVisibility(View.GONE);
            if (blockerActions != null) blockerActions.setVisibility(View.GONE);
            setVisibility(false);
        });
        setVisibility(false);
    }

    @Override
    public void onModifyUrl(UrlData urlData, Function<UrlData, Boolean> setNewUrl) {
        String url = urlData.url;
        if (url != null && url.equals(bypassedUrl)) {
            hideBlockedUi();
            return;
        }
        String rulesStr = rulesPref.get();
        if (rulesStr.isEmpty() || url == null || url.isEmpty()) {
            hideBlockedUi();
            return;
        }

        String host = "";
        try {
            host = new URL(url).getHost();
        } catch (MalformedURLException ignored) {
        }

        String[] rules = rulesStr.split("\n");
        boolean blocked = false;

        for (String rule : rules) {
            rule = rule.trim();
            if (rule.isEmpty() || rule.startsWith("#")) continue;

            String regex = rule.replace("\\", "\\\\")
                    .replace(".", "\\.").replace("+", "\\+")
                    .replace("[", "\\[").replace("]", "\\]")
                    .replace("{", "\\{").replace("}", "\\}")
                    .replace("(", "\\(").replace(")", "\\)")
                    .replace("^", "\\^").replace("$", "\\$")
                    .replace("|", "\\|").replace("?", ".").replace("*", ".*");

            try {
                Pattern pattern = Pattern.compile("^" + regex + "$", Pattern.CASE_INSENSITIVE);
                if (pattern.matcher(url).matches() || (!host.isEmpty() && pattern.matcher(host).matches())) {
                    blocked = true;
                    break;
                }
            } catch (PatternSyntaxException ignored) {
            }
        }

        if (blocked) {
            if (askPref.get()) {
                if (blockedBanner != null) blockedBanner.setVisibility(View.VISIBLE);
                if (blockerActions != null) blockerActions.setVisibility(View.VISIBLE);
                setVisibility(true);
            } else {
                if (blockedBanner != null) blockedBanner.setVisibility(View.VISIBLE);
                setVisibility(true);
                Toast.makeText(getActivity(), R.string.mBlocker_blocked, Toast.LENGTH_LONG).show();
                getActivity().finish();
            }
        } else {
            hideBlockedUi();
        }
    }

    private void hideBlockedUi() {
        if (blockedBanner != null) blockedBanner.setVisibility(View.GONE);
        if (blockerActions != null) blockerActions.setVisibility(View.GONE);
        setVisibility(false);
    }
}
