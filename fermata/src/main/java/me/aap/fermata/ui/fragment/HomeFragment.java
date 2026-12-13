package me.aap.fermata.ui.fragment;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import me.aap.fermata.R;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.addon.FermataFragmentAddon;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.log.Log;

/**
 * Car Player home: four big tiles (TV, YouTube, phone videos, browser) instead of the folder list.
 * Built in code, no layout XML: one screen, nothing to inflate. Addons are enabled on first tap.
 */
public class HomeFragment extends MainActivityFragment {
	static final String TV = "me.aap.fermata.addon.tv.TvAddon";
	static final String YOUTUBE = "me.aap.fermata.addon.web.yt.YoutubeAddon";
	static final String BROWSER = "me.aap.fermata.addon.web.WebBrowserAddon";

	@Override
	public int getFragmentId() {
		return R.id.home_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getString(R.string.home);
	}

	@Override
	public boolean isRootPage() {
		return true;
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
													 @Nullable Bundle savedInstanceState) {
		Context ctx = inflater.getContext();
		LinearLayout root = new LinearLayout(ctx);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setBackgroundColor(Color.rgb(0x0B, 0x0F, 0x1A));
		int pad = dp(ctx, 16);
		root.setPadding(pad, pad, pad, pad);

		LinearLayout row1 = row(ctx);
		row1.addView(tile(ctx, R.drawable.tv, R.string.home_tv, 0xFF1E3A8A, v -> openAddon(TV)));
		row1.addView(tile(ctx, R.drawable.youtube, R.string.home_youtube, 0xFF7F1D1D, v -> openAddon(YOUTUBE)));
		LinearLayout row2 = row(ctx);
		row2.addView(tile(ctx, R.drawable.video, R.string.home_videos, 0xFF14532D,
				v -> getActivityDelegate().showFragment(R.id.folders_fragment)));
		row2.addView(tile(ctx, R.drawable.web, R.string.home_browser, 0xFF3B1F6B, v -> openAddon(BROWSER)));
		root.addView(row1);
		root.addView(row2);
		return root;
	}

	private void openAddon(String className) {
		MainActivityDelegate a = getActivityDelegate();
		AddonManager.get().getOrInstallAddon(className).main().onCompletion((addon, err) -> {
			if (addon instanceof FermataFragmentAddon) {
				a.showFragment(((FermataFragmentAddon) addon).getFragmentId());
			} else {
				Log.e(err, "Home: failed to open ", className);
			}
		});
	}

	private static LinearLayout row(Context ctx) {
		LinearLayout r = new LinearLayout(ctx);
		r.setOrientation(LinearLayout.HORIZONTAL);
		r.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
		return r;
	}

	private static View tile(Context ctx, @DrawableRes int icon, @StringRes int label, int color,
													 View.OnClickListener click) {
		int m = dp(ctx, 8);
		LinearLayout t = new LinearLayout(ctx);
		t.setOrientation(LinearLayout.VERTICAL);
		t.setGravity(Gravity.CENTER);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
		lp.setMargins(m, m, m, m);
		t.setLayoutParams(lp);

		GradientDrawable bg = new GradientDrawable();
		bg.setColor(color);
		bg.setCornerRadius(dp(ctx, 24));
		t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), bg, null));
		t.setClickable(true);
		t.setFocusable(true);
		t.setOnClickListener(click);

		ImageView i = new ImageView(ctx);
		i.setImageResource(icon);
		i.setImageTintList(ColorStateList.valueOf(Color.WHITE));
		int size = dp(ctx, 72);
		t.addView(i, new LinearLayout.LayoutParams(size, size));

		TextView l = new TextView(ctx);
		l.setText(label);
		l.setTextColor(Color.WHITE);
		l.setTypeface(Typeface.DEFAULT_BOLD);
		l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
		l.setGravity(Gravity.CENTER);
		l.setPadding(0, dp(ctx, 12), 0, 0);
		t.addView(l);
		return t;
	}

	private static int dp(Context ctx, int v) {
		return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
				ctx.getResources().getDisplayMetrics()));
	}
}
