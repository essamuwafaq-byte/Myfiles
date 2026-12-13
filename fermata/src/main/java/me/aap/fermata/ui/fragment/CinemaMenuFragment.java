package me.aap.fermata.ui.fragment;

import static me.aap.fermata.ui.fragment.CinemaUi.CARD;
import static me.aap.fermata.ui.fragment.CinemaUi.MUTED;
import static me.aap.fermata.ui.fragment.CinemaUi.TEXT;
import static me.aap.fermata.ui.fragment.CinemaUi.dp;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/** Car Player main menu: Watch / Library / Setup. Side by side on a wide (car) screen, stacked on a phone. */
public class CinemaMenuFragment extends MainActivityFragment {

	@Override
	public int getFragmentId() {
		return R.id.cp_menu_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getString(R.string.cp_menu);
	}

	@Override
	public boolean isRootPage() {
		return true;
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
													 @Nullable Bundle savedInstanceState) {
		Context c = inflater.getContext();
		boolean wide = c.getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
		ScrollView scroll = new ScrollView(c);
		scroll.setFillViewport(true);
		scroll.setBackgroundColor(CinemaUi.BG);
		LinearLayout root = new LinearLayout(c);
		root.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
		int p = dp(c, 16);
		root.setPadding(p, p, p, p);
		scroll.addView(root);

		MainActivityDelegate a = getActivityDelegate();

		LinearLayout watch = section(c, R.string.cp_watch_section, wide, 1.35f);
		LinearLayout live = tile(c, R.drawable.tv, R.string.cp_live_tv, R.string.cp_live_tv_sub, CinemaUi.ACCENT, CinemaUi.ON_ACCENT,
				CinemaUi.WARM, true, v -> HomeFragment.openAddon(a, HomeFragment.TV));
		watch.addView(live, rowParams(c, wide, 2f));
		watch.addView(tile(c, R.drawable.youtube, R.string.home_youtube, 0, 0xFF3A1B1D, 0xFFFF6B6B, CARD, false,
				v -> HomeFragment.openAddon(a, HomeFragment.YOUTUBE)), rowParams(c, wide, 1f));
		watch.addView(tile(c, R.drawable.video, R.string.home_videos, 0, 0xFF16302A, 0xFF7BD389, CARD, false,
				v -> a.showFragment(R.id.folders_fragment)), rowParams(c, wide, 1f));
		root.addView(watch);

		LinearLayout lib = section(c, R.string.cp_library_section, wide, 1f);
		lib.addView(tile(c, R.drawable.favorite_filled, R.string.favorites, R.string.cp_fav_sub, 0xFF3A3016, 0xFFFFC857, CARD, false,
				v -> a.showFragment(R.id.favorites_fragment)), rowParams(c, wide, 1f));
		lib.addView(tile(c, R.drawable.go_to_current, R.string.cp_continue_short, R.string.cp_continue_sub, 0xFF2E2340, 0xFFC79BFF, CARD, false,
				v -> a.goToCurrent()), rowParams(c, wide, 1f));
		lib.addView(tile(c, R.drawable.web, R.string.home_browser, R.string.cp_browser_sub, 0xFF16283D, 0xFF7FB7FF, CARD, false,
				v -> HomeFragment.openAddon(a, HomeFragment.BROWSER)), rowParams(c, wide, 1f));
		root.addView(lib);

		LinearLayout setup = section(c, R.string.cp_setup_section, wide, 1f);
		setup.addView(tile(c, R.drawable.cp_add, R.string.cp_add_tv_source, R.string.cp_add_tv_sub, CinemaUi.WARM, CinemaUi.ACCENT, CARD, false,
				v -> HomeFragment.addTvSource(a)), rowParams(c, wide, 1f));
		setup.addView(tile(c, R.drawable.settings, R.string.settings, R.string.cp_settings_sub, 0xFF2B2830, TEXT, CARD, false,
				v -> a.showFragment(R.id.settings_fragment)), rowParams(c, wide, 1f));
		setup.addView(tile(c, R.drawable.about, R.string.about, R.string.cp_about_sub, 0xFF2B2830, TEXT, CARD, false,
				v -> HomeFragment.about(c)), rowParams(c, wide, 1f));
		root.addView(setup);
		return scroll;
	}

	private static LinearLayout section(Context c, @StringRes int title, boolean wide, float weight) {
		LinearLayout s = new LinearLayout(c);
		s.setOrientation(LinearLayout.VERTICAL);
		s.setBackground(CinemaUi.round(c, CinemaUi.PANEL, 24));
		int p = dp(c, 14);
		s.setPadding(p, p, p, p);
		LinearLayout.LayoutParams lp = wide ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)
				: new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		int m = dp(c, 7);
		lp.setMargins(m, m, m, m);
		s.setLayoutParams(lp);
		TextView t = CinemaUi.text(c, c.getString(title), 13, MUTED, true);
		t.setLetterSpacing(0.08f);
		t.setPadding(dp(c, 6), 0, 0, dp(c, 10));
		s.addView(t);
		return s;
	}

	private static LinearLayout.LayoutParams rowParams(Context c, boolean wide, float weight) {
		LinearLayout.LayoutParams lp = wide ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, weight)
				: new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, weight > 1 ? 140 : 84));
		lp.bottomMargin = dp(c, 10);
		return lp;
	}

	private static LinearLayout tile(Context c, @DrawableRes int icon, @StringRes int label, @StringRes int sub,
																	 int iconBg, int iconTint, int bg, boolean big, View.OnClickListener click) {
		LinearLayout t = new LinearLayout(c);
		t.setOrientation(big ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
		t.setGravity(big ? Gravity.START | Gravity.TOP : Gravity.CENTER_VERTICAL);
		int p = dp(c, 14);
		t.setPadding(p, p, p, p);
		t.setMinimumHeight(dp(c, 64));
		CinemaUi.tappable(t, bg, 18, click);
		t.addView(CinemaUi.icon(c, icon, iconBg, iconTint, big ? 60 : 46));
		LinearLayout texts = new LinearLayout(c);
		texts.setOrientation(LinearLayout.VERTICAL);
		if (big) {
			View fill = new View(c);
			t.addView(fill, new LinearLayout.LayoutParams(1, 0, 1f));
		} else {
			texts.setPadding(dp(c, 14), 0, 0, 0);
		}
		texts.addView(CinemaUi.text(c, c.getString(label), big ? 26 : 18, TEXT, true));
		if (sub != 0) texts.addView(CinemaUi.text(c, c.getString(sub), big ? 15 : 13, 0xFFA69EA6, false));
		t.addView(texts);
		return t;
	}
}
