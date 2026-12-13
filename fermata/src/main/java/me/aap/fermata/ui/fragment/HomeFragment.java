package me.aap.fermata.ui.fragment;

import static me.aap.fermata.ui.fragment.CinemaUi.ACCENT;
import static me.aap.fermata.ui.fragment.CinemaUi.CARD;
import static me.aap.fermata.ui.fragment.CinemaUi.MUTED;
import static me.aap.fermata.ui.fragment.CinemaUi.ON_ACCENT;
import static me.aap.fermata.ui.fragment.CinemaUi.TEXT;
import static me.aap.fermata.ui.fragment.CinemaUi.dp;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.lang.reflect.Method;
import java.util.List;

import me.aap.fermata.BuildConfig;
import me.aap.fermata.R;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.addon.FermataFragmentAddon;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.log.Log;
import me.aap.utils.ui.UiUtils;
import me.aap.utils.ui.fragment.ActivityFragment;

/**
 * Car Player home ("Cinema"): a Continue-watching banner for the last played channel or video, and a row of
 * favourites. Built in code; the Menu screen ({@link CinemaMenuFragment}) holds everything else.
 */
public class HomeFragment extends MainActivityFragment {
	static final String TV = "me.aap.fermata.addon.tv.TvAddon";
	static final String YOUTUBE = "me.aap.fermata.addon.web.yt.YoutubeAddon";
	static final String BROWSER = "me.aap.fermata.addon.web.WebBrowserAddon";

	private LinearLayout hero;
	private LinearLayout favRow;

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
		Context c = inflater.getContext();
		ScrollView scroll = new ScrollView(c);
		scroll.setFillViewport(true);
		scroll.setBackgroundColor(CinemaUi.BG);
		LinearLayout root = new LinearLayout(c);
		root.setOrientation(LinearLayout.VERTICAL);
		int p = dp(c, 18);
		root.setPadding(p, p, p, p);
		scroll.addView(root);

		// header
		LinearLayout head = new LinearLayout(c);
		head.setGravity(Gravity.CENTER_VERTICAL);
		TextView title = CinemaUi.text(c, getString(R.string.app_name_cp), 26, TEXT, true);
		head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		head.addView(pillButton(c, R.string.cp_menu, false, v -> getActivityDelegate().showFragment(R.id.cp_menu_fragment)));
		root.addView(head);

