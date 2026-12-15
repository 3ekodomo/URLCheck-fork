package com.ekodomo.urlchecker.modules.list;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.ekodomo.urlchecker.R;
import com.ekodomo.urlchecker.activities.ModulesActivity;
import com.ekodomo.urlchecker.dialogs.MainDialog;
import com.ekodomo.urlchecker.modules.AModuleConfig;
import com.ekodomo.urlchecker.modules.AModuleData;
import com.ekodomo.urlchecker.modules.AModuleDialog;
import com.ekodomo.urlchecker.modules.AutomationRules;
import com.ekodomo.urlchecker.modules.DescriptionConfig;
import com.ekodomo.urlchecker.url.UrlData;
import com.ekodomo.urlchecker.utilities.QrCodeEncoder;
import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;

import java.util.List;

/**
 * Generates a scannable QR code offline for the current URL to easily transfer links to another device.
 */
public class QrCodeModule extends AModuleData {

    @Override
    public String getId() {
        return "qrCode";
    }

    @Override
    public int getName() {
        return R.string.mQr_name;
    }

    @Override
    public AModuleDialog getDialog(MainDialog cntx) {
        return new QrCodeDialog(cntx);
    }

    @Override
    public AModuleConfig getConfig(ModulesActivity cntx) {
        return new DescriptionConfig(R.string.mQr_desc);
    }

    @Override
    public List<AutomationRules.Automation<AModuleDialog>> getAutomations() {
        return (List<AutomationRules.Automation<AModuleDialog>>) (List<?>) QrCodeDialog.AUTOMATIONS;
    }
}

class QrCodeDialog extends AModuleDialog {

    static final List<AutomationRules.Automation<QrCodeDialog>> AUTOMATIONS = List.of(
            new AutomationRules.Automation<>("showQr", R.string.auto_showQr, QrCodeDialog::showQrDialog)
    );

    public QrCodeDialog(MainDialog dialog) {
        super(dialog);
    }

    @Override
    public int getLayoutId() {
        return R.layout.dialog_qr;
    }

    @Override
    public void onInitialize(View views) {
        views.findViewById(R.id.btn_show_qr).setOnClickListener(v -> showQrDialog());
    }

    @Override
    public void onDisplayUrl(UrlData urlData) {
        setVisibility(urlData.url != null && !urlData.url.isEmpty());
    }

    public void showQrDialog() {
        String url = getUrl();
        if (url == null || url.isEmpty()) return;

        int targetPx = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 260, getActivity().getResources().getDisplayMetrics()));
        Bitmap bitmap;
        try {
            bitmap = QrCodeEncoder.encodeBitmap(url, targetPx);
        } catch (IllegalArgumentException e) {
            Toast.makeText(getActivity(), R.string.mQr_tooLong, Toast.LENGTH_LONG).show();
            return;
        }

        int pad = Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 16, getActivity().getResources().getDisplayMetrics()));
        LinearLayout container = new LinearLayout(getActivity());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        container.setPadding(pad, pad, pad, pad / 2);

        ImageView imageView = new ImageView(getActivity());
        imageView.setImageBitmap(bitmap);
        imageView.setAdjustViewBounds(true);
        imageView.setBackgroundColor(Color.WHITE);
        imageView.setContentDescription(getActivity().getString(R.string.mQr_name));
        LinearLayout.LayoutParams imgLp = new LinearLayout.LayoutParams(targetPx, targetPx);
        imageView.setLayoutParams(imgLp);
        container.addView(imageView);

        TextView label = new TextView(getActivity());
        label.setText(url);
        label.setPadding(0, pad / 2, 0, 0);
        label.setGravity(Gravity.CENTER);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        container.addView(label);

        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.mQr_name)
                .setView(container)
                .setNeutralButton(R.string.mOpen_copyUrl, (d, w) ->
                        AndroidUtils.copyToClipboard(getActivity(), R.string.toast_copied, url))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }
}
