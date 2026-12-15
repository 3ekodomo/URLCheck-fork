package com.ekodomo.urlchecker.modules.list;

import static android.graphics.Typeface.BOLD;
import static android.graphics.Typeface.ITALIC;
import static android.text.InputType.TYPE_TEXT_VARIATION_URI;
import static android.view.KeyEvent.ACTION_DOWN;
import static android.view.KeyEvent.KEYCODE_ENTER;
import static android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
import static android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE;
import static android.view.inputmethod.EditorInfo.IME_ACTION_DONE;

import android.app.AlertDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.net.IDN;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.ModulesActivity;
import com.ekodomo.urlchecker.dialogs.MainDialog;
import com.ekodomo.urlchecker.modules.AModuleConfig;
import com.ekodomo.urlchecker.modules.AModuleData;
import com.ekodomo.urlchecker.modules.AModuleDialog;
import com.ekodomo.urlchecker.modules.DescriptionConfig;
import com.ekodomo.urlchecker.url.UrlData;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.UrlUtils;

/** This module shows the current url and allows manual editing */
public class TextInputModule extends AModuleData {

    @Override
    public String getId() {
        return "text";
    }

    @Override
    public int getName() {
        return R.string.mInput_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new TextInputDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new DescriptionConfig(R.string.mInput_desc);
    }
}

class TextInputDialog extends AModuleDialog {

    private TextView txt_url;
    private TextView txt_idnWarning;