		hero = new LinearLayout(c);
		hero.setOrientation(LinearLayout.VERTICAL);
		hero.setGravity(Gravity.BOTTOM);
		GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TR_BL, new int[]{0xFF3B2A55, 0xFF1B1820, 0xFF4A2418});
		g.setCornerRadius(dp(c, 26));
		hero.setBackground(g);
		int hp = dp(c, 24);
		hero.setPadding(hp, hp, hp, hp);
		LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 230));
		hlp.topMargin = dp(c, 14);
		root.addView(hero, hlp);
		fillHero(null, null, null);

		LinearLayout favHead = new LinearLayout(c);
		favHead.setGravity(Gravity.CENTER_VERTICAL);
		favHead.setPadding(dp(c, 4), dp(c, 18), dp(c, 4), dp(c, 10));
		favHead.addView(CinemaUi.text(c, getString(R.string.favorites), 20, TEXT, true),
				new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
		TextView all = CinemaUi.text(c, getString(R.string.cp_see_all), 15, MUTED, false);
		all.setPadding(dp(c, 12), dp(c, 10), dp(c, 4), dp(c, 10));
		CinemaUi.tappable(all, CinemaUi.BG, 12, v -> getActivityDelegate().showFragment(R.id.favorites_fragment));
		favHead.addView(all);
		root.addView(favHead);

		HorizontalScrollView hs = new HorizontalScrollView(c);
		hs.setHorizontalScrollBarEnabled(false);
		favRow = new LinearLayout(c);
		hs.addView(favRow);
		root.addView(hs);
		return scroll;
	}

	@Override
	public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
		super.onViewCreated(view, savedInstanceState);
		// TV, YouTube and the browser are ready from the first start, no setup in settings
		AddonManager am = AddonManager.get();
		for (String a : new String[]{TV, YOUTUBE, BROWSER}) am.getOrInstallAddon(a);
		load();
	}

	@Override
	public void onHiddenChanged(boolean hidden) {
		super.onHiddenChanged(hidden);
		if (!hidden) load();
	}

	private void load() {
		MainActivityDelegate a = getActivityDelegate();
		a.getLib().getLastPlayedItem().main().onCompletion((item, err) -> {
			if (hero == null) return;
			if (item == null) {
				fillHero(null, null, null);
				return;
			}
			item.getMediaDescription().main().onCompletion((md, e2) -> {
				if (hero == null) return;
				CharSequence t = (md != null) && (md.getTitle() != null) ? md.getTitle() : item.getName();
				CharSequence s = (md != null) ? md.getSubtitle() : null;
				fillHero(item, t, s);
			});
		});
		a.getLib().getFavorites().<Item>getUnsortedChildren().main().onCompletion((list, err) -> fillFavorites(list));
	}

	private void fillHero(@Nullable PlayableItem item, @Nullable CharSequence title, @Nullable CharSequence sub) {
		Context c = hero.getContext();
		hero.removeAllViews();
		boolean has = item != null;
		TextView pill = CinemaUi.text(c, getString(has ? R.string.cp_continue : R.string.cp_get_started), 14, ON_ACCENT, true);
		pill.setPadding(dp(c, 12), dp(c, 5), dp(c, 12), dp(c, 5));
		pill.setBackground(CinemaUi.round(c, ACCENT, 99));
		LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		hero.addView(pill, plp);

		TextView t = CinemaUi.text(c, has ? title : getString(R.string.cp_hero_empty), 34, TEXT, true);
		t.setPadding(0, dp(c, 10), 0, 0);
		hero.addView(t);
		CharSequence st = has ? sub : getString(R.string.cp_hero_empty_sub);
		if ((st != null) && (st.length() > 0)) {
			TextView s = CinemaUi.text(c, st, 16, 0xFFC9C1BC, false);
			s.setPadding(0, dp(c, 4), 0, 0);
			hero.addView(s);
		}

		LinearLayout btns = new LinearLayout(c);
		btns.setPadding(0, dp(c, 14), 0, 0);
		if (has) {
			btns.addView(pillButton(c, R.string.cp_watch, true, v -> {
				MainActivityDelegate a = getActivityDelegate();
				a.getMediaServiceBinder().playItem(item);
				a.goToItem(item);
			}));
			btns.addView(space(c));
			btns.addView(pillButton(c, R.string.cp_all_channels, false, v -> openAddon(getActivityDelegate(), TV)));
		} else {
			btns.addView(pillButton(c, R.string.cp_add_tv_source, true, v -> addTvSource(getActivityDelegate())));
		}
		hero.addView(btns);
	}

	private void fillFavorites(@Nullable List<Item> list) {
		if (favRow == null) return;
		Context c = favRow.getContext();
		favRow.removeAllViews();
		if ((list == null) || list.isEmpty()) {
			TextView hint = CinemaUi.text(c, getString(R.string.cp_fav_hint), 15, MUTED, false);
			hint.setSingleLine(false);
			hint.setPadding(dp(c, 18), dp(c, 18), dp(c, 18), dp(c, 18));
			hint.setBackground(CinemaUi.round(c, CARD, 20));
			favRow.addView(hint);
			return;
		}
		int n = 0;
		for (Item i : list) {
			if (n == 12) break;
			favRow.addView(favCard(c, i, CinemaUi.TINTS[n % CinemaUi.TINTS.length]));
			n++;
		}
	}

	private View favCard(Context c, Item i, int tint) {
		LinearLayout card = new LinearLayout(c);
		card.setOrientation(LinearLayout.VERTICAL);
		card.setGravity(Gravity.BOTTOM);
		int p = dp(c, 14);
		card.setPadding(p, p, p, p);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 210), dp(c, 140));
		lp.rightMargin = dp(c, 12);
		card.setLayoutParams(lp);
		CinemaUi.tappable(card, CARD, 20, v -> {
			MainActivityDelegate a = getActivityDelegate();
			if (i instanceof PlayableItem) a.getMediaServiceBinder().playItem((PlayableItem) i);
			a.goToItem(i);
		});
		String name = i.getName();
		card.addView(CinemaUi.badge(c, name, tint, 48));
		TextView t = CinemaUi.text(c, name, 17, TEXT, true);
		t.setPadding(0, dp(c, 10), 0, 0);
		card.addView(t);
		i.getMediaDescription().main().onSuccess(md -> {
			if ((md != null) && (md.getTitle() != null)) t.setText(md.getTitle());
		});
		return card;
	}

	static TextView pillButton(Context c, int label, boolean primary, View.OnClickListener click) {
		TextView b = CinemaUi.text(c, c.getString(label), 17, primary ? ON_ACCENT : TEXT, true);
		b.setGravity(Gravity.CENTER);
		b.setMinHeight(dp(c, 52));
		b.setPadding(dp(c, 24), 0, dp(c, 24), 0);
		CinemaUi.tappable(b, primary ? 0xFFF7F3EE : 0x33FFFFFF, 26, click);
		return b;
	}

	private static View space(Context c) {
		View v = new View(c);
		v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, 12), 1));
		return v;
	}

	static void openAddon(MainActivityDelegate a, String className) {
		AddonManager.get().getOrInstallAddon(className).main().onCompletion((addon, err) -> {
			if (addon instanceof FermataFragmentAddon) a.showFragment(((FermataFragmentAddon) addon).getFragmentId());
			else Log.e(err, "Failed to open ", className);
		});
	}

	/** Opens Live TV and its "Add TV source" form (Xtream login or M3U). TvFragment is in the tv module. */
	static void addTvSource(MainActivityDelegate a) {
		AddonManager.get().getOrInstallAddon(TV).main().onCompletion((addon, err) -> {
			if (!(addon instanceof FermataFragmentAddon)) {
				Log.e(err, "TV addon not available");
				return;
			}
			ActivityFragment f = a.showFragment(((FermataFragmentAddon) addon).getFragmentId());
			if (f == null) return;
			try {
				Method m = f.getClass().getMethod("addSource");
				m.invoke(f);
			} catch (Exception e) {
				Log.e(e, "Failed to open Add TV source");
			}
		});
	}

	static void about(Context c) {
		UiUtils.showAlert(c, c.getString(R.string.app_name_cp) + " " + BuildConfig.VERSION_NAME
				+ "\n\nBased on Fermata Auto by Andrey Pavlenko (GPL-3.0).");
	}

	@Override
	public void onDestroyView() {
		hero = null;
		favRow = null;
		super.onDestroyView();
	}
}
