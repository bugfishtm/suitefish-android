package com.suitefish.suitefishapk.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Toast;

import com.suitefish.suitefishapk.R;

/** Buttons that open a web page in the browser. */
final class Links {

    private Links() {
    }

    static void bind(View root, int buttonId, int urlRes) {
        root.findViewById(buttonId).setOnClickListener(v -> open(v.getContext(), v.getContext().getString(urlRes)));
    }

    private static void open(Context ctx, String url) {
        try {
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(ctx, ctx.getString(R.string.no_app_for_link, url), Toast.LENGTH_LONG).show();
        }
    }
}