    public TextInputDialog(MainDialog dialog) {
        super(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_text;
    }

    @Override
    public void onInitialize(View views) {
        txt_url = views.findViewById(R.id.url);
        txt_idnWarning = views.findViewById(R.id.idn_warning);

        // Show fullscreen editor with the cursor in the clicked position when clicked
        AndroidUtils.setOnClickWithPositionListener(txt_url, cursor -> showEditor(txt_url.getOffsetForPosition(cursor.first, cursor.second)));

        // Show fullscreen editor with everything selected when long clicked
        txt_url.setOnLongClickListener(v -> {
            showEditor(-1);
            return true;
        });
    }

    /**
     * Show a popup editor for the url text.
     * The cursor is placed at [position], or everything is selected if position is negative
     */
    public void showEditor(int position) {
        // init view with padding so text doesn't touch dialog edges
        int pad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 16, getActivity().getResources().getDisplayMetrics()));
        var container = new LinearLayout(getActivity());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);

        var editText = new EditText(getActivity());
        editText.setText(getUrl());
        editText.setImeOptions(IME_ACTION_DONE);
        editText.setInputType(TYPE_TEXT_VARIATION_URI);
        editText.setSingleLine(false);
        if (position >= 0 && position <= editText.length()) editText.setSelection(position);
        else editText.setSelection(0, editText.length());
        editText.requestFocus();
        container.addView(editText);

        var quickBar = new LinearLayout(getActivity());
        quickBar.setOrientation(LinearLayout.HORIZONTAL);
        var btnDecode = new Button(getActivity(), null, android.R.attr.buttonBarButtonStyle);
        btnDecode.setText(R.string.mInput_decodeUrl);
        btnDecode.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnDecode.setOnClickListener(v -> {
            String decoded = UrlUtils.decode(editText.getText().toString());
            editText.setText(decoded);
            editText.setSelection(decoded.length());
        });

        var btnCopyHost = new Button(getActivity(), null, android.R.attr.buttonBarButtonStyle);
        btnCopyHost.setText(R.string.mInput_copyHost);
        btnCopyHost.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnCopyHost.setOnClickListener(v -> {
            String host = Uri.parse(editText.getText().toString().trim()).getHost();
            if (host != null && !host.isEmpty()) {
                AndroidUtils.copyToClipboard(getActivity(),
                        getActivity().getString(R.string.mInput_hostCopied, host), host);
            } else {
                Toast.makeText(getActivity(), R.string.invalid, Toast.LENGTH_SHORT).show();
            }
        });
        var btnBookmark = new Button(getActivity(), null, android.R.attr.buttonBarButtonStyle);
        boolean initialStarred = com.ekodomo.urlchecker.utilities.RecentLinksStore.isStarred(getActivity(), getUrl());
        btnBookmark.setText(initialStarred ? R.string.mInput_saved : R.string.mInput_save);
        btnBookmark.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        btnBookmark.setOnClickListener(v -> {
            String target = editText.getText().toString().trim();
            if (target.isEmpty()) return;
            boolean starred = com.ekodomo.urlchecker.utilities.RecentLinksStore.toggleStar(getActivity(), target);
            btnBookmark.setText(starred ? R.string.mInput_saved : R.string.mInput_save);
            Toast.makeText(getActivity(),
                    starred ? R.string.recent_starredToast : R.string.recent_unstarredToast,
                    Toast.LENGTH_SHORT).show();
        });

        quickBar.addView(btnDecode);
        quickBar.addView(btnCopyHost);
        quickBar.addView(btnBookmark);
        container.addView(quickBar);

        // init dialog
        DialogInterface.OnClickListener accept = (d, w) -> setUrl(new UrlData(editText.getText().toString()).disableUpdates());
        var dialog = new AlertDialog.Builder(getActivity())
                .setView(container)
                .setPositiveButton(android.R.string.ok, accept)
                .setNeutralButton(R.string.btn_paste, null)
                .setNegativeButton(android.R.string.cancel, null)
                .setCancelable(true)
                .create();

        // resize with keyboard
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(SOFT_INPUT_STATE_VISIBLE | SOFT_INPUT_ADJUST_RESIZE);

        // accept on done/enter
        editText.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == IME_ACTION_DONE || (event != null && event.getAction() == ACTION_DOWN && event.getKeyCode() == KEYCODE_ENTER)) {
                accept.onClick(null, 0);
                dialog.dismiss();
                return true;
            }
            return false;
        });

        // show
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            var cm = (ClipboardManager) getActivity().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                var clip = cm.getPrimaryClip().getItemAt(0).coerceToText(getActivity());
                if (clip != null) {
                    editText.setText(clip.toString());
                    editText.setSelection(editText.length());
                }
            }
        });
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        txt_url.setText(getSpannableUriText(urlData.url));
        updateIdnWarning(urlData.url);
    }

    private void updateIdnWarning(String url) {
        if (txt_idnWarning == null) return;
        try {
            String host = Uri.parse(url).getHost();
            if (host != null && host.toLowerCase().contains("xn--")) {
                String unicode = IDN.toUnicode(host);
                if (!unicode.equalsIgnoreCase(host)) {
                    txt_idnWarning.setText(getActivity().getString(R.string.mInput_punycode, unicode));
                    AndroidUtils.setRoundedColor(R.color.warning, txt_idnWarning);
                    txt_idnWarning.setVisibility(View.VISIBLE);
                    return;
                }
            }
        } catch (Exception ignored) {
        }
        txt_idnWarning.setVisibility(View.GONE);
    }

    private CharSequence getSpannableUriText(String rawUri) {
        var str = new SpannableStringBuilder(rawUri);

        // bold host
        try {
            var start = rawUri.indexOf("://");
            if (start != -1) {
                start += 3;
                var end = rawUri.indexOf("/", start);
                if (end == -1) end = rawUri.length();

                var userinfo = rawUri.indexOf("@", start);
                if (userinfo != -1 && userinfo < end) start = userinfo + 1;

                var port = rawUri.lastIndexOf(":", end);
                if (port != -1 && port > start) end = port;

                str.setSpan(new StyleSpan(BOLD), start, end, Spannable.SPAN_INCLUSIVE_EXCLUSIVE);
            }
        } catch (Exception e) {
            AndroidUtils.assertError("Unable to set host as bold", e);
        }

        // italic query+fragment
        try {
            var start = rawUri.indexOf("?");
            if (start == -1) start = rawUri.indexOf("#");
            if (start != -1)
                str.setSpan(new StyleSpan(ITALIC), start, rawUri.length(), Spannable.SPAN_INCLUSIVE_EXCLUSIVE);
        } catch (Exception e) {
            AndroidUtils.assertError("Unable to set query+fragment as italic", e);
        }

        return str;
    }
}
